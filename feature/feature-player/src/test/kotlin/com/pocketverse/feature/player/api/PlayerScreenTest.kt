// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.LoadResult
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun controller(): Pair<PlayerController, FakeEngine> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val e = FakeEngine(fakeView(context))
        return PlayerController(FakeProvider(e), testRequest()).also { it.start() } to e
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
        compose.waitForIdle()
        assertEquals(1, closed)
        assertEquals(true, "stop" in e.calls)
    }

    @Test
    fun `a failed start shows the message and ok leaves`() {
        val e = FakeEngine(Any(), LoadResult.Failed("The game file is missing."))
        val c = PlayerController(FakeProvider(e), testRequest()).also { it.start() }
        var closed = 0
        compose.setContent { PlayerScreen(c, onClose = { closed++ }) }
        compose.onNodeWithTag(PlayerTags.FAILED).assertIsDisplayed()
        compose.onNodeWithTag(PlayerTags.FAILED_OK).performClick()
        compose.waitForIdle()
        assertEquals(1, closed)
    }
}
