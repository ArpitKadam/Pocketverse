// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.LoadResult
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.pocketverse.engine.api.api.StateResult
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun controller(): Pair<PlayerController, FakeEngine> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val e = FakeEngine(fakeView(context))
        return PlayerController(FakeProvider(e), testRequest(tmp.root)) { it() }.also { it.start() } to e
    }

    @Test
    fun `while playing the game view is shown and no menu`() {
        val (c, _) = controller()
        compose.setContent { PlayerScreen(c, onClose = {}) }
        compose.onNodeWithTag(PlayerTags.GAME_VIEW).assertIsDisplayed()
        compose.onNodeWithTag(PlayerTags.MENU).assertDoesNotExist()
    }

    @Test
    fun `the menu lists resume, reset and exit, and resume closes it`() {
        val (c, e) = controller()
        compose.setContent { PlayerScreen(c, onClose = {}) }
        compose.runOnIdle { c.openMenu() }
        compose.onNodeWithTag(PlayerTags.MENU).assertIsDisplayed()
        compose.onNodeWithTag(PlayerTags.MENU_RESET).assertIsDisplayed()
        compose.onNodeWithTag(PlayerTags.MENU_EXIT).assertIsDisplayed()
        compose.onNodeWithTag(PlayerTags.MENU_RESUME).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(PlayerTags.MENU).assertDoesNotExist()
        assertEquals(EngineState.RUNNING, e.lifecycle.state)
    }

    @Test
    fun `exit ends the session and closes the screen`() {
        val (c, e) = controller()
        var closed = 0
        compose.setContent { PlayerScreen(c, onClose = { closed++ }) }
        compose.runOnIdle { c.openMenu() }
        compose.onNodeWithTag(PlayerTags.MENU_EXIT).performClick()
        compose.onNodeWithTag(PlayerTags.EXIT_SAVE).performClick()
        compose.waitForIdle()
        assertEquals(1, closed)
        assertEquals(true, "stop" in e.calls)
        assertEquals(true, e.calls.any { it.startsWith("save:") })
    }

    @Test
    fun `exit without saving leaves no resume state`() {
        val (c, e) = controller()
        var closed = 0
        compose.setContent { PlayerScreen(c, onClose = { closed++ }) }
        compose.runOnIdle { c.openMenu() }
        compose.onNodeWithTag(PlayerTags.MENU_EXIT).performClick()
        compose.onNodeWithTag(PlayerTags.EXIT_DONT_SAVE).performClick()
        compose.waitForIdle()
        assertEquals(1, closed)
        assertEquals(true, e.calls.none { it.startsWith("save:") })
    }

    @Test
    fun `cancelling the exit dialog keeps playing in the menu`() {
        val (c, e) = controller()
        compose.setContent { PlayerScreen(c, onClose = {}) }
        compose.runOnIdle { c.openMenu() }
        compose.onNodeWithTag(PlayerTags.MENU_EXIT).performClick()
        compose.onNodeWithTag(PlayerTags.EXIT_CANCEL).performClick()
        compose.waitForIdle()
        assertEquals(true, "stop" !in e.calls)
        compose.onNodeWithTag(PlayerTags.MENU).assertExists()
    }

    @Test
    fun `the speed dialog sets the speed`() {
        val (c, e) = controller()
        compose.setContent { PlayerScreen(c, onClose = {}) }
        compose.runOnIdle { c.openMenu() }
        compose.onNodeWithTag(PlayerTags.MENU_SPEED).performClick()
        compose.onNodeWithTag(PlayerTags.SPEED_PREFIX + 4).performClick()
        compose.waitForIdle()
        assertEquals(true, "speed:4" in e.calls)
    }

    @Test
    fun `a failed start shows the message and ok leaves`() {
        val e = FakeEngine(Any(), LoadResult.Failed("The game file is missing."))
        val c = PlayerController(FakeProvider(e), testRequest(tmp.root)) { it() }.also { it.start() }
        var closed = 0
        compose.setContent { PlayerScreen(c, onClose = { closed++ }) }
        compose.onNodeWithTag(PlayerTags.FAILED).assertIsDisplayed()
        compose.onNodeWithTag(PlayerTags.FAILED_OK).performClick()
        compose.waitForIdle()
        assertEquals(1, closed)
    }

    @Test
    fun `save state opens the slot list and tapping a slot saves there`() {
        val (c, e) = controller()
        compose.setContent { PlayerScreen(c, onClose = {}) }
        compose.runOnIdle { c.openMenu() }
        compose.onNodeWithTag(PlayerTags.MENU_SAVE).performClick()
        compose.onNodeWithTag(PlayerTags.SLOT_DIALOG).assertIsDisplayed()
        compose.onNodeWithTag(PlayerTags.slot("quick")).assertIsDisplayed()
        compose.onNodeWithTag(PlayerTags.slot("slot2")).performClick()
        compose.waitForIdle()
        assertEquals(true, "save:slot2.state" in e.calls)
        compose.onNodeWithTag(PlayerTags.SLOT_DIALOG).assertDoesNotExist()
        compose.onNodeWithTag(PlayerTags.MENU).assertIsDisplayed()
    }

    @Test
    fun `load state offers only filled slots and resumes the game after loading`() {
        val (c, e) = controller()
        c.saveSlot(StateSlot.Quick)
        compose.setContent { PlayerScreen(c, onClose = {}) }
        compose.runOnIdle { c.openMenu() }
        compose.onNodeWithTag(PlayerTags.MENU_LOAD).performClick()
        compose.onNodeWithTag(PlayerTags.slot("slot1")).assertIsNotEnabled()
        compose.onNodeWithTag(PlayerTags.slot("quick")).assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(true, "load:quick.state" in e.calls)
        compose.onNodeWithTag(PlayerTags.MENU).assertDoesNotExist()
        assertEquals(EngineState.RUNNING, e.lifecycle.state)
    }

    @Test
    fun `a state the engine refuses shows its message and keeps the list open`() {
        val (c, e) = controller()
        c.saveSlot(StateSlot.Quick)
        e.loadStateResult = StateResult.Failed("This state belongs to a different game.")
        compose.setContent { PlayerScreen(c, onClose = {}) }
        compose.runOnIdle { c.openMenu() }
        compose.onNodeWithTag(PlayerTags.MENU_LOAD).performClick()
        compose.onNodeWithTag(PlayerTags.slot("quick")).performClick()
        compose.onNodeWithTag(PlayerTags.SLOT_ERROR).assertIsDisplayed()
        compose.onNodeWithTag(PlayerTags.SLOT_DIALOG).assertIsDisplayed()
    }

    @Test
    fun `deleting a slot empties it`() {
        val (c, _) = controller()
        c.saveSlot(StateSlot.Numbered(1))
        compose.setContent { PlayerScreen(c, onClose = {}) }
        compose.runOnIdle { c.openMenu() }
        compose.onNodeWithTag(PlayerTags.MENU_LOAD).performClick()
        compose.onNodeWithTag(PlayerTags.slotDelete("slot1")).performClick()
        compose.waitForIdle()
        assertEquals(true, c.slots.info(StateSlot.Numbered(1)).isEmpty)
        compose.onNodeWithTag(PlayerTags.slotDelete("slot1")).assertDoesNotExist()
    }
}
