// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import android.os.Handler
import android.os.Looper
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
    val slots = StateSlots(request.paths)
    private var autoTried = false

    private val _state = MutableStateFlow<PlayerUiState>(PlayerUiState.Idle)
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    /** Set after a successful [start]; the screen reads its `view` and sends buttons to it. */
    var engine: EngineRuntime? = null
        private set

    private var hostPaused = false
    private var result: EngineResult? = null

    fun start() {
        if (engine != null) return
        if (!provider.supports(request.game.engine)) {
            _state.value = PlayerUiState.Failed("This game cannot be played yet: its emulator is not available.")
            return
        }
        val e = provider.create(request.game.engine)
        e.readyListener = { onMain { resumeAuto() } }
        e.failureListener = { message -> if (_state.value != PlayerUiState.Ended) _state.value = PlayerUiState.Failed(message) }
        when (val loaded = e.load(request)) {
            LoadResult.Loaded -> {
                engine = e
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

    fun saveSlot(slot: StateSlot): StateResult = engine?.saveState(slots.file(slot)) ?: StateResult.Failed("The game is not running.")

    fun loadSlot(slot: StateSlot): StateResult = engine?.loadState(slots.file(slot)) ?: StateResult.Failed("The game is not running.")

    fun deleteSlot(slot: StateSlot) = slots.delete(slot)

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

    fun reset() {
        engine?.reset()
        closeMenu()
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

    /** Ends the session: saves, stops and releases the engine. Returns how it went, or null if it never started. */
    fun finish(reason: ExitReason = ExitReason.USER_QUIT): EngineResult? {
        result?.let { return it }
        val e = engine
        if (e != null) {
            autosave()
            result = if (e.lifecycle.isActive) e.stop(reason) else null
            e.close()
            engine = null
        }
        _state.value = PlayerUiState.Ended
        return result
    }
}
