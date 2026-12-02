// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.PadButton
import org.junit.Assert.assertEquals
import org.junit.Test

class ControllerOptionsTest {
    private val sent = mutableListOf<Pair<PadButton, Boolean>>()
    private val filter = ButtonFilter { b, p -> sent += b to p }

    @Test
    fun `buttons pass straight through by default`() {
        filter.set(PadButton.A, true)
        filter.set(PadButton.A, false)
        assertEquals(listOf(PadButton.A to true, PadButton.A to false), sent)
    }

    @Test
    fun `autofire alternates while held and stops on release`() {
        filter.options = ControllerOptions(turboA = true)
        filter.set(PadButton.A, true)
        filter.tick(false)
        filter.tick(true)
        filter.set(PadButton.A, false)
        filter.tick(true)
        assertEquals(listOf(PadButton.A to true, PadButton.A to false, PadButton.A to true, PadButton.A to false), sent)
    }

    @Test
    fun `autofire leaves the other buttons alone`() {
        filter.options = ControllerOptions(turboA = true)
        filter.set(PadButton.B, true)
        filter.tick(false)
        assertEquals(listOf(PadButton.B to true), sent)
    }

    @Test
    fun `latched shoulders hold on one tap and let go on the next`() {
        filter.options = ControllerOptions(latchShoulders = true)
        filter.set(PadButton.L, true)
        filter.set(PadButton.L, false)
        assertEquals(listOf(PadButton.L to true), sent)
        filter.set(PadButton.L, true)
        filter.set(PadButton.L, false)
        assertEquals(listOf(PadButton.L to true, PadButton.L to false), sent)
    }

    @Test
    fun `turning latching off lets go of a held shoulder`() {
        filter.options = ControllerOptions(latchShoulders = true)
        filter.set(PadButton.R, true)
        filter.options = ControllerOptions()
        assertEquals(listOf(PadButton.R to true, PadButton.R to false), sent)
    }

    @Test
    fun `release all lets go of everything`() {
        filter.set(PadButton.A, true)
        filter.set(PadButton.UP, true)
        filter.releaseAll()
        assertEquals(setOf(PadButton.A to false, PadButton.UP to false), sent.drop(2).toSet())
    }

    @Test
    fun `play time is minutes and seconds`() {
        assertEquals("0:00", formatPlayTime(-5))
        assertEquals("3:07", formatPlayTime(187_000))
        assertEquals("62:01", formatPlayTime(3_721_000))
    }
}
