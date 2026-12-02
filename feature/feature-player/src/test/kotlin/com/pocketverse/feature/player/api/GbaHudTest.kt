// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GbaHudTest {
    @Test
    fun `clock is twelve hour with am and pm`() {
        assertEquals("12:00 am", formatClock(LocalTime.of(0, 0)))
        assertEquals("2:28 am", formatClock(LocalTime.of(2, 28)))
        assertEquals("12:05 pm", formatClock(LocalTime.of(12, 5)))
        assertEquals("11:59 pm", formatClock(LocalTime.of(23, 59)))
    }

    @Test
    fun `battery is a whole percent and null when unknown`() {
        assertEquals(100, batteryPercent(100, 100))
        assertEquals(50, batteryPercent(127, 254))
        assertEquals(33, batteryPercent(1, 3))
        assertNull(batteryPercent(-1, 100))
        assertNull(batteryPercent(50, 0))
    }
}
