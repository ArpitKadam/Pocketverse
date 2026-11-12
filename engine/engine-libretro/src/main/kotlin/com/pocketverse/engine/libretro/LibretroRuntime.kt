// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.libretro

import android.content.Context
import android.os.SystemClock
import android.view.KeyEvent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.pocketverse.core.common.api.AtomicFiles
import com.pocketverse.engine.api.api.EngineCapabilities
import com.pocketverse.engine.api.api.EngineLaunchRequest
import com.pocketverse.engine.api.api.EngineLifecycle
import com.pocketverse.engine.api.api.EngineResult
import com.pocketverse.engine.api.api.EngineRuntime
import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.ExitReason
import com.pocketverse.engine.api.api.LoadResult
import com.pocketverse.engine.api.api.PadButton
import com.pocketverse.engine.api.api.StateResult
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * One libretro core running one game through LibretroDroid.
 *
 * LibretroDroid drives the core from the view's lifecycle, so this class owns a private [LifecycleRegistry] and
 * moves it with [start], [pause], [resume] and [stop]; the player never has to hand over its own lifecycle.
 * Main thread only, like the rest of the contract. The emulation runs on LibretroDroid's GL thread.
 */
internal class LibretroRuntime(
    context: Context,
    private val core: LibretroCore,
    private val clock: PlayClock = PlayClock(SystemClock::elapsedRealtime),
) : EngineRuntime {
    private val appContext = context.applicationContext

    override val capabilities = EngineCapabilities(saveStates = true, memoryCheats = true, dualScreen = core.dualScreen)
    override val lifecycle = EngineLifecycle()
    override var failureListener: ((String) -> Unit)? = null

    private val owner: LifecycleOwner = object : LifecycleOwner {
        override val lifecycle: Lifecycle get() = registry
    }
    private val registry: LifecycleRegistry = LifecycleRegistry(owner)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var retro: GLRetroView? = null
    private var battery: File? = null
    private var failed = false

    // LibretroDroid loads the game on its GL thread once the view is on screen. Until then the native core does
    // not exist, and touching it (state, save, input) crashes the process, so those calls are refused.
    @Volatile
    private var ready = false

    override val view: Any get() = checkNotNull(retro) { "load() must succeed before the view is used" }

    override fun load(request: EngineLaunchRequest): LoadResult {
        val library = File(appContext.applicationInfo.nativeLibraryDir, core.fileName)
        if (!library.isFile) return LoadResult.Failed("The ${request.game.platform.id.uppercase()} emulator is not part of this build.")
        val rom = File(request.paths.game, request.game.launch.file)
        if (!rom.isFile) return LoadResult.Failed("The game file is missing. Import the game again.")

        val data = GLRetroViewData(appContext).apply {
            coreFilePath = library.absolutePath
            gameFilePath = rom.absolutePath
            systemDirectory = File(request.paths.engine, "system").apply { mkdirs() }.absolutePath
            savesDirectory = File(request.paths.engine, "core-saves").apply { mkdirs() }.absolutePath
            // The battery save is ours, in save/; the core's own file would be a second copy.
            battery = BatteryFile.of(request.paths, request.game.launch.file)
            saveRAMState = BatteryFile.read(battery!!)
        }
        val view = GLRetroView(appContext, data)
        retro = view
        registry.addObserver(view)
        scope.launch { view.getGLRetroErrors().collect { code -> fail(failureMessage(code)) } }
        scope.launch { view.getGLRetroEvents().collect { ready = true } }
        lifecycle.move(EngineState.LOADED)
        registry.currentState = Lifecycle.State.CREATED // LibretroDroid.create(): loads the core library
        return LoadResult.Loaded
    }

    override fun start() {
        lifecycle.move(EngineState.RUNNING)
        registry.currentState = Lifecycle.State.RESUMED
        clock.start()
    }

    override fun pause() {
        lifecycle.move(EngineState.PAUSED)
        clock.pause()
        flushSave()
        registry.currentState = Lifecycle.State.STARTED
    }

    override fun resume() {
        lifecycle.move(EngineState.RUNNING)
        registry.currentState = Lifecycle.State.RESUMED
        clock.start()
    }

    override fun reset() {
        if (ready) activeView().reset()
    }

    override fun flushSave() {
        val file = battery ?: return
        if (!lifecycle.isActive || failed || !ready) return
        try {
            BatteryFile.write(file, activeView().serializeSRAM())
        } catch (e: Exception) {
            fail("The game's save could not be written: ${e.message}")
        }
    }

    override fun saveState(target: File): StateResult = if (!ready) NOT_READY else try {
        val bytes = activeView().serializeState()
        if (bytes.isEmpty()) {
            StateResult.Failed("This game cannot be saved as a state right now.")
        } else {
            target.parentFile?.mkdirs()
            AtomicFiles.write(target, bytes)
            StateResult.Done
        }
    } catch (e: Exception) {
        StateResult.Failed("The state could not be saved: ${e.message}")
    }

    override fun loadState(source: File): StateResult = if (!ready) NOT_READY else try {
        if (!source.isFile) {
            StateResult.Failed("That state no longer exists.")
        } else if (activeView().unserializeState(source.readBytes())) {
            StateResult.Done
        } else {
            StateResult.Failed("The emulator rejected that state. It may come from a different game or version.")
        }
    } catch (e: Exception) {
        StateResult.Failed("The state could not be loaded: ${e.message}")
    }

    override fun setButton(button: PadButton, pressed: Boolean) {
        if (ready) activeView().sendKeyEvent(if (pressed) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, PadKeys.keyCode(button))
    }

    // ponytail: the GBA has no touch screen. DS touch goes through LibretroDroid's own touch handling and arrives with the NDS core (P3-6).
    override fun setTouch(x: Float, y: Float, pressed: Boolean) = Unit

    override fun stop(reason: ExitReason): EngineResult {
        clock.pause()
        if (lifecycle.state == EngineState.STOPPED || lifecycle.state == EngineState.CLOSED) {
            return EngineResult(if (failed) ExitReason.CRASHED else reason, clock.totalMillis())
        }
        flushSave()
        destroyView()
        lifecycle.move(EngineState.STOPPED)
        return EngineResult(if (failed) ExitReason.CRASHED else reason, clock.totalMillis())
    }

    override fun close() {
        if (lifecycle.state == EngineState.CLOSED) return
        destroyView()
        scope.cancel()
        retro = null
        lifecycle.move(EngineState.CLOSED)
    }

    private fun activeView(): GLRetroView {
        check(lifecycle.isActive) { "engine is ${lifecycle.state}" }
        return retro!!
    }

    private fun destroyView() {
        if (registry.currentState != Lifecycle.State.DESTROYED && registry.currentState != Lifecycle.State.INITIALIZED) {
            registry.currentState = Lifecycle.State.DESTROYED // LibretroDroid.destroy()
        }
    }

    private companion object {
        val NOT_READY = StateResult.Failed("The game has not finished starting yet.")
    }

    private fun fail(message: String) {
        failed = true
        failureListener?.invoke(message)
    }
}
