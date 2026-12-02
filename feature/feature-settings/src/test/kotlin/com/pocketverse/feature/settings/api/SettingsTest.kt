// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.settings.api

import com.pocketverse.core.model.api.UiOrientation
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `settings round trip and bad values fall back one by one`() {
        val s = AppSettings(70, true, "ocean", "amoled", UiOrientation.LANDSCAPE)
        assertEquals(s, SettingsStore.decode(SettingsStore.encode(s)))
        val odd = SettingsStore.decode("{\"padOpacityPercent\": 999, \"libraryOrientation\": \"sideways\", \"gbaVariant\": \"ocean\"}")
        assertEquals(100, odd.padOpacityPercent)
        assertEquals(UiOrientation.AUTO, odd.libraryOrientation)
        assertEquals("ocean", odd.gbaVariant)
        assertEquals(AppSettings(), SettingsStore.decode("not json"))
    }

    @Test
    fun `a missing file gives the defaults`() {
        assertEquals(AppSettings(), SettingsStore(File(tmp.root, "none.json")).load())
    }

    @Test
    fun `the global screen saves each change and tells the app`() {
        val file = File(tmp.root, "settings.json")
        var seen: AppSettings? = null
        val c = SettingsController(SettingsStore(file)) { seen = it }
        c.setGbaVariant("violet")
        c.setPcTheme("day")
        c.setAccessibility(true)
        c.setPadOpacity(35)
        c.setLibraryOrientation(UiOrientation.PORTRAIT)
        val saved = SettingsStore(file).load()
        assertEquals(AppSettings(35, true, "violet", "day", UiOrientation.PORTRAIT), saved)
        assertEquals(saved, seen)
        assertFalse(c.isGameScreen)
    }

    @Test
    fun `a game's screen overrides one value and can go back to the global one`() {
        val global = File(tmp.root, "settings.json")
        val gameFile = File(tmp.root, "game/settings.json")
        val c = SettingsController(SettingsStore(global), GameOverridesStore(gameFile))
        assertEquals(50, c.state.value.effective.padOpacityPercent)
        assertNull(c.state.value.overrides?.padOpacityPercent)
        c.setPadOpacity(80)
        assertEquals(80, c.state.value.effective.padOpacityPercent)
        assertEquals(80, GameOverridesStore(gameFile).load().padOpacityPercent)
        assertFalse(global.exists())
        c.useGlobalPadOpacity()
        assertEquals(50, c.state.value.effective.padOpacityPercent)
        assertFalse(gameFile.exists())
    }

    @Test
    fun `overrides are applied over the global settings`() {
        val g = AppSettings(padOpacityPercent = 40, accessibility = true)
        assertEquals(g, GameOverrides().applyTo(g))
        assertEquals(90, GameOverrides(90).applyTo(g).padOpacityPercent)
        assertTrue(GameOverrides(90).applyTo(g).accessibility)
    }
}
