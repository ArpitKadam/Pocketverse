// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_nds.api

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

/**
 * NDS mode: a flat grey toolbar over a dark surface, a red accent, a toolbar-only library with a settings gear per
 * game that opens its details, settings in grouped pages. Values are the ones in `docs/design/UI_SPEC_NDS.md`
 * (section 7; colours sampled from flat regions, sizes from the dumps, type from box heights, so approximate). Names,
 * wording and every drawn asset are ours (`CLAUDE.md` 2.1 and 9.2).
 */
object NdsTheme : ThemeMode {
    override val id = UiMode.NDS

    /** Our own wording; the reference app's name is not used. */
    override val displayName = "Dual screen"

    override val colors = ThemeColors(
        primary = 0xFF333333,
        onPrimary = 0xFFFFFFFF,
        surface = 0xFF303030,
        // The spec proposes white at 87 % and 60 % for text (not sampled: anti-aliased); flattened onto the surface here.
        onSurface = 0xFFDEDEDE,
        onSurfaceStrong = 0xFFFFFFFF,
        onSurfaceMuted = 0xFFA3A3A3,
        accent = 0xFFF44336,
        dialog = 0xFF424242,
        divider = 0xFF494949,
        // The scrim dims the game to about 40 % brightness (eyeballed).
        scrim = 0x99000000,
        gameBackdrop = 0xFF000000,
        padFill = 0xFF525252,
        padStroke = 0xFF525252,
        padLabel = 0xFFA0A0A0,
        dark = true,
    )

    /** Middle of the spec's approximate ranges (7.2). */
    override val type = ThemeType(
        toolbarTitle = 20f,
        itemTitle = 17f,
        itemSub = 14f,
        prefTitle = 17f,
        prefSummary = 14f,
        dialogTitle = 20f,
        button = 14f,
    )

    /**
     * Toolbar 56, a ROM row 64, a settings row 54 (single line), gutter 16 and dialog margin 26 dp, all from the dumps.
     * The smallest control is a 40 dp utility button; the accessibility option raises it to 48.
     */
    override val spacing = ThemeSpacing(
        gutterDp = 16f,
        dialogMarginDp = 26f,
        toolbarDp = 56f,
        libraryRowDp = 64f,
        listRowDp = 54f,
        minTouchTargetDp = 40f,
    )

    /** Dialog "about 4 dp or less" and fields about 4 dp (eyeballed); the PLAY button is a full pill (18 dp). */
    override val shapes = ThemeShapes(dialogRadiusDp = 4f, buttonRadiusDp = 18f)

    override val libraryLayout = LibraryLayout.LIST
    override val libraryChrome = LibraryChrome.TOOLBAR_ONLY

    /** The row's gear opens the game's details; whether a row tap launches directly is open question 2 of the spec. */
    override val gameMenu = GameMenuStyle.DETAILS_SCREEN
    override val settingsLayout = SettingsLayout.GROUPED_SCREENS

    /** The reference's default for a new layout is 50; the on-screen compositing was not verified (spec question 4). */
    override val padOpacity = 0.5f
}

/** NDS-only tokens the shared contract has no slot for, for NDS mode's own chrome (P6-6). */
object NdsTokens {
    const val statusBar = 0xFF222222
    const val accentSwitchThumb = 0xFFEF4235
    const val accentSwitchTrack = 0xFF6C3632
    const val accentFieldBorderFocused = 0xFFDA4035
    const val fabShadow = 0xFF282828
    const val dialogDivider = 0xFF595959
    const val dpadArmGlyph = 0xFFA3A3A3

    const val statusBarDp = 44f
    const val romIconDp = 48f
    const val romTextStartDp = 64f
    const val listTextStartDp = 72f
    const val iconActionDp = 24f
    const val iconHitBoxDp = 48f
    const val fabDp = 56f
    const val playButtonWidthDp = 132f
    const val playButtonHeightDp = 36f
    const val rowSimpleDp = 54f
    const val rowTwoLineDp = 73f
    const val dialogRowDp = 48f
    const val slotRowDp = 45f
    const val fieldDp = 64f
    const val codeFieldDp = 120f

    /** The source's default control sizes (spec 6.2). */
    const val controlLargeBoxDp = 140f
    const val controlLrDp = 50f
    const val controlSmallDp = 40f
    const val controlGapDp = 4f
}
