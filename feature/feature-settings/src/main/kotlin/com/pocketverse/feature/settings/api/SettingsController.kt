// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.settings.api

import com.pocketverse.core.model.api.UiOrientation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [overrides] is null on the app-wide screen and set (possibly empty) on a game's screen. [effective] is what the game
 * runs with: the global settings with the game's overrides on top.
 */
data class SettingsUiState(val global: AppSettings, val overrides: GameOverrides?) {
    val effective: AppSettings get() = overrides?.applyTo(global) ?: global
}

/**
 * Edits the settings, saving after each change and telling [onChanged] so the app can re-theme at once (no restart).
 * With a [gameStore] it edits one game's overrides instead of the global value for the settings a game may override
 * (today: the pad opacity). Main thread only.
 */
class SettingsController(
    private val store: SettingsStore,
    private val gameStore: GameOverridesStore? = null,
    private val onChanged: (AppSettings) -> Unit = {},
) {
    private val _state = MutableStateFlow(SettingsUiState(store.load(), gameStore?.load()))
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    val isGameScreen: Boolean get() = gameStore != null

    fun setPadOpacity(percent: Int) {
        val p = percent.coerceIn(AppSettings.MIN_PAD_OPACITY, AppSettings.MAX_PAD_OPACITY)
        if (gameStore != null) {
            val o = GameOverrides(p)
            gameStore.save(o)
            _state.value = _state.value.copy(overrides = o)
        } else {
            updateGlobal { it.copy(padOpacityPercent = p) }
        }
    }

    /** On a game's screen: back to the global value. */
    fun useGlobalPadOpacity() {
        val store = gameStore ?: return
        val o = GameOverrides()
        store.save(o)
        _state.value = _state.value.copy(overrides = o)
    }

    fun setAccessibility(on: Boolean) = updateGlobal { it.copy(accessibility = on) }

    fun setGbaVariant(id: String) = updateGlobal { it.copy(gbaVariant = id) }

    fun setPcTheme(id: String) = updateGlobal { it.copy(pcTheme = id) }

    fun setLibraryOrientation(o: UiOrientation) = updateGlobal { it.copy(libraryOrientation = o) }

    fun setDsLayout(id: String) = updateGlobal { it.copy(dsLayout = id) }

    private fun updateGlobal(change: (AppSettings) -> AppSettings) {
        val next = change(_state.value.global)
        store.save(next)
        _state.value = _state.value.copy(global = next)
        onChanged(next)
    }
}
