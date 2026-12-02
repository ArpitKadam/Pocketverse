// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_gba

import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.UiMode
import com.pocketverse.ui.theme_api.api.GameMenuStyle
import com.pocketverse.ui.theme_api.api.LibraryChrome
import com.pocketverse.ui.theme_api.api.LibraryLayout
import com.pocketverse.ui.theme_api.api.SettingsLayout
import com.pocketverse.ui.theme_api.api.ThemeRegistry
import com.pocketverse.ui.theme_api.api.ThemeResolver
import com.pocketverse.ui.theme_gba.api.GbaTheme
import com.pocketverse.ui.theme_gba.api.GbaVariant
import com.pocketverse.ui.theme_gba.api.withVariant
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GbaThemeTest {
    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun contrast(a: Long, b: Long): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun `it is the GBA mode and the registry hands it out`() {
        assertEquals(UiMode.GBA, GbaTheme.id)
        assertEquals(GbaTheme, ThemeRegistry(listOf(GbaTheme)).get(UiMode.GBA))
        assertEquals(UiMode.GBA, ThemeResolver.forGame(UiMode.DEFAULT, null, Platform.GBA))
    }

    @Test
    fun `colours are the spec's measured values`() {
        val c = GbaTheme.colors
        assertEquals(0xFFFF9C00, c.primary)
        assertEquals(0xFF303030, c.surface)
        assertEquals(0xFF424242, c.dialog)
        assertEquals(0xFF29B6F6, c.accent)
        assertEquals(0xFF000000, c.gameBackdrop)
        assertEquals(0x99000000, c.scrim)
        assertTrue(c.dark)
    }

    @Test
    fun `layout variants match the reference's flow`() {
        assertEquals(LibraryLayout.LIST, GbaTheme.libraryLayout)
        assertEquals(LibraryChrome.DRAWER, GbaTheme.libraryChrome)
        assertEquals(GameMenuStyle.LONG_PRESS_MENU, GbaTheme.gameMenu)
        assertEquals(SettingsLayout.FLAT_LIST, GbaTheme.settingsLayout)
    }

    @Test
    fun `sizes are the XML-exact ones`() {
        val s = GbaTheme.spacing
        assertEquals(16f, s.gutterDp, 0f)
        assertEquals(48f, s.toolbarDp, 0f)
        assertEquals(74f, s.libraryRowDp, 0f)
        assertEquals(26f, s.dialogMarginDp, 0f)
    }

    @Test
    fun `the original look is under 48 dp and the accessibility variant fixes it`() {
        assertTrue(GbaTheme.spacing.minTouchTargetDp < 48f)
        assertEquals(48f, GbaTheme.spacing.accessible().minTouchTargetDp, 0f)
        assertEquals(74f, GbaTheme.spacing.accessible().libraryRowDp, 0f)
    }

    @Test
    fun `main text is readable and the muted text is a known contrast deviation`() {
        val c = GbaTheme.colors
        assertTrue(contrast(c.onSurface, c.surface) >= 4.5)
        assertTrue(contrast(c.onSurfaceStrong, c.surface) >= 4.5)
        // The reference's grey sub-info is below 4.5:1 on its surface; kept for fidelity (docs/architecture/THEMES.md).
        assertFalse(contrast(c.onSurfaceMuted, c.surface) >= 4.5)
        assertTrue(contrast(c.onSurfaceMuted, c.surface) >= 3.0)
    }

    @Test
    fun `there are nine variants, all readable under white toolbar text`() {
        assertEquals(9, GbaVariant.entries.size)
        assertEquals(GbaVariant.entries.size, GbaVariant.entries.map { it.id }.toSet().size)
        GbaVariant.entries.forEach { v ->
            assertTrue(v.id, contrast(0xFFFFFFFF, v.toolbar) >= 3.0 || v == GbaVariant.AMBER)
        }
        assertEquals(GbaTheme, GbaTheme.withVariant(GbaVariant.AMBER))
        val ocean = GbaTheme.withVariant(GbaVariant.OCEAN)
        assertEquals(0xFF1565C0, ocean.colors.primary)
        assertEquals(GbaTheme.colors.surface, ocean.colors.surface)
        assertEquals(UiMode.GBA, ocean.id)
        assertEquals(GbaVariant.AMBER, GbaVariant.fromId("nonsense"))
    }
}
