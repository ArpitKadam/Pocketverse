// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.cheats.api

import com.pocketverse.cheats.script.api.ScriptCheatKind
import com.pocketverse.cheats.script.api.ScriptCheatMode
import com.pocketverse.cheats.script.api.ScriptCheatProtocol
import com.pocketverse.cheats.script.api.ScriptCheatStore
import com.pocketverse.cheats.script.api.ScriptEngine
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ScriptCheatsControllerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private var n = 0

    private fun controller(engine: ScriptEngine = ScriptEngine.RGSS): Triple<ScriptCheatsController, ScriptCheatStore, ScriptCheatProtocol> {
        val store = ScriptCheatStore(tmp.newFolder())
        val protocol = ScriptCheatProtocol(tmp.newFolder())
        return Triple(ScriptCheatsController(store, protocol, engine) { "id${n++}" }.also { it.load() }, store, protocol)
    }

    @Test
    fun `an engine offers only its own kinds`() {
        assertEquals(ScriptCheatKind.entries.filter { it.engine == ScriptEngine.RGSS }, controller().first.kinds)
        assertEquals(listOf(ScriptCheatKind.SET, ScriptCheatKind.PYTHON), controller(ScriptEngine.RENPY).first.kinds)
    }

    @Test
    fun `adding a valid cheat saves it, switches it on and publishes it`() {
        val (c, store, protocol) = controller()
        assertNull(c.add("Money", ScriptCheatKind.GOLD, ScriptCheatMode.ONCE, " 500 ", ""))
        assertEquals(1, c.state.value.rows.size)
        assertTrue(store.load().cheats.single().enabled)
        assertEquals("pvcheats\t1\nrevision\t1\ncheat\tid0\tgold\tonce\t500\t\n", protocol.commands.readText())
    }

    @Test
    fun `a bad cheat is refused with a reason and nothing is saved`() {
        val (c, store, protocol) = controller()
        assertNotNull(c.add("x", ScriptCheatKind.SWITCH, ScriptCheatMode.ONCE, "0", "1"))
        assertTrue(c.state.value.rows.isEmpty())
        assertTrue(store.load().cheats.isEmpty())
        assertFalse(protocol.commands.exists())
    }

    @Test
    fun `switching off removes it from the game's list and on puts it back`() {
        val (c, _, protocol) = controller()
        c.add("Sw", ScriptCheatKind.SWITCH, ScriptCheatMode.FREEZE, "3", "1")
        c.setEnabled("id0", false)
        assertEquals("pvcheats\t1\nrevision\t2\n", protocol.commands.readText())
        c.setEnabled("id0", true)
        assertTrue(protocol.commands.readText().contains("cheat\tid0\tswitch\tfreeze\t3\t1"))
        c.setMode("id0", ScriptCheatMode.ONCE)
        assertTrue(protocol.commands.readText().contains("cheat\tid0\tswitch\tonce\t3\t1"))
        c.remove("id0")
        assertTrue(c.state.value.rows.isEmpty())
    }

    @Test
    fun `the game's answer shows only for the current revision`() {
        val (c, _, protocol) = controller()
        c.add("Money", ScriptCheatKind.GOLD, ScriptCheatMode.ONCE, "5", "")
        protocol.status.parentFile.mkdirs()
        protocol.status.writeText("revision\t1\nresult\tid0\tok\t\n")
        c.refresh()
        assertEquals("ok", c.state.value.rows.single().result?.state)
        c.setEnabled("id0", false)
        c.setEnabled("id0", true) // revision 3 now; the status is for revision 1
        assertNull(c.state.value.rows.single().result)
    }

    @Test
    fun `an unreadable list is left alone and changes are refused`() {
        val dir = tmp.newFolder()
        File(dir, ScriptCheatStore.FILE_NAME).writeText("not json")
        val c = ScriptCheatsController(ScriptCheatStore(dir), ScriptCheatProtocol(tmp.newFolder()), ScriptEngine.RGSS)
        c.load()
        assertTrue(c.state.value.notes.single().contains("could not be read"))
        assertNotNull(c.add("x", ScriptCheatKind.HEAL, ScriptCheatMode.ONCE, "", ""))
        assertEquals("not json", File(dir, ScriptCheatStore.FILE_NAME).readText())
    }
}
