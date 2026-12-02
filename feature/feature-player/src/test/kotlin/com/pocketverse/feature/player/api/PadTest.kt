// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.PadButton
import com.pocketverse.engine.api.api.PadState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PadTest {
    private val portrait = PadLayouts.gba(411.4f, 914.3f)
    private val landscape = PadLayouts.gba(914.3f, 411.4f)

    private fun PadLayout.control(button: PadButton) = controls.first { it.button == button }
    private fun PadLayout.dpad() = controls.first { it.kind == PadKind.DPAD }

    @Test
    fun `the gba pad has no X or Y and one of each other button`() {
        val buttons = portrait.controls.mapNotNull { it.button }
        assertEquals(setOf(PadButton.A, PadButton.B, PadButton.L, PadButton.R, PadButton.START, PadButton.SELECT), buttons.toSet())
        assertEquals(buttons.size, buttons.toSet().size)
    }

    @Test
    fun `portrait follows the observed melonds percentages`() {
        // A at 80.8 %, 84.7 % of 411.4 x 914.3 dp
        val a = portrait.control(PadButton.A).box
        assertEquals(0.808f * 411.4f, a.left, 0.5f)
        assertEquals(0.847f * 914.3f, a.top, 0.5f)
        assertEquals(43f, a.width, 0.01f)
        val dpad = portrait.dpad().box
        assertEquals(130f, dpad.width, 0.01f)
        assertEquals(0.064f * 411.4f, dpad.left, 0.5f)
    }

    @Test
    fun `portrait picture is full width, 3 to 2, below the cutout, and clear of the controls`() {
        val l = PadLayouts.gba(411.4f, 914.3f, topInset = 37f)
        assertEquals(37f, l.screen.top, 0.01f)
        assertEquals(411.4f, l.screen.width, 0.01f)
        assertEquals(411.4f / 1.5f, l.screen.height, 0.01f)
        l.controls.forEach { assertTrue("${it.label} overlaps the picture", it.box.top >= l.screen.bottom) }
    }

    @Test
    fun `landscape keeps every control on screen`() {
        landscape.controls.forEach {
            assertTrue("${it.label} left", it.box.left >= 0f)
            assertTrue("${it.label} top", it.box.top >= 0f)
            assertTrue("${it.label} right ${it.box.right}", it.box.right <= 914.3f + 0.01f)
            assertTrue("${it.label} bottom ${it.box.bottom}", it.box.bottom <= 411.4f + 0.01f)
        }
        assertTrue(landscape.screen.height == 411.4f && landscape.screen.width > landscape.screen.height)
    }

    @Test
    fun `landscape puts the dpad bottom left and the face buttons bottom right`() {
        val dpad = landscape.dpad().box
        val a = landscape.control(PadButton.A).box
        assertTrue(dpad.centerX < 914.3f / 2 && dpad.centerY > 411.4f / 2)
        assertTrue(a.centerX > 914.3f / 2 && a.centerY > 411.4f / 2)
        assertEquals(49f, dpad.left, 0.01f)
    }

    @Test
    fun `a finger on a button presses it, a finger on nothing presses nothing`() {
        val a = portrait.control(PadButton.A).box
        assertEquals(setOf(PadButton.A), portrait.buttonsAt(a.centerX, a.centerY))
        assertEquals(emptySet<PadButton>(), portrait.buttonsAt(5f, 400f))
    }

    @Test
    fun `slightly outside a button still counts, far outside does not`() {
        val b = portrait.control(PadButton.B).box
        assertEquals(setOf(PadButton.B), portrait.buttonsAt(b.right + 5f, b.centerY))
        assertFalse(PadButton.B in portrait.buttonsAt(b.right + 40f, b.centerY))
    }

    @Test
    fun `the cross gives one direction, two for a diagonal, none in the centre`() {
        val d = portrait.dpad().box
        assertEquals(setOf(PadButton.UP), portrait.buttonsAt(d.centerX, d.top + 5f))
        assertEquals(setOf(PadButton.LEFT), portrait.buttonsAt(d.left + 5f, d.centerY))
        assertEquals(setOf(PadButton.RIGHT, PadButton.DOWN), portrait.buttonsAt(d.centerX + 25f, d.centerY + 25f))
        assertEquals(emptySet<PadButton>(), portrait.buttonsAt(d.centerX, d.centerY))
    }

    @Test
    fun `a finger on a button that overlaps the cross corner presses only the button`() {
        val select = portrait.control(PadButton.SELECT).box
        val d = portrait.dpad().box
        // the corner of the cross's box that lies under SELECT
        val x = (select.left + d.right) / 2f
        val y = (select.top + d.bottom) / 2f
        assertEquals(setOf(PadButton.SELECT), portrait.buttonsAt(x, y))
    }

    @Test
    fun `the menu button is a tap target that presses no pad button`() {
        val menu = portrait.controls.first { it.kind == PadKind.MENU }.box
        assertTrue(portrait.menuAt(menu.centerX, menu.centerY))
        assertEquals(emptySet<PadButton>(), portrait.buttonsAt(menu.centerX, menu.centerY))
        assertFalse(portrait.menuAt(5f, 5f))
    }

    @Test
    fun `pad state sends only changes`() {
        val events = mutableListOf<Pair<PadButton, Boolean>>()
        val s = PadState { b, p -> events += b to p }
        s.update(setOf(PadButton.A))
        s.update(setOf(PadButton.A, PadButton.UP))
        s.update(setOf(PadButton.UP))
        s.update(setOf(PadButton.UP))
        s.releaseAll()
        assertEquals(
            listOf(PadButton.A to true, PadButton.UP to true, PadButton.A to false, PadButton.UP to false),
            events,
        )
    }

    private val dsPortrait = PadLayouts.nds(411.4f, 914.3f, topInset = 37f)
    private val dsLandscape = PadLayouts.nds(914.3f, 411.4f)

    @Test
    fun `the ds pad adds X and Y and keeps the six gba buttons`() {
        val buttons = dsPortrait.controls.mapNotNull { it.button }.toSet()
        assertEquals(setOf(PadButton.A, PadButton.B, PadButton.X, PadButton.Y, PadButton.L, PadButton.R, PadButton.START, PadButton.SELECT), buttons)
        // the gba layout is unchanged by the ds one
        assertFalse(PadButton.X in portrait.controls.mapNotNull { it.button })
    }

    @Test
    fun `ds portrait stacks the two screens, full width, below the cutout and above the controls`() {
        assertEquals(37f, dsPortrait.screen.top, 0.01f)
        assertEquals(411.4f, dsPortrait.screen.width, 0.01f)
        assertEquals(411.4f * 1.5f, dsPortrait.screen.height, 0.01f) // 256 x 384
        dsPortrait.controls.forEach { assertTrue("${it.label} overlaps the screens", it.box.top >= dsPortrait.screen.bottom) }
        assertFalse(dsPortrait.landscape)
    }

    @Test
    fun `ds landscape puts the screens side by side across the width and keeps controls on screen`() {
        assertTrue(dsLandscape.landscape)
        assertEquals(914.3f, dsLandscape.screen.width, 0.01f)
        assertEquals(914.3f * 3f / 8f, dsLandscape.screen.height, 0.01f) // 512 x 192
        assertEquals(0f, dsLandscape.screen.top, 0.01f)
        dsLandscape.controls.forEach {
            assertTrue(it.label, it.box.left >= 0f && it.box.right <= 914.3f + 0.01f && it.box.top >= 0f && it.box.bottom <= 411.4f + 0.01f)
        }
    }

    @Test
    fun `a very wide screen fits the two screens by height and centres them`() {
        val l = PadLayouts.nds(1200f, 400f) // 8:3 across the full width would be 450 dp tall
        assertEquals(400f * 8f / 3f, l.screen.width, 0.5f)
        assertEquals(400f, l.screen.height, 0.5f)
        assertEquals((1200f - l.screen.width) / 2f, l.screen.left, 0.5f)
    }

    @Test
    fun `the diamond has X above A and B below, Y to the left`() {
        val x = dsLandscape.control(PadButton.X).box
        val y = dsLandscape.control(PadButton.Y).box
        val a = dsLandscape.control(PadButton.A).box
        val b = dsLandscape.control(PadButton.B).box
        assertTrue(x.centerY < a.centerY && b.centerY > a.centerY)
        assertTrue(y.centerX < a.centerX && Math.abs(y.centerY - a.centerY) < 1f)
        assertEquals(setOf(PadButton.X), dsLandscape.buttonsAt(x.centerX, x.centerY))
    }

    @Test
    fun `a finger on the screen area and not on a control is not a button press`() {
        val s = dsPortrait.screen
        assertTrue(s.contains(s.centerX, s.centerY))
        assertEquals(emptySet<PadButton>(), dsPortrait.buttonsAt(s.centerX, s.centerY))
        assertFalse(s.contains(s.centerX, s.bottom + 5f))
    }
}
