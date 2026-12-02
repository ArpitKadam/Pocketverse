// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_gba.api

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
 * GBA mode: dark grey surfaces, an orange toolbar, a light side drawer, a flat settings list, tap-and-hold on a game
 * for its menu. Values are the ones measured from the reference app and written down in `docs/design/UI_SPEC_GBA.md`
 * (section 6, with the spec's own labels: XML is exact, PNG~ is eyeballed to about 5 dp). Names, wording and every
 * drawn asset are ours; nothing is copied from the reference (`CLAUDE.md` 2.1 and 9.2).
 */
object GbaTheme : ThemeMode {
    override val id = UiMode.GBA

    /** Our own wording; the reference app's name is not used. */
    override val displayName = "Handheld"

    override val colors = ThemeColors(
        primary = 0xFFFF9C00,
        onPrimary = 0xFFFFFFFF,
        surface = 0xFF303030,
        onSurface = 0xFFC1C1C1,
        onSurfaceStrong = 0xFFFFFFFF,
        onSurfaceMuted = 0xFF888888,
        accent = 0xFF29B6F6,
        dialog = 0xFF424242,
        divider = 0xFF494949,
        scrim = 0x99000000,
        gameBackdrop = 0xFF000000,
        padFill = 0xFF303030,
        padStroke = 0xFF959595,
        padLabel = 0xFF7A7A7A,
        dark = true,
    )

    /** Sizes in sp: the middle of the spec's estimated range for each role (all PNG~). */
    override val type = ThemeType(
        toolbarTitle = 19f,
        itemTitle = 16f,
        itemSub = 14f,
        prefTitle = 17f,
        prefSummary = 14f,
        dialogTitle = 20f,
        button = 14f,
    )

    /**
     * Rows, toolbar and gutters are XML-exact. [ThemeSpacing.minTouchTargetDp] is 21: the smallest control the reference
     * draws (the SELECT and START pills). Below 48 dp on purpose, as the original look is the default; the
     * accessibility option raises it (`CLAUDE.md` 9.4).
     */
    override val spacing = ThemeSpacing(
        gutterDp = 16f,
        dialogMarginDp = 26f,
        toolbarDp = 48f,
        libraryRowDp = 74f,
        listRowDp = 48f,
        minTouchTargetDp = 21f,
    )

    /** The spec gives "about 2 to 4 dp" for dialogs (PNG~); square-ish buttons. */
    override val shapes = ThemeShapes(dialogRadiusDp = 3f, buttonRadiusDp = 2f)

    override val libraryLayout = LibraryLayout.LIST
    override val libraryChrome = LibraryChrome.DRAWER
    override val gameMenu = GameMenuStyle.LONG_PRESS_MENU
    override val settingsLayout = SettingsLayout.FLAT_LIST

    /** The reference's opacity is UNKNOWN (spec 6.1); 0.5 matches the player's current pad until it is measured. */
    override val padOpacity = 0.5f
}

/**
 * GBA-only tokens the shared contract has no slot for (the drawer, the in-game clock, fixed sizes). Screens that draw
 * GBA mode's own chrome (P6-6) read them here; feature modules never do.
 */
object GbaTokens {
    const val drawer = 0xFFFAFAFA
    const val drawerSelected = 0xFFDCDCDC
    const val onDrawer = 0xFF202020
    const val onDrawerIcon = 0xFF646464
    const val surfaceDimmed = 0xFF131313
    const val hudText = 0xFFA9A9A9
    const val actionRowIcon = 0xFF989898

    const val drawerWidthDp = 280f
    const val drawerRowDp = 48f
    const val libraryThumbWidthDp = 80f
    const val libraryThumbHeightDp = 72f
    const val thumbGapDp = 11f
    const val stateRowDp = 101.7f
    const val dialogWidthDp = 358f
    const val statusBarDp = 44f

    /** Pad pieces, PNG~. */
    const val pillLrWidthDp = 87f
    const val pillLrHeightDp = 27f
    const val pillSelectStartWidthDp = 63f
    const val pillSelectStartHeightDp = 21f
    const val padFaceDp = 64f
    const val dpadClusterWidthDp = 142f
    const val dpadClusterHeightDp = 143f
}
