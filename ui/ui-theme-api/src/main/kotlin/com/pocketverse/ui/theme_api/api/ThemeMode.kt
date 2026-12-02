// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_api.api

import com.pocketverse.core.model.api.UiMode

/** How the library lists games. */
enum class LibraryLayout { LIST, GRID_SMALL, GRID_LARGE }

/** The frame around the library: a side drawer, a toolbar alone, or a card-style menu (`MODULE_MAP.md`, ThemeMode contract). */
enum class LibraryChrome { DRAWER, TOOLBAR_ONLY, CARD_MENU }

/** What a tap-and-hold or a tap on a game offers. */
enum class GameMenuStyle { LONG_PRESS_MENU, DETAILS_SCREEN, CARD_MENU }

/** How settings are grouped. */
enum class SettingsLayout { FLAT_LIST, GROUPED_SCREENS, COLLAPSIBLE_GROUPS }

/**
 * Colour roles, as ARGB integers (`0xAARRGGBB`). Names are ours; each mode fills them from the values measured in its
 * spec (`docs/design/UI_SPEC_*.md`, section 6.1). Keeping them as plain numbers lets the contract be tested without a UI.
 */
data class ThemeColors(
    val primary: Long,
    val onPrimary: Long,
    val surface: Long,
    val onSurface: Long,
    val onSurfaceStrong: Long,
    val onSurfaceMuted: Long,
    val accent: Long,
    val dialog: Long,
    val divider: Long,
    val scrim: Long,
    /** Behind the game picture and the on-screen pad. */
    val gameBackdrop: Long,
    val padFill: Long,
    val padStroke: Long,
    val padLabel: Long,
    /** True when [surface] is dark, so the system bars and text defaults follow. */
    val dark: Boolean,
    /** The library's top bar and its text. Most modes colour the bar with [primary]; the PC mode keeps it on the surface. */
    val toolbar: Long = primary,
    val onToolbar: Long = onPrimary,
    /** A side drawer and its text, for modes whose chrome has one. */
    val drawer: Long = surface,
    val onDrawer: Long = onSurface,
)

/** Text sizes in sp. */
data class ThemeType(
    val toolbarTitle: Float,
    val itemTitle: Float,
    val itemSub: Float,
    val prefTitle: Float,
    val prefSummary: Float,
    val dialogTitle: Float,
    val button: Float,
)

/** Sizes in dp. [minTouchTargetDp] is what a tappable thing is at least as large as; [ThemeSpacing.accessible] raises it. */
data class ThemeSpacing(
    val gutterDp: Float,
    val dialogMarginDp: Float,
    val toolbarDp: Float,
    val libraryRowDp: Float,
    val listRowDp: Float,
    val minTouchTargetDp: Float,
) {
    /** The accessibility variant: nothing tappable under 48 dp (CLAUDE.md 9.4). The look is otherwise unchanged. */
    fun accessible(): ThemeSpacing = copy(
        toolbarDp = maxOf(toolbarDp, ACCESSIBLE_TARGET_DP),
        listRowDp = maxOf(listRowDp, ACCESSIBLE_TARGET_DP),
        minTouchTargetDp = maxOf(minTouchTargetDp, ACCESSIBLE_TARGET_DP),
    )

    companion object {
        const val ACCESSIBLE_TARGET_DP = 48f
    }
}

data class ThemeShapes(val dialogRadiusDp: Float, val buttonRadiusDp: Float)

/**
 * One UI mode: everything a screen needs to look and lay itself out like the app it recreates. Feature modules read
 * the active mode through [PocketTheme] and never name a concrete one, so a fourth mode touches no feature module.
 * Implemented by `ui-theme-gba`, `ui-theme-nds` and `ui-theme-pc`.
 */
interface ThemeMode {
    /** Which mode this is; never [UiMode.DEFAULT], which only means "choose for me" in settings. */
    val id: UiMode

    /** Shown in the settings mode picker. Our own wording, never the reference app's name. */
    val displayName: String

    val colors: ThemeColors
    val type: ThemeType
    val spacing: ThemeSpacing
    val shapes: ThemeShapes

    val libraryLayout: LibraryLayout
    val libraryChrome: LibraryChrome
    val gameMenu: GameMenuStyle
    val settingsLayout: SettingsLayout

    /** Opacity of the on-screen pad, 0..1. */
    val padOpacity: Float
}
