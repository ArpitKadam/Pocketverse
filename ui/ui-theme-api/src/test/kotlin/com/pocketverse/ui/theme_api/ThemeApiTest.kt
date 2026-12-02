// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_api

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.UiMode
import com.pocketverse.ui.theme_api.api.GameMenuStyle
import com.pocketverse.ui.theme_api.api.LibraryChrome
import com.pocketverse.ui.theme_api.api.LibraryLayout
import com.pocketverse.ui.theme_api.api.PocketTheme
import com.pocketverse.ui.theme_api.api.PocketverseTheme
import com.pocketverse.ui.theme_api.api.SettingsLayout
import com.pocketverse.ui.theme_api.api.ThemeColors
import com.pocketverse.ui.theme_api.api.ThemeMode
import com.pocketverse.ui.theme_api.api.ThemeRegistry
import com.pocketverse.ui.theme_api.api.ThemeResolver
import com.pocketverse.ui.theme_api.api.ThemeShapes
import com.pocketverse.ui.theme_api.api.ThemeSpacing
import com.pocketverse.ui.theme_api.api.ThemeType
import com.pocketverse.ui.theme_api.api.toColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun fake(id: UiMode, primary: Long, dark: Boolean = true, touch: Float = 40f) = object : ThemeMode {
    override val id = id
    override val displayName = id.id
    override val colors = ThemeColors(primary, 0xFFFFFFFF, 0xFF303030, 0xFFC1C1C1, 0xFFFFFFFF, 0xFF888888, 0xFF29B6F6, 0xFF424242, 0xFF494949, 0x99000000, 0xFF000000, 0xFF2F2F2F, 0xFF959595, 0xFF7A7A7A, dark)
    override val type = ThemeType(20f, 16f, 13f, 16f, 14f, 20f, 14f)
    override val spacing = ThemeSpacing(16f, 26f, 40f, 74f, 40f, touch)
    override val shapes = ThemeShapes(4f, 2f)
    override val libraryLayout = LibraryLayout.LIST
    override val libraryChrome = LibraryChrome.DRAWER
    override val gameMenu = GameMenuStyle.LONG_PRESS_MENU
    override val settingsLayout = SettingsLayout.FLAT_LIST
    override val padOpacity = 0.5f
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ThemeApiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a game's own choice beats the global one, which beats the platform`() {
        assertEquals(UiMode.PC, ThemeResolver.forGame(UiMode.GBA, UiMode.PC, Platform.NDS))
        assertEquals(UiMode.GBA, ThemeResolver.forGame(UiMode.GBA, null, Platform.NDS))
        assertEquals(UiMode.NDS, ThemeResolver.forGame(UiMode.DEFAULT, UiMode.DEFAULT, Platform.NDS))
        assertEquals(UiMode.GBA, ThemeResolver.forGame(UiMode.DEFAULT, null, Platform.GBA))
    }

    @Test
    fun `script games default to PC mode and the app screens to the global choice`() {
        listOf(Platform.RPGMAKER, Platform.RENPY, Platform.RPGMAKER_MV).forEach {
            assertEquals(UiMode.PC, ThemeResolver.forGame(UiMode.DEFAULT, null, it))
        }
        assertEquals(UiMode.NDS, ThemeResolver.forApp(UiMode.NDS))
        assertEquals(UiMode.GBA, ThemeResolver.forApp(UiMode.DEFAULT))
        assertEquals(UiMode.PC, ThemeResolver.forApp(UiMode.DEFAULT, fallback = UiMode.PC))
    }

    @Test
    fun `the registry returns a mode, and falls back to the first when one is missing`() {
        val gba = fake(UiMode.GBA, 0xFFFF9C00)
        val reg = ThemeRegistry(listOf(gba, fake(UiMode.PC, 0xFF112233)))
        assertEquals(UiMode.PC, reg.get(UiMode.PC).id)
        assertEquals(gba, reg.get(UiMode.NDS))
        assertThrows(IllegalArgumentException::class.java) { ThemeRegistry(emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { ThemeRegistry(listOf(fake(UiMode.DEFAULT, 0xFF000000))) }
        assertThrows(IllegalArgumentException::class.java) { ThemeRegistry(listOf(gba, gba)) }
    }

    @Test
    fun `the accessibility variant lifts targets to 48 dp and never lowers a larger one`() {
        val s = ThemeSpacing(16f, 26f, 40f, 74f, 40f, 40f).accessible()
        assertEquals(48f, s.minTouchTargetDp, 0f)
        assertEquals(48f, s.toolbarDp, 0f)
        assertEquals(48f, s.listRowDp, 0f)
        assertEquals(74f, s.libraryRowDp, 0f)
        assertEquals(56f, ThemeSpacing(16f, 26f, 56f, 74f, 56f, 56f).accessible().toolbarDp, 0f)
    }

    @Test
    fun `colour tokens fill Material's slots`() {
        val scheme = fake(UiMode.GBA, 0xFFFF9C00).colors.toColorScheme()
        assertEquals(Color(0xFFFF9C00.toInt()), scheme.primary)
        assertEquals(Color(0xFF29B6F6.toInt()), scheme.secondary)
        assertEquals(Color(0xFF303030.toInt()), scheme.surface)
    }

    @Test
    fun `switching the mode recomposes with no restart`() {
        var mode by mutableStateOf<ThemeMode>(fake(UiMode.GBA, 0xFFFF9C00))
        var seen = ""
        var primary = Color.Unspecified
        compose.setContent {
            PocketverseTheme(mode) {
                seen = PocketTheme.mode.id.id
                primary = MaterialTheme.colorScheme.primary
                Text(seen)
            }
        }
        assertEquals("gba", seen)
        assertEquals(Color(0xFFFF9C00.toInt()), primary)
        mode = fake(UiMode.PC, 0xFF112233)
        compose.waitForIdle()
        assertEquals("pc", seen)
        assertEquals(Color(0xFF112233.toInt()), primary)
    }

    @Test
    fun `accessibility raises spacing through the host`() {
        var target = 0f
        compose.setContent { PocketverseTheme(fake(UiMode.GBA, 0xFFFF9C00), accessibility = true) { target = PocketTheme.mode.spacing.minTouchTargetDp } }
        compose.waitForIdle()
        assertTrue(target >= 48f)
    }
}
