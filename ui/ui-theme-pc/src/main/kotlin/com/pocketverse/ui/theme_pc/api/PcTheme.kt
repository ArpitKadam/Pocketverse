// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_pc.api

import com.pocketverse.core.model.api.UiMode
import com.pocketverse.ui.theme_api.api.GameMenuStyle
import com.pocketverse.ui.theme_api.api.LibraryChrome
import com.pocketverse.ui.theme_api.api.LibraryLayout
import com.pocketverse.ui.theme_api.api.SettingsLayout
import com.pocketverse.ui.theme_api.api.ThemeColors
import com.pocketverse.ui.theme_api.api.ThemeMode
import com.pocketverse.ui.theme_api.api.ThemeShapes
import com.pocketverse.ui.theme_api.api.ThemeSpacing
import com.pocketverse.ui.theme_api.api.ThemeType

/** The five themes PC mode offers (`UI_SPEC_PC.md` 6.5). [SYSTEM] follows the phone's dark or light setting. */
enum class PcThemeChoice { SYSTEM, WALLPAPER, DAY, NIGHT, AMOLED }

/**
 * Colours taken from the phone's wallpaper (Android's dynamic colour, 12 and up). The app reads them from the system and
 * hands them in; this module has no Android dependency. All values are `0xAARRGGBB`.
 */
data class WallpaperColors(val primary: Long, val onPrimary: Long, val surface: Long, val onSurface: Long, val container: Long)

/**
 * PC mode: the look of a desktop-style game launcher: a near-black grey surface, neutral grey pills, a two-column grid
 * of game cards, a card menu per game, collapsible settings groups. Layout, sizes and the Night colours are the values
 * measured in `docs/design/UI_SPEC_PC.md` (section 6). Day, Amoled and Wallpaper were never captured, so their values are
 * ours, designed to keep the same structure and a readable contrast (`docs/design/PHASE6_ANSWERS.md`).
 *
 * One palette serves the launcher, the in-game overlay and every dialog, so they never disagree (spec 6.5). The reference's
 * plugin dialogs used a separate blue; ours do not.
 */
class PcTheme private constructor(override val colors: ThemeColors) : ThemeMode {
    override val id = UiMode.PC

    /** Our own wording; the reference app's name is not used. */
    override val displayName = "Desktop"

    /** Sizes in sp, from the spec's approximate box heights (6.2). */
    override val type = ThemeType(
        toolbarTitle = 22f,
        itemTitle = 16f,
        itemSub = 12f,
        prefTitle = 16f,
        prefSummary = 12f,
        dialogTitle = 24f,
        button = 14f,
    )

    /**
     * Toolbar 64, menu row 48, screen inset 16 and dialog margin 32 dp. [ThemeSpacing.libraryRowDp] is the List
     * layout's row, a placeholder (64): only the default grid was measured. The smallest control is the 31 dp top-bar
     * button; the accessibility option raises it to 48.
     */
    override val spacing = ThemeSpacing(
        gutterDp = 16f,
        dialogMarginDp = 32f,
        toolbarDp = 64f,
        libraryRowDp = 64f,
        listRowDp = 48f,
        minTouchTargetDp = 31f,
    )

    /** Dialogs 20 dp, pill buttons 24 dp (6.4). */
    override val shapes = ThemeShapes(dialogRadiusDp = 20f, buttonRadiusDp = 24f)

    /** The default grid has two columns (inferred); small, large and list metrics are unknown (spec 2). */
    override val libraryLayout = LibraryLayout.GRID_LARGE
    override val libraryChrome = LibraryChrome.TOOLBAR_ONLY
    override val gameMenu = GameMenuStyle.CARD_MENU
    override val settingsLayout = SettingsLayout.COLLAPSIBLE_GROUPS

    /** The reference's pad is drawn at 70 % of its source colours; 0.5 is our default with a setting (answers, Q9). */
    override val padOpacity = 0.5f

    /** The same theme with the player's own accent colour for pills and switches (the reference allows one). */
    fun withPrimary(primary: Long): PcTheme =
        PcTheme(colors.copy(primary = primary, onPrimary = readableOn(primary), accent = primary))

