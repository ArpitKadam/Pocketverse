// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.ExitReason
import com.pocketverse.engine.api.api.LoadResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.pocketverse.engine.api.api.StateResult

class PlayerControllerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun controller(e: FakeEngine?, supported: Boolean = true) = PlayerController(FakeProvider(e, supported), testRequest(tmp.root)) { it() }

    private fun started(): Pair<PlayerController, FakeEngine> {
        val e = FakeEngine(Any())
        return controller(e).also { it.start() } to e
    }

    @Test
    fun `cheat codes set before the start reach the engine on load, later ones at once`() {
        val e = FakeEngine(Any())
        val c = controller(e)
        c.setCheatCodes(listOf("A"))
        c.start()
        assertEquals(listOf(listOf("A")), e.cheatCodes)
        c.setCheatCodes(listOf("A", "B"))
        assertEquals(listOf(listOf("A"), listOf("A", "B")), e.cheatCodes)
    }

    @Test
    fun `leaving without saving skips the resume state but still stops the engine`() {
        val (c, e) = started()
        c.finish(saveResume = false)
        assertTrue(e.calls.none { it.startsWith("save:") })
        assertTrue("stop" in e.calls)
    }

    @Test
    fun `leaving normally writes the resume state`() {
        val (c, e) = started()
        c.finish()
        assertTrue(e.calls.any { it.startsWith("save:") })
    }

    @Test
    fun `a chosen speed reaches the engine and fast forward follows it`() {
        val (c, e) = started()
        c.setSpeed(8)
        assertEquals(8, c.speed.value)
        assertTrue(c.fastForward.value)
        c.setSpeed(1)
        assertEquals(listOf("speed:8", "speed:1"), e.calls.filter { it.startsWith("speed") })
        assertEquals(false, c.fastForward.value)
    }

    @Test
    fun `session time counts from the start`() {
        val (c, _) = started()
        assertTrue(c.sessionMillis(System.currentTimeMillis() + 5_000) >= 5_000)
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
        val c = controller(null, supported = false)
        c.start()
        assertTrue(c.state.value is PlayerUiState.Failed)
        assertNull(c.engine)
        assertNull(c.finish())
    }

    @Test
    fun `a failed load shows the engine's message and closes the engine`() {
        val e = FakeEngine(Any(), LoadResult.Failed("The game file is missing."))
        val c = controller(e)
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
    fun `reset stops this engine and plays on in a new one that does not load the resume state`() {
        val first = FakeEngine(Any())
        val second = FakeEngine(Any())
        val c = PlayerController(FakeProvider(mutableListOf(first, second)), testRequest(tmp.root)) { it() }
        c.slots.file(StateSlot.Auto).also { it.parentFile!!.mkdirs(); it.writeBytes(byteArrayOf(9)) }
        c.start()
        c.openMenu()

        c.reset()

        assertEquals(listOf("load", "start", "pause", "stop", "close"), first.calls)
        assertEquals(listOf("load", "start"), second.calls)
        assertEquals(second, c.engine)
        assertEquals(PlayerUiState.Playing, c.state.value)
        second.readyListener!!.invoke()
        assertEquals(false, second.calls.any { it.startsWith("load:") }) // a fresh start, not the resume state
    }

    @Test
    fun `reset outside the menu does nothing`() {
        val (c, e) = started()
        c.reset()
        assertEquals(listOf("load", "start"), e.calls)
    }

    @Test
    fun `play time from before a reset is counted in the result`() {
        val first = FakeEngine(Any())
        val second = FakeEngine(Any())
        val c = PlayerController(FakeProvider(mutableListOf(first, second)), testRequest(tmp.root)) { it() }
        c.start()
        c.openMenu()
        c.reset()
        val result = c.finish()
        assertEquals(2 * 1234L, result!!.playTimeMillis) // the fake reports 1234 ms per engine
    }

    @Test
    fun `a reset that cannot start the new engine ends in a failure message`() {
        val first = FakeEngine(Any())
        val second = FakeEngine(Any(), com.pocketverse.engine.api.api.LoadResult.Failed("The game file is missing."))
        val c = PlayerController(FakeProvider(mutableListOf(first, second)), testRequest(tmp.root)) { it() }
        c.start()
        c.openMenu()
        c.reset()
        assertEquals(PlayerUiState.Failed("The game file is missing."), c.state.value)
        assertNull(c.engine)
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
        c.openMenu(); c.onHostPause(); c.onHostResume()
        assertEquals(PlayerUiState.Ended, c.state.value)
        assertEquals(listOf("load", "start", "save:auto.state", "stop", "close"), e.calls)
    }

    @Test
    fun `finishing saves the automatic state before stopping`() {
        val (c, e) = started()
        c.finish()
        assertEquals(listOf("load", "start", "save:auto.state", "stop", "close"), e.calls)
        assertEquals(false, c.slots.info(StateSlot.Auto).isEmpty)
    }

    @Test
    fun `going to the background saves the automatic state first, then pauses`() {
        val (c, e) = started()
        c.onHostPause()
        assertEquals(listOf("load", "start", "save:auto.state", "pause"), e.calls)
    }

    @Test
    fun `an existing automatic state is loaded once, when the engine says it is ready`() {
        val e = FakeEngine(Any())
        val c = controller(e)
        c.slots.file(StateSlot.Auto).also { it.parentFile!!.mkdirs(); it.writeBytes(byteArrayOf(9)) }
        c.start()
        assertEquals(listOf("load", "start"), e.calls) // not ready yet: nothing loaded
        e.readyListener!!.invoke()
        e.readyListener!!.invoke()
        assertEquals(listOf("load", "start", "load:auto.state"), e.calls)
    }

    @Test
    fun `without an automatic state the game just starts`() {
        val (_, e) = started()
        e.readyListener!!.invoke()
        assertEquals(listOf("load", "start"), e.calls)
    }

    @Test
    fun `an automatic state the engine rejects is ignored and the game keeps running`() {
        val e = FakeEngine(Any()).also { it.loadStateResult = StateResult.Failed("older emulator") }
        val c = controller(e)
        c.slots.file(StateSlot.Auto).also { it.parentFile!!.mkdirs(); it.writeBytes(byteArrayOf(9)) }
        c.start()
        e.readyListener!!.invoke()
        assertEquals(PlayerUiState.Playing, c.state.value)
    }

    @Test
    fun `a failed session does not overwrite the automatic state`() {
        val (c, e) = started()
        e.failureListener!!.invoke("boom")
        c.autosave()
        c.finish()
        assertEquals(false, e.calls.any { it.startsWith("save:") })
    }

    @Test
    fun `slots save and load through the engine and delete removes the files`() {
        val (c, e) = started()
        assertEquals(StateResult.Done, c.saveSlot(StateSlot.Numbered(3)))
        assertEquals(StateResult.Done, c.loadSlot(StateSlot.Numbered(3)))
        assertEquals(listOf("save:slot3.state", "load:slot3.state"), e.calls.drop(2))
        assertEquals(false, c.slots.info(StateSlot.Numbered(3)).isEmpty)
        c.deleteSlot(StateSlot.Numbered(3))
        assertEquals(true, c.slots.info(StateSlot.Numbered(3)).isEmpty)
    }
}
