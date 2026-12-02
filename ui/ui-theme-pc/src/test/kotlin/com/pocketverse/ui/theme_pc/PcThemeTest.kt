// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_pc

import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.UiMode
import com.pocketverse.ui.theme_api.api.GameMenuStyle
import com.pocketverse.ui.theme_api.api.LibraryChrome
import com.pocketverse.ui.theme_api.api.LibraryLayout
import com.pocketverse.ui.theme_api.api.SettingsLayout
import com.pocketverse.ui.theme_api.api.ThemeRegistry
import com.pocketverse.ui.theme_api.api.ThemeResolver
import com.pocketverse.ui.theme_pc.api.PcTheme
import com.pocketverse.ui.theme_pc.api.PcThemeChoice
import com.pocketverse.ui.theme_pc.api.WallpaperColors
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PcThemeTest {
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
    fun `it is the PC mode and script games resolve to it`() {
        assertEquals(UiMode.PC, PcTheme.Night.id)
        listOf(Platform.RPGMAKER, Platform.RENPY).forEach { assertEquals(UiMode.PC, ThemeResolver.forGame(UiMode.DEFAULT, null, it)) }
        assertSame(PcTheme.Night, ThemeRegistry(listOf(PcTheme.Night)).get(UiMode.PC))
    }

    @Test
    fun `Night is the measured palette`() {
        val c = PcTheme.Night.colors
        assertEquals(0xFF1B1B1B, c.surface)
        assertEquals(0xFFE2E2E2, c.onSurface)
        assertEquals(0xFFC6C6C6, c.primary)
        assertEquals(0xFF202020, c.onPrimary)
        assertEquals(0xFF242424, c.padFill)
        assertEquals(0xFFB3B3B3, c.padLabel)
        assertTrue(c.dark)
    }

    @Test
    fun `layout and sizes follow the spec`() {
        val t = PcTheme.Night
        assertEquals(LibraryLayout.GRID_LARGE, t.libraryLayout)
        assertEquals(LibraryChrome.TOOLBAR_ONLY, t.libraryChrome)
        assertEquals(GameMenuStyle.CARD_MENU, t.gameMenu)
        assertEquals(SettingsLayout.COLLAPSIBLE_GROUPS, t.settingsLayout)
        assertEquals(64f, t.spacing.toolbarDp, 0f)
        assertEquals(32f, t.spacing.dialogMarginDp, 0f)
        assertEquals(20f, t.shapes.dialogRadiusDp, 0f)
        assertEquals(48f, t.spacing.accessible().minTouchTargetDp, 0f)
        assertTrue(t.spacing.minTouchTargetDp < 48f)
    }

    @Test
    fun `every theme is readable`() {
        listOf(PcTheme.Night, PcTheme.Amoled, PcTheme.Day).forEach { t ->
            val c = t.colors
            assertTrue("onSurface ${c.surface}", contrast(c.onSurface, c.surface) >= 4.5)
            assertTrue("muted ${c.surface}", contrast(c.onSurfaceMuted, c.surface) >= 4.5)
            assertTrue("onPrimary ${c.surface}", contrast(c.onPrimary, c.primary) >= 4.5)
            assertTrue("dialog text", contrast(c.onSurface, c.dialog) >= 4.5)
        }
    }

    @Test
    fun `Amoled is true black and Day is light`() {
        assertEquals(0xFF000000, PcTheme.Amoled.colors.surface)
        assertTrue(PcTheme.Amoled.colors.dark)
        assertFalse(PcTheme.Day.colors.dark)
        assertTrue(luminance(PcTheme.Day.colors.surface) > 0.8)
        // The game surface and the pad stay dark in every theme: they sit over the game.
        listOf(PcTheme.Night, PcTheme.Amoled, PcTheme.Day).forEach { assertEquals(0xFF000000, it.colors.gameBackdrop) }
    }

    @Test
    fun `the choice picks the theme`() {
        assertSame(PcTheme.Night, PcTheme.of(PcThemeChoice.SYSTEM, systemDark = true))
        assertSame(PcTheme.Day, PcTheme.of(PcThemeChoice.SYSTEM, systemDark = false))
        assertSame(PcTheme.Day, PcTheme.of(PcThemeChoice.DAY, systemDark = true))
        assertSame(PcTheme.Night, PcTheme.of(PcThemeChoice.NIGHT, systemDark = false))
        assertSame(PcTheme.Amoled, PcTheme.of(PcThemeChoice.AMOLED, systemDark = false))
    }

    @Test
    fun `Wallpaper uses the phone's colours, or Night when there are none`() {
        assertSame(PcTheme.Night, PcTheme.of(PcThemeChoice.WALLPAPER, systemDark = false, wallpaper = null))
        val dark = WallpaperColors(0xFFA6C8FF, 0xFF003060, 0xFF1A1C1E, 0xFFE2E2E6, 0xFF2D3036)
        val t = PcTheme.of(PcThemeChoice.WALLPAPER, systemDark = false, wallpaper = dark)
        assertEquals(0xFFA6C8FF, t.colors.primary)
        assertEquals(0xFF1A1C1E, t.colors.surface)
        assertTrue(t.colors.dark)
        val light = WallpaperColors(0xFF285FA6, 0xFFFFFFFF, 0xFFFDFCFF, 0xFF1A1C1E, 0xFFE0E2EC)
        assertFalse(PcTheme.of(PcThemeChoice.WALLPAPER, systemDark = true, wallpaper = light).colors.dark)
    }

    @Test
    fun `the player's own accent keeps text readable on it`() {
        val pale = PcTheme.Night.withPrimary(0xFFFFE082)
        assertEquals(0xFFFFE082, pale.colors.primary)
        assertTrue(contrast(pale.colors.onPrimary, pale.colors.primary) >= 4.5)
        val deep = PcTheme.Day.withPrimary(0xFF1A237E)
        assertTrue(contrast(deep.colors.onPrimary, deep.colors.primary) >= 4.5)
        assertEquals(PcTheme.Night.colors.surface, pale.colors.surface)
    }
}
