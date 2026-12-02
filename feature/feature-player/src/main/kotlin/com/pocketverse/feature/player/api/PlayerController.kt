// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import android.os.Handler
import android.os.Looper
import com.pocketverse.core.model.api.Platform
import com.pocketverse.engine.api.api.EngineLaunchRequest
import com.pocketverse.engine.api.api.EngineProvider
import com.pocketverse.engine.api.api.EngineResult
import com.pocketverse.engine.api.api.EngineRuntime
import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.ExitReason
import com.pocketverse.engine.api.api.LoadResult
import com.pocketverse.engine.api.api.StateResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface PlayerUiState {
    /** Nothing started yet. */
    data object Idle : PlayerUiState

    data object Playing : PlayerUiState

    /** The pause menu is open and the game is paused. */
    data object Menu : PlayerUiState

    /** Could not start, or stopped working. [message] is plain language. */
    data class Failed(val message: String) : PlayerUiState

    /** The session is over; the screen should close. */
    data object Ended : PlayerUiState
}

/**
 * Runs one game session on an engine and tells the screen what to show. Main thread only, except that the engine
 * may report a failure from any thread (the state is a [StateFlow], which is safe for that).
 *
 * Call [start] once; the screen then reads [engine]. Call [finish] always, also after a failure.
 */
