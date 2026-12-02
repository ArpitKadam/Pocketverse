// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.scripthost.api

import android.view.KeyEvent
import com.pocketverse.engine.api.api.PadButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptPadTest {
    /** A phone held upright, 720 x 1600 pixels. */
    private val portrait = ScriptPadGeometry(720f, 1600f)

    @Test
    fun `a confirm and a cancel key reach both engines`() {
        assertEquals(KeyEvent.KEYCODE_ENTER, ScriptKeys.keyCode(PadButton.A))
        assertEquals(KeyEvent.KEYCODE_X, ScriptKeys.keyCode(PadButton.B))
        assertEquals(KeyEvent.KEYCODE_DPAD_UP, ScriptKeys.keyCode(PadButton.UP))
        assertEquals(KeyEvent.KEYCODE_DPAD_RIGHT, ScriptKeys.keyCode(PadButton.RIGHT))
    }

    @Test
    fun `buttons with no script-engine key send nothing`() {
        listOf(PadButton.START, PadButton.SELECT, PadButton.L, PadButton.R, PadButton.X, PadButton.Y)
            .forEach { assertNull(it.name, ScriptKeys.keyCode(it)) }
    }

    @Test
    fun `a finger on the centre of the d-pad presses nothing`() {
        assertEquals(emptySet<PadButton>(), portrait.buttonsAt(portrait.dpadX, portrait.dpadY))
    }

    @Test
    fun `each d-pad arm presses its own direction`() {
        val x = portrait.dpadX
        val y = portrait.dpadY
        val reach = portrait.dpadRadius * 0.6f
        assertEquals(setOf(PadButton.UP), portrait.buttonsAt(x, y - reach))
        assertEquals(setOf(PadButton.DOWN), portrait.buttonsAt(x, y + reach))
        assertEquals(setOf(PadButton.LEFT), portrait.buttonsAt(x - reach, y))
        assertEquals(setOf(PadButton.RIGHT), portrait.buttonsAt(x + reach, y))
    }

    @Test
    fun `a diagonal on the d-pad presses two directions`() {
        val reach = portrait.dpadRadius * 0.6f
        assertEquals(setOf(PadButton.UP, PadButton.RIGHT), portrait.buttonsAt(portrait.dpadX + reach, portrait.dpadY - reach))
    }

    @Test
    fun `a and b are separate circles at the bottom right`() {
        assertEquals(setOf(PadButton.A), portrait.buttonsAt(portrait.aX, portrait.aY))
        assertEquals(setOf(PadButton.B), portrait.buttonsAt(portrait.bX, portrait.bY))
        assertTrue(portrait.bX < portrait.aX)
    }

    @Test
    fun `the menu button is top right and nothing else is`() {
        assertTrue(portrait.isMenuAt(portrait.menuX, portrait.menuY))
        assertFalse(portrait.isMenuAt(portrait.aX, portrait.aY))
        assertFalse(portrait.isMenuAt(portrait.dpadX, portrait.dpadY))
    }

    @Test
    fun `the same layout works sideways`() {
        val landscape = ScriptPadGeometry(1600f, 720f)
        assertEquals(setOf(PadButton.A), landscape.buttonsAt(landscape.aX, landscape.aY))
        assertTrue(landscape.isMenuAt(landscape.menuX, landscape.menuY))
        assertEquals(portrait.dpadRadius, landscape.dpadRadius, 0.001f)
    }
}
