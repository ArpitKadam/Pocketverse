// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.libretro

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.pocketverse.engine.api.api.EngineCapabilities
import com.pocketverse.engine.api.api.EngineLaunchRequest
import com.pocketverse.engine.api.api.EngineLifecycle
import com.pocketverse.engine.api.api.EngineResult
import com.pocketverse.engine.api.api.EngineRuntime
import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.ExitReason
import com.pocketverse.engine.api.api.LoadResult
import com.pocketverse.engine.api.api.PadButton
import com.pocketverse.engine.api.api.ScreenLayout
import com.pocketverse.engine.api.api.StateContainer
import com.pocketverse.engine.api.api.StateHeader
import com.pocketverse.engine.api.api.StateRead
import com.pocketverse.engine.api.api.StateResult
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.Variable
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
    override var readyListener: (() -> Unit)? = null

    private val owner: LifecycleOwner = object : LifecycleOwner {
        override val lifecycle: Lifecycle get() = registry
    }
    private val registry: LifecycleRegistry = LifecycleRegistry(owner)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var retro: GLRetroView? = null
    private var battery: File? = null
    private var header: StateHeader? = null
    private var lastFrame: File? = null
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
            systemDirectory = request.paths.system.apply { mkdirs() }.absolutePath
            if (core.ownsSaveFile) {
                // The core manages `save/<ROM base name>.sav` itself.
                savesDirectory = request.paths.save.apply { mkdirs() }.absolutePath
            } else {
                savesDirectory = File(request.paths.engine, "core-saves").apply { mkdirs() }.absolutePath
                // The battery save is ours, in save/; the core's own file would be a second copy.
                battery = BatteryFile.of(request.paths, request.game.launch.file)
                saveRAMState = BatteryFile.read(battery!!)
            }
            variables = core.options.map { (k, v) -> Variable(k, v) }.toTypedArray()
        }
        lastFrame = File(request.paths.engine, "last-frame.png")
        header = StateHeader(request.game.engine.id, core.stateTag, request.game.hash.sha256)
        val view = GLRetroView(appContext, data)
        retro = view
        registry.addObserver(view)
        scope.launch { view.getGLRetroErrors().collect { code -> fail(failureMessage(code)) } }
        scope.launch {
            view.getGLRetroEvents().collect {
                if (!ready) {
                    ready = true
                    applyLayout()
                    applyCheats()
                    readyListener?.invoke()
                } else if (core.cheatsEveryFrame) {
                    applyCheats()
                }
            }
        }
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
        // Once paused the picture can no longer be copied, so take the one the state slots will show now.
        if (ready) lastFrame?.let { Thumbnail.captureBeforePause(activeViewOrNull() ?: return@let, it) }
        clock.pause()
        flushSave()
        registry.currentState = Lifecycle.State.STARTED
    }

    override fun resume() {
        lifecycle.move(EngineState.RUNNING)
        registry.currentState = Lifecycle.State.RESUMED
        clock.start()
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
        val view = activeView()
        val bytes = view.serializeState()
        if (bytes.isEmpty()) {
            StateResult.Failed("This game cannot be saved as a state right now.")
        } else {
            StateContainer.write(target, checkNotNull(header), bytes)
            val thumbnail = File(target.parentFile, target.nameWithoutExtension + ".png")
            if (lifecycle.state == EngineState.RUNNING) {
                Thumbnail.capture(view, thumbnail) // best effort
            } else {
                lastFrame?.takeIf { it.isFile }?.copyTo(thumbnail, overwrite = true) // paused: reuse the picture taken at pause
            }
            StateResult.Done
        }
    } catch (e: Exception) {
        StateResult.Failed("The state could not be saved: ${e.message}")
    }

    override fun setSpeed(multiplier: Int) {
        retro?.frameSpeed = multiplier.coerceIn(1, 16)
    }

    override fun captureScreenshot(target: File): StateResult = if (!ready) NOT_READY else try {
        if (lifecycle.state == EngineState.RUNNING) {
            Thumbnail.capture(activeView(), target, maxWidth = Int.MAX_VALUE)
            StateResult.Done
        } else if (lastFrame?.isFile == true) {
            target.parentFile?.mkdirs()
            lastFrame!!.copyTo(target, overwrite = true)
            StateResult.Done
        } else {
            StateResult.Failed("There is no picture to save yet.")
        }
    } catch (e: Exception) {
        StateResult.Failed("The screenshot could not be saved: ${e.message}")
    }

    override fun loadState(source: File): StateResult = if (!ready) NOT_READY else try {
        if (!source.isFile) {
            StateResult.Failed("That state no longer exists.")
        } else {
            val bytes = source.readBytes()
            when (val read = StateContainer.check(bytes, checkNotNull(header))) {
                is StateRead.Rejected -> StateResult.Failed(read.message)
                is StateRead.Ok ->
                    if (activeView().unserializeState(bytes.copyOfRange(read.payloadOffset, bytes.size))) {
                        StateResult.Done
                    } else {
                        StateResult.Failed("The emulator could not read that state.")
                    }
            }
        }
    } catch (e: Exception) {
        StateResult.Failed("The state could not be loaded: ${e.message}")
    }

    override fun setButton(button: PadButton, pressed: Boolean) {
        if (ready) activeView().sendKeyEvent(if (pressed) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, PadKeys.keyCode(button))
    }

    // The core reads the stylus once per emulated frame. A tap that goes down and up between two frames would never be
    // seen, so a release is held back until the stylus has been down for MIN_TOUCH_MS.
    private val mainHandler = Handler(Looper.getMainLooper())
    private var touchDownAt = 0L
    private var pendingRelease: Runnable? = null

    override fun setTouch(x: Float, y: Float, pressed: Boolean) {
        if (!ready || !core.dualScreen) return
        pendingRelease?.let { mainHandler.removeCallbacks(it) }
        pendingRelease = null
        if (pressed) {
            if (touchDownAt == 0L) touchDownAt = SystemClock.elapsedRealtime()
            // LibretroDroid wants -1..1 across the view.
            LibretroDroid.onTouchEvent(x.coerceIn(0f, 1f) * 2f - 1f, y.coerceIn(0f, 1f) * 2f - 1f)
        } else {
            val wait = MIN_TOUCH_MS - (SystemClock.elapsedRealtime() - touchDownAt)
            touchDownAt = 0L
            if (wait <= 0) {
                liftStylus()
            } else {
                pendingRelease = Runnable { liftStylus() }.also { mainHandler.postDelayed(it, wait) }
            }
        }
    }

    private fun liftStylus() {
        if (ready && lifecycle.isActive) LibretroDroid.onTouchEvent(-10f, 10f) // a point far outside lifts it
    }

    // Cheats are the planner's strings. A core that keeps cheats (mGBA) gets a reset and all of them on every change;
    // one that only runs a cheat when it is set (melonDS) gets all of them again on every frame the view draws.
    @Volatile
    private var cheatCodes: List<String> = emptyList()
    private val cheatLock = Any()

    override fun setCheatCodes(codes: List<String>) {
        cheatCodes = codes.toList()
        if (ready && !core.cheatsEveryFrame) scope.launch { applyCheats() }
    }

    private fun applyCheats() {
        if (failed || !lifecycle.isActive) return
        synchronized(cheatLock) {
            if (!core.cheatsEveryFrame) LibretroDroid.resetCheat()
            cheatCodes.forEachIndexed { i, code -> LibretroDroid.setCheat(i, true, core.cheatString(code)) }
        }
    }

    private var screenLayout = ScreenLayout.STACKED

    override fun setScreenLayout(layout: ScreenLayout) {
        screenLayout = layout
        applyLayout()
    }

    private fun applyLayout() {
        if (!ready || !core.dualScreen || !lifecycle.isActive) return
        val value = if (screenLayout == ScreenLayout.STACKED) MELONDS_STACKED else MELONDS_SIDE_BY_SIDE
        retro?.updateVariables(Variable(MELONDS_LAYOUT_KEY, value))
    }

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

    private fun activeViewOrNull(): GLRetroView? = if (lifecycle.isActive) retro else null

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
        const val MIN_TOUCH_MS = 50L
        val NOT_READY = StateResult.Failed("The game has not finished starting yet.")
    }

    private fun fail(message: String) {
        failed = true
        failureListener?.invoke(message)
    }
}
