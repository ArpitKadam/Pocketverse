// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NdsLayoutTest {
    @Test
    fun `automatic stacks the screens upright and puts them side by side sideways`() {
        assertFalse(PadLayouts.nds(411f, 914f).sideBySide)
        assertTrue(PadLayouts.nds(914f, 411f).sideBySide)
    }

    @Test
    fun `side by side can be forced upright and keeps the installed control placement`() {
        val auto = PadLayouts.nds(411f, 914f)
        val side = PadLayouts.nds(411f, 914f, screens = DsScreens.SIDE_BY_SIDE)
        assertTrue(side.sideBySide)
        assertEquals(411f, side.screen.width, 0.01f)
        assertEquals(411f * 3f / 8f, side.screen.height, 0.01f)
        assertEquals(auto.controls, side.controls)
    }

    @Test
    fun `stacked can be forced sideways`() {
        val l = PadLayouts.nds(914f, 411f, screens = DsScreens.STACKED)
        assertFalse(l.sideBySide)
        assertEquals(411f, l.screen.height, 0.01f)
        assertEquals(411f * 2f / 3f, l.screen.width, 0.01f)
    }

    @Test
    fun `the GBA layout is unchanged by the DS arrangement`() {
        assertFalse(PadLayouts.gba(411f, 914f).sideBySide)
    }
}
