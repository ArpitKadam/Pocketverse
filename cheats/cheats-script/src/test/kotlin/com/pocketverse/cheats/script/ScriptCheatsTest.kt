// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.script

import com.pocketverse.cheats.script.api.ScriptCheat
import com.pocketverse.cheats.script.api.ScriptCheatCheck
import com.pocketverse.cheats.script.api.ScriptCheatFileException
import com.pocketverse.cheats.script.api.ScriptCheatKind
import com.pocketverse.cheats.script.api.ScriptCheatMode
import com.pocketverse.cheats.script.api.ScriptCheatProtocol
import com.pocketverse.cheats.script.api.ScriptCheatStore
import com.pocketverse.cheats.script.api.ScriptEngine
import com.pocketverse.cheats.script.api.ScriptPacks
import java.io.File
import java.nio.file.Files
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ScriptCheatsTest {
    private fun tmp(): File = Files.createTempDirectory("pvcheats").toFile()

    private fun cheat(kind: ScriptCheatKind, a: String = "", b: String = "", mode: ScriptCheatMode = ScriptCheatMode.ONCE, enabled: Boolean = true, id: String = kind.wire) =
        ScriptCheat(id, kind.wire, kind, mode, a, b, enabled)

    @Test
    fun `each kind accepts good arguments and refuses bad ones`() {
        assertNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.SWITCH, "12", "1")))
        assertNotNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.SWITCH, "0", "1")))
        assertNotNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.SWITCH, "3", "2")))
        assertNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.VARIABLE, "5", "-40")))
        assertNotNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.VARIABLE, "5", "1.5")))
        assertNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.GOLD, "9999")))
        assertNotNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.GOLD, "-1")))
        assertNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.ITEM, "1", "99")))
        assertNotNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.ITEM, "1", "0")))
        assertNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.HEAL)))
        assertNotNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.RUBY, " ")))
        assertNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.SET, "player.money", "999")))
        assertNotNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.SET, "1bad", "9")))
        assertNotNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.SET, "a; import os", "9")))
        assertNull(ScriptCheatCheck.problem(cheat(ScriptCheatKind.PYTHON, "gold = 5")))
    }

    @Test
    fun `the store round trips and keeps unknown entries out`() {
        val dir = tmp()
        val store = ScriptCheatStore(dir)
        assertTrue(store.load().cheats.isEmpty())
        val list = listOf(cheat(ScriptCheatKind.GOLD, "500", mode = ScriptCheatMode.FREEZE), cheat(ScriptCheatKind.SET, "gold", "10", enabled = false))
        store.save(list)
        assertEquals(list, store.load().cheats)
        val text = ScriptCheatStore.encode(list).replace("\"gold\"", "\"nonsense\"")
        val loaded = ScriptCheatStore.decode(text)
        assertTrue(loaded.skipped.isNotEmpty())
    }

    @Test
    fun `a file from a newer version is refused`() {
        val e = runCatching { ScriptCheatStore.decode("{\"schemaVersion\": 9, \"cheats\": []}") }.exceptionOrNull()
        assertTrue(e is ScriptCheatFileException)
    }

    @Test
    fun `publish writes only enabled valid cheats of the engine and counts revisions`() {
        val protocol = ScriptCheatProtocol(tmp())
        val cheats = listOf(
            cheat(ScriptCheatKind.GOLD, "100", id = "g"),
            cheat(ScriptCheatKind.GOLD, "0", id = "bad"),
            cheat(ScriptCheatKind.SWITCH, "1", "1", enabled = false, id = "off"),
            cheat(ScriptCheatKind.SET, "x", "1", id = "renpy"),
        )
        assertEquals(1, protocol.publish(cheats, ScriptEngine.RGSS))
        assertEquals(2, protocol.publish(cheats, ScriptEngine.RGSS))
        assertEquals("pvcheats\t1\nrevision\t2\ncheat\tg\tgold\tonce\t100\t\n", protocol.commands.readText())
        protocol.publish(cheats, ScriptEngine.RENPY)
        assertEquals("pvcheats\t1\nrevision\t3\ncheat\trenpy\tset\tonce\tx\t1\n", protocol.commands.readText())
    }

    @Test
    fun `fields with tabs, newlines and percent signs are escaped`() {
        val text = ScriptCheatProtocol.encode(1, listOf(cheat(ScriptCheatKind.RUBY, "a\tb\nc%d", id = "r")))
        assertEquals("pvcheats\t1\nrevision\t1\ncheat\tr\truby\tonce\ta%09b%0Ac%25d\t\n", text)
    }

    @Test
    fun `the game's status is read back`() {
        val status = ScriptCheatProtocol.decodeStatus("revision\t4\nresult\tg\tok\t\nresult\tx\terror\tNoMethodError: nope\n")
        assertEquals(4, status.revision)
        assertEquals(listOf("ok", "error"), status.results.map { it.state })
        assertEquals("NoMethodError: nope", status.results[1].message)
    }

    @Test
    fun `the packs carry the paths and no placeholders`() {
        val protocol = ScriptCheatProtocol(File("/data/games/a b [c1]/engine"))
        val ruby = ScriptPacks.rgss(protocol, 1)
        val rpy = ScriptPacks.renpy(protocol)
        assertTrue(ruby.contains("COMMANDS = '/data/games/a b [c1]/engine/cheats/commands.txt'"))
        assertTrue(ruby.contains("VERSION = 1"))
        assertTrue(ScriptPacks.rgss(protocol, 3).contains("VERSION = 3"))
        assertTrue(rpy.contains("COMMANDS = '/data/games/a b [c1]/engine/cheats/commands.txt'"))
        assertFalse(Regex("@[A-Z]+@").containsMatchIn(ruby))
        assertFalse(Regex("@[A-Z]+@").containsMatchIn(rpy))
    }
}
