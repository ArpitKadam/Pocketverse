// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_api.api

import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.UiMode

/**
 * Chooses the mode for a screen. Order: the game's own choice (`meta.json` `ui.mode`), then the global setting, then
 * what suits the game's platform. [UiMode.DEFAULT] at either level means "no choice made here".
 */
object ThemeResolver {
    /** The mode a platform's own reference app had: GBA games in GBA mode, DS in NDS mode, script games in PC mode. */
    fun platformDefault(platform: Platform): UiMode = when (platform) {
        Platform.GBA -> UiMode.GBA
        Platform.NDS -> UiMode.NDS
        Platform.RPGMAKER, Platform.RENPY, Platform.RPGMAKER_MV -> UiMode.PC
    }

    fun forGame(globalDefault: UiMode, gamePref: UiMode?, platform: Platform): UiMode =
        concrete(gamePref) ?: concrete(globalDefault) ?: platformDefault(platform)

    /**
     * The mode for screens that belong to no game (the library, settings). The global choice, or [fallback] when it is
     * [UiMode.DEFAULT]. The fallback is an open question for the owner (`TASK.md`, P6-5); GBA is a placeholder.
     */
    fun forApp(globalDefault: UiMode, fallback: UiMode = UiMode.GBA): UiMode = concrete(globalDefault) ?: fallback

    private fun concrete(mode: UiMode?): UiMode? = mode?.takeIf { it != UiMode.DEFAULT }
}

/** The modes this build has. A mode whose module is missing falls back to the first one, so a screen always has a theme. */
class ThemeRegistry(modes: List<ThemeMode>) {
    private val byId: Map<UiMode, ThemeMode> = modes.associateBy { it.id }

    init {
        require(modes.isNotEmpty()) { "at least one theme mode is needed" }
        require(modes.none { it.id == UiMode.DEFAULT }) { "a mode cannot be DEFAULT" }
        require(byId.size == modes.size) { "two modes share an id" }
    }

    val available: List<ThemeMode> = modes

    fun get(id: UiMode): ThemeMode = byId[id] ?: available.first()
}
