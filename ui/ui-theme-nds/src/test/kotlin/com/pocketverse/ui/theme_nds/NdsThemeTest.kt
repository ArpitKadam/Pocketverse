// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_nds

import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.UiMode
import com.pocketverse.ui.theme_api.api.GameMenuStyle
import com.pocketverse.ui.theme_api.api.LibraryChrome
import com.pocketverse.ui.theme_api.api.SettingsLayout
import com.pocketverse.ui.theme_api.api.ThemeRegistry
import com.pocketverse.ui.theme_api.api.ThemeResolver
import com.pocketverse.ui.theme_nds.api.NdsTheme
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NdsThemeTest {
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
    fun `it is the NDS mode and DS games resolve to it`() {
        assertEquals(UiMode.NDS, NdsTheme.id)
        assertEquals(UiMode.NDS, ThemeResolver.forGame(UiMode.DEFAULT, null, Platform.NDS))
        val registry = ThemeRegistry(listOf(NdsTheme))
        assertEquals(NdsTheme, registry.get(UiMode.NDS))
        // A mode this build lacks falls back to the first one.
        assertEquals(NdsTheme, registry.get(UiMode.GBA))
    }

    @Test
    fun `colours are the spec's sampled values`() {
        val c = NdsTheme.colors
        assertEquals(0xFF333333, c.primary)
        assertEquals(0xFF303030, c.surface)
        assertEquals(0xFFF44336, c.accent)
        assertEquals(0xFF424242, c.dialog)
        assertEquals(0xFF525252, c.padFill)
        assertTrue(c.dark)
    }

    @Test
    fun `it differs from GBA mode where the reference apps differ`() {
        // GBA mode's toolbar is orange (#FF9C00) and its accent light blue (#29B6F6).
        assertNotEquals(0xFFFF9C00, NdsTheme.colors.primary)
        assertNotEquals(0xFF29B6F6, NdsTheme.colors.accent)
        assertEquals(LibraryChrome.TOOLBAR_ONLY, NdsTheme.libraryChrome)
        assertEquals(GameMenuStyle.DETAILS_SCREEN, NdsTheme.gameMenu)
        assertEquals(SettingsLayout.GROUPED_SCREENS, NdsTheme.settingsLayout)
        assertEquals(56f, NdsTheme.spacing.toolbarDp, 0f)
        assertEquals(64f, NdsTheme.spacing.libraryRowDp, 0f)
    }

    @Test
    fun `the accessibility variant lifts the 40 dp controls to 48`() {
        assertEquals(40f, NdsTheme.spacing.minTouchTargetDp, 0f)
        assertEquals(48f, NdsTheme.spacing.accessible().minTouchTargetDp, 0f)
        assertEquals(56f, NdsTheme.spacing.accessible().toolbarDp, 0f)
        assertEquals(54f, NdsTheme.spacing.accessible().listRowDp, 0f)
    }

    @Test
    fun `text meets 4_5 to 1 and the red accent is a known deviation on the surface`() {
        val c = NdsTheme.colors
        assertTrue(contrast(c.onSurface, c.surface) >= 4.5)
        assertTrue(contrast(c.onSurfaceMuted, c.surface) >= 4.5)
        // Red text on the dark surface (PLAY, tabs) is about 3.4:1 in the reference; kept for fidelity.
        assertTrue(contrast(c.accent, c.surface) < 4.5)
        assertTrue(contrast(c.accent, c.surface) >= 3.0)
    }
}