class PlayerController(
    private val provider: EngineProvider,
    private val request: EngineLaunchRequest,
    /** Runs a block on the main thread. Engines report "ready" from another thread; the contract is main-thread only. */
    private val onMain: (() -> Unit) -> Unit = { block -> Handler(Looper.getMainLooper()).post(block) },
) {
    val slots = StateSlots(request.paths, if (request.game.platform == Platform.GBA) GBA_SLOTS else StateSlot.COUNT)
    val platform: Platform get() = request.game.platform
    private var autoTried = false

    private val _state = MutableStateFlow<PlayerUiState>(PlayerUiState.Idle)
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _engine = MutableStateFlow<EngineRuntime?>(null)

    /** The running engine, or null before [start], after a failure, and while [reset] swaps it. The screen shows its `view`. */
    val engineFlow: StateFlow<EngineRuntime?> = _engine.asStateFlow()
    val engine: EngineRuntime? get() = _engine.value

    /** Play time of engines already stopped by [reset], added to the last one's in the result. */
    private var carriedMillis = 0L

    private var cheatCodes: List<String> = emptyList()
    private var hostPaused = false
    private var result: EngineResult? = null

    fun start() {
        if (engine != null) return
        startedAt = System.currentTimeMillis()
        launch()
    }

    private var startedAt = 0L

    /** Wall-clock time since the game was started, for the exit dialog. */
    fun sessionMillis(now: Long = System.currentTimeMillis()): Long = if (startedAt == 0L) 0L else now - startedAt

    private val _options = MutableStateFlow(ControllerOptions())

    /** The pad toggles chosen in Controller settings. They last for this session. */
    val options: StateFlow<ControllerOptions> = _options.asStateFlow()

    fun setOptions(value: ControllerOptions) { _options.value = value }

    private fun launch() {
        if (!provider.supports(request.game.engine)) {
            _state.value = PlayerUiState.Failed("This game cannot be played yet: its emulator is not available.")
            return
        }
        val e = provider.create(request.game.engine)
        e.readyListener = { onMain { resumeAuto() } }
        e.failureListener = { message -> if (_state.value != PlayerUiState.Ended) _state.value = PlayerUiState.Failed(message) }
        when (val loaded = e.load(request)) {
            LoadResult.Loaded -> {
                e.setCheatCodes(cheatCodes)
                _engine.value = e
                e.start()
                _state.value = PlayerUiState.Playing
            }
            is LoadResult.Failed -> {
                e.close()
                _state.value = PlayerUiState.Failed(loaded.message)
            }
        }
    }

    /**
     * Picks up where the last session ended: loads the automatic state if there is one. Runs once, when the engine
     * says the game is running. A state that cannot be read is skipped quietly; the game starts from its beginning.
     */
    private fun resumeAuto() {
        val e = engine ?: return
        if (autoTried) return
        autoTried = true
        if (slots.info(StateSlot.Auto).isEmpty) return
        e.loadState(slots.file(StateSlot.Auto))
    }

    /** The cheats to keep applied; kept here so a new engine after [reset] gets them too. */
    fun setCheatCodes(codes: List<String>) {
        cheatCodes = codes.toList()
        engine?.setCheatCodes(cheatCodes)
    }

    fun saveSlot(slot: StateSlot): StateResult = engine?.saveState(slots.file(slot)) ?: StateResult.Failed("The game is not running.")

    fun loadSlot(slot: StateSlot): StateResult = engine?.loadState(slots.file(slot)) ?: StateResult.Failed("The game is not running.")

    fun deleteSlot(slot: StateSlot) = slots.delete(slot)

    /** Where the player's own pad layouts are kept, `<game>/controls`. */
    val controlsDir: java.io.File get() = java.io.File(request.paths.save.parentFile ?: request.paths.save, "controls")

    private val _editing = MutableStateFlow(false)

    /** True while the player is moving the pad's controls; the pad does not play meanwhile. */
    val editingControls: StateFlow<Boolean> = _editing.asStateFlow()

    /** Closes the menu and opens the layout editor. */
    fun startEditingControls() {
        closeMenu()
        _editing.value = true
    }

    fun finishEditingControls() { _editing.value = false }

    private val _notice = MutableStateFlow<String?>(null)

    /** A short message for the screen ("Quick saved"), or null. The screen calls [clearNotice] after showing it. */
    val notice: StateFlow<String?> = _notice.asStateFlow()

    fun clearNotice() { _notice.value = null }

    fun quickSave() {
        _notice.value = when (val r = saveSlot(StateSlot.Quick)) { StateResult.Done -> "Quick saved"; is StateResult.Failed -> r.message }
    }

    fun quickLoad() {
        _notice.value = when (val r = loadSlot(StateSlot.Quick)) { StateResult.Done -> "Quick loaded"; is StateResult.Failed -> r.message }
    }

    private val _fastForward = MutableStateFlow(false)

    private val _speed = MutableStateFlow(1)

    /** The emulation speed chosen: 1, 2, 4, 8 or 16 times normal. */
    val speed: StateFlow<Int> = _speed.asStateFlow()

    /** True while the game runs faster than normal. */
    val fastForward: StateFlow<Boolean> = _fastForward.asStateFlow()

    fun setSpeed(multiplier: Int) {
        engine?.setSpeed(multiplier)
        _speed.value = multiplier
        _fastForward.value = multiplier > 1
    }

    fun toggleFastForward() = setSpeed(if (_speed.value > 1) 1 else FAST_SPEED)

    /** Saves the picture into the game's `screenshots/` folder, named by the time. */
    fun screenshot(now: java.time.LocalDateTime = java.time.LocalDateTime.now()) {
        val e = engine ?: return
        val name = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(now) + ".png"
        _notice.value = when (val r = e.captureScreenshot(java.io.File(request.paths.screenshots, name))) {
            StateResult.Done -> "Screenshot saved"
            is StateResult.Failed -> r.message
        }
    }

    /**
     * Writes the automatic resume state. Called when leaving the game, when the app goes to the background, and
     * every minute while playing, so a crash or a killed app costs at most a minute of play.
     */
    fun autosave() {
        val e = engine ?: return
        if (_state.value is PlayerUiState.Failed || !e.lifecycle.isActive) return
        e.saveState(slots.file(StateSlot.Auto))
    }

    fun openMenu() {
        val e = engine ?: return
        if (_state.value != PlayerUiState.Playing) return
        if (!hostPaused && e.lifecycle.state == EngineState.RUNNING) e.pause()
        _state.value = PlayerUiState.Menu
    }

    fun closeMenu() {
        val e = engine ?: return
        if (_state.value != PlayerUiState.Menu) return
        if (!hostPaused) e.resume()
        _state.value = PlayerUiState.Playing
    }

    /**
     * Starts the game over. Done by stopping this engine (which saves the game's own save) and starting a new one,
     * not by asking the core to reset: melonDS's reset reloads the ROM from memory the host has already freed, and
     * hung the whole app on the device. A new engine also reloads the save from disk, so nothing in memory is lost.
     */
    fun reset() {
        val old = engine ?: return
        if (_state.value != PlayerUiState.Menu) return
        if (old.lifecycle.isActive) carriedMillis += old.stop(ExitReason.USER_QUIT).playTimeMillis
        old.close()
        _engine.value = null
        autoTried = true // a fresh start must not load the resume state
        _speed.value = 1
        _fastForward.value = false
        hostPaused = false
        launch()
    }

    /** The app went to the background (or lost focus): stop the game without touching the menu state. */
    fun onHostPause() {
        val e = engine ?: return
        if (hostPaused) return
        hostPaused = true
        autosave() // the app may be killed while it is in the background
        if (e.lifecycle.state == EngineState.RUNNING) e.pause()
    }

    fun onHostResume() {
        val e = engine ?: return
        if (!hostPaused) return
        hostPaused = false
        if (_state.value == PlayerUiState.Playing && e.lifecycle.state == EngineState.PAUSED) e.resume()
    }

    /**
     * Ends the session: saves, stops and releases the engine. Returns how it went, or null if it never started.
     * [saveResume] false skips the automatic resume state (the game's own save is still written by the core).
     */
    fun finish(reason: ExitReason = ExitReason.USER_QUIT, saveResume: Boolean = true): EngineResult? {
        result?.let { return it }
        val e = engine
        if (e != null) {
            if (saveResume) autosave()
            val last = if (e.lifecycle.isActive) e.stop(reason) else null
            result = when {
                last != null -> EngineResult(last.reason, last.playTimeMillis + carriedMillis, last.message)
                carriedMillis > 0 -> EngineResult(reason, carriedMillis)
                else -> null
            }
            e.close()
            _engine.value = null
        }
        _state.value = PlayerUiState.Ended
        return result
    }
}

/** The GBA has seven numbered slots beside the quick slot; the fast-forward button runs at double speed (`PHASE6_ANSWERS.md`). */
private const val GBA_SLOTS = 7
private const val FAST_SPEED = 2
