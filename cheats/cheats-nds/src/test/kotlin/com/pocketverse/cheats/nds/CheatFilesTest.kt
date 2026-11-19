// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds

import com.pocketverse.cheats.nds.api.CodeListException
import com.pocketverse.cheats.nds.api.CodeListXml
import com.pocketverse.cheats.nds.api.MchFile
import com.pocketverse.cheats.nds.api.R4Database
import com.pocketverse.cheats.nds.api.R4FormatException
import com.pocketverse.core.model.api.GameKey
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class CheatFilesTest {
    private var counter = 0
    private fun id() = "id${counter++}"

    // ---- melonDS .mch --------------------------------------------------------------------------------------------

    private val mch = """
        # my codes
        ROOT
        CODE 1 Infinite HP
        DESC keeps HP at max
        02001234 000003E7
        12001236 0000FFFF

        CAT 1 Items
        CODE 0 Max items
        0A001234 00000063
        CODE 0 Empty
    """.trimIndent()

    @Test
    fun `mch import reads root codes, categories, flags and descriptions`() {
        val r = MchFile.import(mch, "game.mch", ::id)
        assertEquals(listOf("Infinite HP", "Max items"), r.cheats.map { it.name })
        assertEquals(listOf(null, "Items"), r.cheats.map { it.folder })
        assertEquals(listOf(true, false), r.cheats.map { it.enabled })
        assertEquals("keeps HP at max", r.cheats[0].notes)
        assertEquals(listOf("02001234 000003E7", "12001236 0000FFFF"), r.cheats[0].rawLines)
        assertEquals(1, r.issues.size) // "Empty" has no code lines
    }

    @Test
    fun `mch export reads back to the same cheats`() {
        val first = MchFile.import(mch, "game.mch", ::id)
        val again = MchFile.import(MchFile.export(first.cheats), "game.mch", ::id)
        fun shape(r: com.pocketverse.cheats.core.api.ImportResult) = r.cheats.map { listOf(it.name, it.folder, it.enabled, it.notes, it.rawLines) }
        assertEquals(shape(first), shape(again))
        assertTrue(again.issues.isEmpty())
    }

    @Test
    fun `mch bad lines are skipped and reported with their line number`() {
        val r = MchFile.import("CODE 1 A\n02001234 00000001\nnonsense\nZZZZZZZZ 00000000\n", "x.mch", ::id)
        assertEquals(1, r.cheats.size)
        assertEquals(listOf(3, 4), r.issues.map { it.line })
        assertTrue(MchFile.import("02001234 00000001", "x.mch", ::id).cheats.isEmpty())
    }

    // ---- XML codelist --------------------------------------------------------------------------------------------

    private val xml = """
        <codelist>
          <name>Test DB (1.0)</name>
          <game>
            <name>Some Game</name>
            <gameid>ABCD 1A2B3C4D</gameid>
            <folder>
              <name>Battle</name>
              <cheat>
                <name>Infinite HP</name>
                <note>keeps HP</note>
                <codes>02001234 000003E7
                12001236 0000FFFF</codes>
              </cheat>
              <cheat><name>Broken</name><codes>1234</codes></cheat>
            </folder>
          </game>
          <game>
            <name>Other</name>
            <gameid>WXYZ 00000000</gameid>
            <folder><name>F</name><cheat><name>X</name><codes>02001234 00000001</codes></cheat></folder>
          </game>
        </codelist>
    """.trimIndent()

    @Test
    fun `xml lists games, selects by game key and converts cheats`() {
        val games = CodeListXml.parse(xml)
        assertEquals(listOf("Some Game", "Other"), games.map { it.name })
        val mine = CodeListXml.select(games, GameKey("ABCD", "1a2b3c4d"))
        assertEquals(1, mine.size)
        assertTrue(CodeListXml.select(games, GameKey("ABCD", "FFFFFFFF")).isEmpty())
        val r = CodeListXml.toCheats(mine.single(), "db.xml", ::id)
        assertEquals(listOf("Infinite HP"), r.cheats.map { it.name })
        assertEquals(listOf("02001234 000003E7", "12001236 0000FFFF"), r.cheats[0].rawLines)
        assertEquals("Battle", r.cheats[0].folder)
        assertEquals(GameKey("ABCD", "1A2B3C4D"), r.cheats[0].gameKey)
        assertEquals(1, r.issues.size) // "Broken"
    }

    @Test
    fun `xml refuses doctype and entities and wrong roots`() {
        assertThrows(CodeListException::class.java) { CodeListXml.parse("<!DOCTYPE x [<!ENTITY a SYSTEM \"file:///etc/passwd\">]><codelist/>") }
        assertThrows(CodeListException::class.java) { CodeListXml.parse("<other/>") }
        assertThrows(CodeListException::class.java) { CodeListXml.parse("<codelist><game></codelist>") }
    }

    // ---- R4 usrcheat.dat -----------------------------------------------------------------------------------------

    private class Dat {
        val out = ByteArrayOutputStream()
        fun u32(v: Long) { for (k in 0 until 4) out.write(((v shr (8 * k)) and 0xFF).toInt()) }
        fun str(s: String) { out.write(s.toByteArray()); out.write(0) }
        fun align() { while (out.size() % 4 != 0) out.write(0) }
        fun bytes() = out.toByteArray()
    }

    /** Builds a database with one game: a root cheat and a category with two cheats. Offsets are patched in. */
    private fun database(gameCode: String = "ABCD", checksum: Long = 0x1A2B3C4DL): ByteArray {
        val game = Dat()
        game.str("Some Game"); game.align()
        game.u32(5L or 0xF0000000L)
        repeat(8) { game.u32(0) }
        fun cheat(name: String, desc: String, enabled: Boolean, words: List<Number>) {
            val body = ((name.length + 1 + desc.length + 1 + 3) shr 2) + 1 + words.size
            game.u32(body.toLong() or if (enabled) 1L shl 24 else 0L)
            game.str(name); game.str(desc); game.align()
            game.u32(words.size.toLong())
            words.forEach { game.u32(it.toLong()) }
        }
        cheat("Infinite HP", "keeps HP", true, listOf(0x02001234, 0x000003E7))
        game.u32(2L or (1L shl 28)); game.str("Items"); game.str(""); game.align()
        cheat("Max items", "", false, listOf(0x0A001234, 0x63, 0x12001236, 0xFFFF))
        cheat("One more", "x", false, listOf(0x22001234, 0x01))
        cheat("After the category", "", false, listOf(0x02001240, 0x05))
        val header = Dat()
        header.out.write("R4 CheatCode".toByteArray()); header.out.write(byteArrayOf(0, 1, 0, 0))
        header.out.write("Test database".toByteArray())
        while (header.out.size() < 0x100) header.out.write(0)
        val offset = 0x100 + 32L
        header.out.write(gameCode.toByteArray()); header.u32(checksum); header.u32(offset); header.u32(0)
        header.out.write(ByteArray(16))
        return header.bytes() + game.bytes()
    }

    @Test
    fun `usrcheat database lists games and loads cheats with categories`(@TempDir dir: File) {
        val file = File(dir, "usrcheat.dat").apply { writeBytes(database()) }
        val db = R4Database.open(file)
        assertEquals("Test database", db.name)
        assertEquals(1, db.entries.size)
        val entry = db.find(GameKey("ABCD", "1a2b3c4d")).single()
        assertTrue(db.find(GameKey("ABCD", "00000000")).isEmpty())
        val game = db.load(entry)
        assertEquals("Some Game", game.name)
        assertEquals(listOf("Infinite HP", "Max items", "One more", "After the category"), game.cheats.map { it.name })
        assertEquals(listOf(null, "Items", "Items", null), game.cheats.map { it.folder })
        assertEquals(listOf(true, false, false, false), game.cheats.map { it.enabled })
        val r = db.toCheats(game, "usrcheat.dat", ::id)
        assertEquals(listOf("0A001234 00000063", "12001236 0000FFFF"), r.cheats[1].rawLines)
        assertEquals("keeps HP", r.cheats[0].notes)
    }

    @Test
    fun `usrcheat database refuses damaged and encrypted files`(@TempDir dir: File) {
        val good = database()
        fun open(bytes: ByteArray) = R4Database.open(File(dir, "x.dat").apply { writeBytes(bytes) })
        assertThrows(R4FormatException::class.java) { open(good.copyOf(0x80)) }
        assertThrows(R4FormatException::class.java) { open(ByteArray(0x200) { 7 }) }
        // address book offset past the end of the file
        val badOffset = good.copyOf().also { it[0x108] = 0xFF.toByte(); it[0x109] = 0xFF.toByte(); it[0x10A] = 0xFF.toByte() }
        assertThrows(R4FormatException::class.java) { open(badOffset) }
        // game data cut off in the middle of the code words
        val db = open(good.copyOf(good.size - 6))
        assertThrows(R4FormatException::class.java) { db.load(db.entries.single()) }
        // the last cheat says it has 4 code words, but its item length says 2
        val liar = good.copyOf().also { it[it.size - 12] = 4 }
        val liarDb = open(liar)
        assertThrows(R4FormatException::class.java) { liarDb.load(liarDb.entries.single()) }
    }

    @Test
    fun `checksum is the not of the crc32 of the first 512 bytes`() {
        // NOT of the CRC-32 of 512 zero bytes, taken from zlib.
        assertEquals("4D558A87", R4Database.romChecksum(ByteArray(512)))
    }
}
