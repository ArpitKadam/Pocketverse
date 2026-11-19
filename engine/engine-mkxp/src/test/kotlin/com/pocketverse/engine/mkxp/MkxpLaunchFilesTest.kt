// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.mkxp

import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.compat.api.Patch
import com.pocketverse.engine.compat.api.PatchEngine
import com.pocketverse.engine.compat.api.PatchList
import com.pocketverse.engine.mkxp.api.MkxpLaunchFiles
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MkxpLaunchFilesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun paths(root: File) = GamePaths(
        game = File(root, "game"), save = File(root, "save"), state = File(root, "state"),
        autostate = File(root, "autostate"), cheats = File(root, "cheats"), engine = File(root, "engine"),
    )

    @Test
    fun writesEverythingIntoTheEngineFolderAndNothingIntoTheGame() {
        val root = tmp.newFolder("g")
        val p = paths(root).also { it.game.mkdirs() }
        val patches = PatchList(listOf(Patch("a", PatchEngine.RGSS, "x", "y", games = setOf("gid")), Patch("b", PatchEngine.RGSS, "p", "q", games = setOf("other"))))
        val launch = MkxpLaunchFiles.prepare("gid", "rgss1", p, patches, File("/scripts"))

        assertEquals(File(p.engine, "mkxp"), launch.workDir)
        assertEquals(File(launch.workDir, "mkxp.json"), launch.configFile)
        assertTrue(File(launch.workDir, "UserData/AppData").isDirectory)
        assertTrue(File(launch.workDir, "UserData/Temp").isDirectory)
        assertEquals("""[{"id":"a","find":"x","replace":"y"}]""", File(launch.workDir, "patches.json").readText())
        assertTrue(File(launch.workDir, "prelude.rb").readText().contains("ENV['USERNAME']"))
        assertTrue(p.game.list().isNullOrEmpty())
    }

    @Test
    fun configNamesTheGameFolderTheVersionAndThePreloadScriptsInOrder() {
        val root = tmp.newFolder("g2")
        val p = paths(root)
        val launch = MkxpLaunchFiles.prepare("gid", "rgss3", p, PatchList(emptyList()), File("/scripts"))
        val cfg = Json.parseToJsonElement(launch.configFile.readText()) as JsonObject

        assertEquals(p.game.path, cfg["gameFolder"]!!.jsonPrimitive.content)
        assertEquals(3, cfg["rgssVersion"]!!.jsonPrimitive.int)
        assertTrue(cfg["pathCache"]!!.jsonPrimitive.boolean)
        assertFalse(cfg["enableReset"]!!.jsonPrimitive.boolean)
        val scripts = (cfg["preloadScript"] as JsonArray).map { (it as JsonPrimitive).content }
        assertEquals(
            listOf("ruby_classic_wrap.rb", "mkxp_wrap.rb", "win32_wrap.rb", "prelude.rb"),
            scripts.map { it.substringAfterLast('/').substringAfterLast('\\') },
        )
        assertTrue(scripts.take(3).all { it.replace('\\', '/').startsWith("/scripts/") })
    }

    @Test
    fun unknownVariantLetsMkxpZDecide() {
        assertEquals(0, MkxpLaunchFiles.rgssVersion(null))
        assertEquals(0, MkxpLaunchFiles.rgssVersion("rgss9"))
        assertEquals(2, MkxpLaunchFiles.rgssVersion("rgss2"))
    }
}
