// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.ExitReason
import com.pocketverse.engine.api.api.LoadResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerControllerTest {
    private fun started(): Pair<PlayerController, FakeEngine> {
        val e = FakeEngine(Any())
        return PlayerController(FakeProvider(e), testRequest()).also { it.start() } to e
    }

    @Test
    fun `start loads, starts and plays`() {
        val (c, e) = started()
        assertEquals(PlayerUiState.Playing, c.state.value)
        assertEquals(listOf("load", "start"), e.calls)
        assertEquals(e, c.engine)
    }

    @Test
    fun `an unsupported engine is a plain message and nothing is created`() {
        val c = PlayerController(FakeProvider(null, supported = false), testRequest())
        c.start()
        assertTrue(c.state.value is PlayerUiState.Failed)
        assertNull(c.engine)
        assertNull(c.finish())
    }

    @Test
    fun `a failed load shows the engine's message and closes the engine`() {
        val e = FakeEngine(Any(), LoadResult.Failed("The game file is missing."))
        val c = PlayerController(FakeProvider(e), testRequest())
        c.start()
        assertEquals(PlayerUiState.Failed("The game file is missing."), c.state.value)
        assertNull(c.engine)
        assertTrue("close" in e.calls)
    }

    @Test
    fun `a failure reported while playing replaces the state`() {
        val (c, e) = started()
        e.failureListener!!.invoke("The game could not be opened.")
        assertEquals(PlayerUiState.Failed("The game could not be opened."), c.state.value)
    }

    @Test
    fun `the menu pauses the game and closing it resumes`() {
        val (c, e) = started()
        c.openMenu()
        assertEquals(PlayerUiState.Menu, c.state.value)
        assertEquals(EngineState.PAUSED, e.lifecycle.state)
        c.closeMenu()
        assertEquals(PlayerUiState.Playing, c.state.value)
        assertEquals(EngineState.RUNNING, e.lifecycle.state)
    }

    @Test
    fun `reset resets and returns to the game`() {
        val (c, e) = started()
        c.openMenu()
        c.reset()
        assertTrue("reset" in e.calls)
        assertEquals(PlayerUiState.Playing, c.state.value)
        assertEquals(EngineState.RUNNING, e.lifecycle.state)
    }

    @Test
    fun `backgrounding pauses and foregrounding resumes`() {
        val (c, e) = started()
        c.onHostPause()
        assertEquals(EngineState.PAUSED, e.lifecycle.state)
        c.onHostResume()
        assertEquals(EngineState.RUNNING, e.lifecycle.state)
    }

    @Test
    fun `foregrounding with the menu open keeps the game paused`() {
        val (c, e) = started()
        c.openMenu()
        c.onHostPause()
        c.onHostResume()
        assertEquals(EngineState.PAUSED, e.lifecycle.state)
        c.closeMenu()
        assertEquals(EngineState.RUNNING, e.lifecycle.state)
    }

    @Test
    fun `opening the menu while backgrounded does not pause twice, and closing it stays paused`() {
        val (c, e) = started()
        c.onHostPause()
        c.openMenu()
        c.closeMenu()
        assertEquals(EngineState.PAUSED, e.lifecycle.state)
        c.onHostResume()
        assertEquals(EngineState.RUNNING, e.lifecycle.state)
    }

    @Test
    fun `finish stops once, closes, and returns the result every time`() {
        val (c, e) = started()
        val r = c.finish()
        assertNotNull(r)
        assertEquals(ExitReason.USER_QUIT, r!!.reason)
        assertEquals(PlayerUiState.Ended, c.state.value)
        assertEquals(r, c.finish())
        assertEquals(1, e.calls.count { it == "stop" })
        assertEquals(1, e.calls.count { it == "close" })
    }

    @Test
    fun `calls after a finish do nothing`() {
        val (c, e) = started()
        c.finish()
        c.openMenu(); c.onHostPause(); c.onHostResume(); c.reset()
        assertEquals(PlayerUiState.Ended, c.state.value)
        assertEquals(listOf("load", "start", "stop", "close"), e.calls)
    }
}
