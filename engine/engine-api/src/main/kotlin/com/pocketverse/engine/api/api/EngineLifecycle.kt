// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.api.api

enum class EngineState { NEW, LOADED, RUNNING, PAUSED, STOPPED, CLOSED }

/**
 * The legal order of an engine's life, kept in one place so every engine rejects misuse the same way
 * instead of crashing in native code. Thread-safe.
 */
class EngineLifecycle {
    @Volatile
    var state: EngineState = EngineState.NEW
        private set

    /** Moves to [to], or throws [IllegalStateException] naming both states. */
    @Synchronized
    fun move(to: EngineState) {
        check(allowed(state, to)) { "engine cannot go from $state to $to" }
        state = to
    }

    /** True when the game is open and not yet stopped. */
    val isActive: Boolean get() = state == EngineState.LOADED || state == EngineState.RUNNING || state == EngineState.PAUSED

    private fun allowed(from: EngineState, to: EngineState): Boolean = when (from) {
        EngineState.NEW -> to == EngineState.LOADED || to == EngineState.CLOSED
        EngineState.LOADED -> to == EngineState.RUNNING || to == EngineState.STOPPED || to == EngineState.CLOSED
        EngineState.RUNNING -> to == EngineState.PAUSED || to == EngineState.STOPPED || to == EngineState.CLOSED
        EngineState.PAUSED -> to == EngineState.RUNNING || to == EngineState.STOPPED || to == EngineState.CLOSED
        EngineState.STOPPED -> to == EngineState.CLOSED
        EngineState.CLOSED -> false
    }
}
