// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.core

import com.pocketverse.cheats.core.api.CheatFileException
import com.pocketverse.cheats.core.api.CheatJson
import com.pocketverse.cheats.core.api.CheatStore
import com.pocketverse.cheats.core.api.LibretroCht
import com.pocketverse.cheats.core.api.PlainTextCheats
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CheatOrigin
import com.pocketverse.core.model.api.CheatOriginKind
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.GameKey
import com.pocketverse.core.model.api.Platform
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class CheatFilesTest {
    private var counter = 0
    private fun id() = "id${counter++}"

    private val sample = listOf(
        CheatEntry("a", "Infinite HP", Platform.GBA, CodeFormat.GBA_PAR_V3_RAW, listOf("0300ABCD 0000FFFF", "0300ABCF 00000001"), true, "notes here",
            CheatOrigin(CheatOriginKind.IMPORTED, "my.cht", "libretro-cht"), "Battle", GameKey("BPRE", "1A2B3C4D")),
        CheatEntry("b", "Walk through walls", Platform.GBA, rawLines = listOf("03001234:FF")),
    )

    @Test
    fun `json round trip keeps every field`() {
        val loaded = CheatJson.decode(CheatJson.encode(sample))
        assertEquals(sample, loaded.cheats)
        assertTrue(loaded.skipped.isEmpty())
    }

    @Test
    fun `newer schema and broken json are refused, a damaged entry is skipped and reported`() {
        assertThrows(CheatFileException::class.java) { CheatJson.decode("""{"schemaVersion": 2, "cheats": []}""") }
        assertThrows(CheatFileException::class.java) { CheatJson.decode("not json") }
        assertThrows(CheatFileException::class.java) { CheatJson.decode("""{"cheats": []}""") }
        val text = """{"schemaVersion":1,"cheats":[{"id":"x","name":"n","platform":"gba","rawLines":["03001234:FF"]},{"id":"y","platform":"nope","rawLines":[]}]}"""
        val r = CheatJson.decode(text)
        assertEquals(listOf("x"), r.cheats.map { it.id })
        assertEquals(1, r.skipped.size)
    }

    @Test
    fun `store saves atomically, loads back, and keeps originals without overwriting`(@TempDir dir: File) {
        val store = CheatStore(File(dir, "cheats"))
        assertTrue(store.load().cheats.isEmpty())
        store.save(sample)
        assertEquals(sample, store.load().cheats)
        assertFalse(File(dir, "cheats/cheats.json.tmp").exists())
        val first = store.keepOriginal("codes.cht", "one".toByteArray())
        val second = store.keepOriginal("../../codes.cht", "two".toByteArray())
        assertEquals("codes.cht", first.name)
        assertEquals("codes-2.cht", second.name)
        assertEquals(File(dir, "cheats/originals"), second.parentFile)
        assertEquals("one", first.readText())
    }

    @Test
    fun `libretro cht import reads desc code and enable, and export reads back the same`() {
        val text = """
            cheats = 3
            cheat0_desc = "Infinite HP"
            cheat0_code = "0300ABCD 0000FFFF+0300ABCF 00000001"
            cheat0_enable = true
            cheat1_desc = "Search only"
            cheat1_code = ""
            cheat1_handler = 1
            cheat2_code = "03001234:FF"
            cheat2_enable = false
        """.trimIndent()
        val r = LibretroCht.import(text, Platform.GBA, "game.cht", ::id)
        assertEquals(listOf("Infinite HP", "Cheat 3"), r.cheats.map { it.name })
        assertEquals(listOf("0300ABCD 0000FFFF", "0300ABCF 00000001"), r.cheats[0].rawLines)
        assertEquals(listOf(true, false), r.cheats.map { it.enabled })
        assertEquals("libretro-cht", r.cheats[0].origin.importer)
        assertEquals(1, r.issues.size)
        val again = LibretroCht.import(LibretroCht.export(r.cheats), Platform.GBA, "game.cht", ::id)
        assertEquals(r.cheats.map { Triple(it.name, it.rawLines, it.enabled) }, again.cheats.map { Triple(it.name, it.rawLines, it.enabled) })
    }

    @Test
    fun `plain text export reads back through import`() {
        val back = PlainTextCheats.import(PlainTextCheats.export(sample), Platform.GBA, "list.txt", ::id)
        assertEquals(sample.map { it.name to it.rawLines }, back.cheats.map { it.name to it.rawLines })
        assertEquals("text", back.cheats[0].origin.importer)
    }
}