    companion object {
        private const val PAD_KEY = 0xFF242424
        private const val PAD_EDGE = 0xFF303030
        private const val PAD_LABEL = 0xFFB3B3B3

        /** The measured dark theme (spec 6.1), the default. */
        val Night = PcTheme(
            ThemeColors(
                primary = 0xFFC6C6C6, onPrimary = 0xFF202020, surface = 0xFF1B1B1B, onSurface = 0xFFE2E2E2,
                onSurfaceStrong = 0xFFFFFFFF, onSurfaceMuted = 0xFF919191, accent = 0xFFC6C6C6, dialog = 0xFF1B1B1B,
                divider = 0xFF464646, scrim = 0x99000000, gameBackdrop = 0xFF000000,
                padFill = PAD_KEY, padStroke = PAD_EDGE, padLabel = PAD_LABEL, dark = true,
                toolbar = 0xFF1B1B1B, onToolbar = 0xFFE2E2E2,
            ),
        )

        /** True black surfaces for OLED screens; our design, same structure as [Night]. */
        val Amoled = PcTheme(
            Night.colors.copy(
                surface = 0xFF000000, dialog = 0xFF121212, divider = 0xFF2E2E2E, onSurfaceMuted = 0xFF9A9A9A, toolbar = 0xFF000000,
            ),
        )

        /** A light theme; our design. The game surface and the pad stay dark, as they sit over the game. */
        val Day = PcTheme(
            ThemeColors(
                primary = 0xFF464646, onPrimary = 0xFFFFFFFF, surface = 0xFFF2F2F2, onSurface = 0xFF1B1B1B,
                onSurfaceStrong = 0xFF000000, onSurfaceMuted = 0xFF5C5C5C, accent = 0xFF464646, dialog = 0xFFFFFFFF,
                divider = 0xFFD0D0D0, scrim = 0x66000000, gameBackdrop = 0xFF000000,
                padFill = PAD_KEY, padStroke = PAD_EDGE, padLabel = PAD_LABEL, dark = false,
                toolbar = 0xFFF2F2F2, onToolbar = 0xFF1B1B1B,
            ),
        )

        /**
         * The theme for a choice. [systemDark] is the phone's setting, used by [PcThemeChoice.SYSTEM]. [wallpaper] is the
         * phone's dynamic colour, or null when it has none (before Android 12), in which case Wallpaper falls back to Night.
         */
        fun of(choice: PcThemeChoice, systemDark: Boolean, wallpaper: WallpaperColors? = null): PcTheme = when (choice) {
            PcThemeChoice.SYSTEM -> if (systemDark) Night else Day
            PcThemeChoice.DAY -> Day
            PcThemeChoice.NIGHT -> Night
            PcThemeChoice.AMOLED -> Amoled
            PcThemeChoice.WALLPAPER -> wallpaper?.let(::fromWallpaper) ?: Night
        }

        private fun fromWallpaper(w: WallpaperColors): PcTheme {
            val dark = luminance(w.surface) < 0.5
            val base = if (dark) Night.colors else Day.colors
            return PcTheme(
                base.copy(
                    primary = w.primary, onPrimary = w.onPrimary, surface = w.surface, onSurface = w.onSurface,
                    accent = w.primary, dialog = w.container, dark = dark, toolbar = w.surface, onToolbar = w.onSurface,
                ),
            )
        }

        /** Black or white, whichever reads better on [background]. */
        internal fun readableOn(background: Long): Long = if (luminance(background) > 0.4) 0xFF000000 else 0xFFFFFFFF

        internal fun luminance(argb: Long): Double {
            fun channel(shift: Int): Double {
                val c = ((argb shr shift) and 0xFF) / 255.0
                return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
        }
    }
}

/** PC-only tokens the shared contract has no slot for (cards, FAB, top bar, pad keys, groups). */
object PcTokens {
    const val cardWidthDp = 94.9f
    const val cardHeightDp = 127.4f
    const val cardRadiusDp = 8f
    const val fabDp = 56f
    const val fabRadiusDp = 16f
    const val fabInsetDp = 21f
    const val gridInsetDp = 15f
    const val cardGapDp = 3f
    const val settingsInsetDp = 20f
    const val groupPitchDp = 72.6f
    const val chevronTargetDp = 31f
    const val topBarIconDp = 20f
    const val topBarButtonDp = 31f
    const val topBarGapDp = 10.4f
    const val menuRowDp = 48f
    const val pickerRowDp = 52f
    const val alertRadiusDp = 24f
    const val menuElevationDp = 3f
    const val dialogElevationDp = 6f
    const val padKeyRadiusDp = 5f
    const val padHandleRadiusDp = 12f
}
