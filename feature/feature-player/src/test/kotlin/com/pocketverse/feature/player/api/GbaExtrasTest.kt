// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.PadButton
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GbaExtrasTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun started(): Pair<PlayerController, FakeEngine> {
        val e = FakeEngine(Any())
        return PlayerController(FakeProvider(e, true), testRequest(tmp.root)) { it() }.also { it.start() } to e
    }

    @Test
    fun `the GBA has the quick slot and seven numbered slots`() {
        val (c, _) = started()
        val slots = c.slots.list().map { it.slot }
        assertEquals(StateSlot.Quick, slots.first())
        assertEquals(8, slots.size)
        assertEquals(7, c.slots.numbered)
        // The DS keeps eight numbered slots.
        assertEquals(9, StateSlots(testRequest(tmp.root).paths).list().size)
    }

    @Test
    fun `quick save and quick load use the separate quick slot and say so`() {
        val (c, e) = started()
        c.quickSave()
        assertTrue(e.calls.contains("save:quick.state"))
        assertEquals("Quick saved", c.notice.value)
        c.clearNotice()
        assertNull(c.notice.value)
        c.quickLoad()
        assertTrue(e.calls.contains("load:quick.state"))
        assertEquals("Quick loaded", c.notice.value)
    }

    @Test
    fun `fast forward toggles between normal and double speed`() {
        val (c, e) = started()
        assertFalse(c.fastForward.value)
        c.toggleFastForward()
        assertTrue(c.fastForward.value)
        c.toggleFastForward()
        assertFalse(c.fastForward.value)
        assertEquals(listOf("speed:2", "speed:1"), e.calls.filter { it.startsWith("speed") })
    }

    @Test
    fun `a screenshot goes to the game's screenshots folder named by the time`() {
        val (c, e) = started()
        c.screenshot(LocalDateTime.of(2026, 12, 3, 9, 5, 7))
        assertTrue(e.calls.contains("shot:screenshots/20261203-090507.png"))
        assertEquals("Screenshot saved", c.notice.value)
    }

    @Test
    fun `controls are tweaked per orientation and applied over the default layout`() {
        val base = PadLayouts.gba(411f, 914f)
        val dpad = base.controls.first { it.kind == PadKind.DPAD }
        val o = PadOverrides().moved(dpad.key, 20f, -10f).scaled(dpad.key, 1.5f)
        val moved = base.withOverrides(o).controls.first { it.kind == PadKind.DPAD }
        assertEquals(dpad.box.centerX + 20f, moved.box.centerX, 0.01f)
        assertEquals(dpad.box.centerY - 10f, moved.box.centerY, 0.01f)
        assertEquals(dpad.box.width * 1.5f, moved.box.width, 0.01f)
        // Controls that were not touched stay where they were.
        val a = base.controls.first { it.button == PadButton.A }
        assertEquals(a, base.withOverrides(o).controls.first { it.button == PadButton.A })
        assertEquals(base, base.withOverrides(PadOverrides()))
    }

    @Test
    fun `the scale is kept within limits and a layout round trips through its file`() {
        assertEquals(PadOverrides.MAX_SCALE, PadOverrides().scaled("X", 9f).tweaks.getValue("X").scale, 0f)
        val dir = File(tmp.root, "controls")
        val store = PadOverridesStore(dir)
        assertTrue(store.load(false).isEmpty)
        val o = PadOverrides().moved("ROUND:A", 5f, 6f).scaled("ROUND:A", 1.2f)
        store.save(false, o)
        assertEquals(o.tweaks, store.load(false).tweaks)
        assertTrue(store.load(true).isEmpty) // the other orientation is separate
        store.save(false, PadOverrides())
        assertFalse(File(dir, "portrait.json").exists())
    }
}
