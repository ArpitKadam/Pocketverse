// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.EngineLaunchRequest
import com.pocketverse.engine.api.api.EngineProvider
import com.pocketverse.engine.api.api.EngineResult
import com.pocketverse.engine.api.api.EngineRuntime
import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.ExitReason
import com.pocketverse.engine.api.api.LoadResult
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
) {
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
            result = if (e.lifecycle.isActive) e.stop(reason) else null
            e.close()
            engine = null
        }
        _state.value = PlayerUiState.Ended
        return result
    }
}
