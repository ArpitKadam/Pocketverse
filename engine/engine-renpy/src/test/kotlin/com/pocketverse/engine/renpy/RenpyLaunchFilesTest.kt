// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.renpy

import com.pocketverse.cheats.script.api.ScriptCheat
import com.pocketverse.cheats.script.api.ScriptCheatKind
import com.pocketverse.cheats.script.api.ScriptCheatMode
import com.pocketverse.cheats.script.api.ScriptCheatStore
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.renpy.api.RenpyLaunchFiles
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RenpyLaunchFilesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun paths(root: File) = GamePaths(
        game = File(root, "game"), save = File(root, "save"), state = File(root, "state"),
        autostate = File(root, "autostate"), cheats = File(root, "cheats"), engine = File(root, "engine"),
    )

    @Test
    fun publicIsTheGameFolderAndTheGeneratedScriptGoesToTheEngineFolder() {
        val root = tmp.newFolder("g")
        val p = paths(root).also { File(it.game, "game").mkdirs() }
        val launch = RenpyLaunchFiles.prepare(p)

        assertEquals(p.game, launch.public)
        assertEquals(File(p.engine, "renpy/pack"), launch.pack)
        assertTrue(File(launch.pack, "game/${RenpyLaunchFiles.EARLY_SCRIPT}").isFile)
        assertTrue(p.save.isDirectory)
        // Nothing generated inside the game's own folder.
        assertEquals(listOf("game"), p.game.list()!!.toList())
        assertTrue(File(p.game, "game").list().isNullOrEmpty())
    }

    @Test
    fun theCheatPackSitsBesideTheEarlyScriptAndSavedCheatsArePublished() {
        val p = paths(tmp.newFolder("g2"))
        p.cheats.mkdirs()
        ScriptCheatStore(p.cheats).save(listOf(ScriptCheat("c1", "Gold", ScriptCheatKind.SET, ScriptCheatMode.FREEZE, "gold", "999", true)))
        val launch = RenpyLaunchFiles.prepare(p)
        val pack = File(launch.pack, "game/${RenpyLaunchFiles.CHEAT_PACK}").readText()
        assertTrue(pack.contains("init -998 python:"))
        assertEquals("pvcheats\t1\nrevision\t1\ncheat\tc1\tset\tfreeze\tgold\t999\n", File(p.engine, "cheats/commands.txt").readText())
    }

    @Test
    fun earlyScriptSetsTheSaveDirectoryInAnEarlyPythonBlock() {
        val text = RenpyLaunchFiles.earlyScript("/data/My \"Game\"/save")
        assertTrue(text.contains("init -999 python early:"))
        assertTrue(text.contains("    config.savedir = \"/data/My \\\"Game\\\"/save\""))
    }

    @Test
    fun pythonStringEscapesBackslashAndQuote() {
        assertEquals("\"a\\\\b\\\"c\"", RenpyLaunchFiles.pythonString("a\\b\"c"))
    }
}
