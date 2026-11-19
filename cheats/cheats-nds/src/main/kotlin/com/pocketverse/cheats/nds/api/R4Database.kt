// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds.api

import com.pocketverse.cheats.core.api.ImportResult
import com.pocketverse.cheats.core.api.TextIssue
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CheatOrigin
import com.pocketverse.core.model.api.CheatOriginKind
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.GameKey
import com.pocketverse.core.model.api.Platform
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset
import java.util.UUID
import java.util.zip.CRC32

class R4FormatException(message: String) : Exception(message)

/** One game in the database's address book. */
data class R4Entry(val gameCode: String, val checksum: String, val offset: Long)

data class R4Cheat(val name: String, val description: String, val enabled: Boolean, val folder: String?, val words: List<UInt>)

data class R4Game(val name: String, val entry: R4Entry, val cheats: List<R4Cheat>)

/**
 * The R4 / Acekard `usrcheat.dat` cheat database (layout: `docs/research/CHEAT_FORMATS.md` section 3.8). Reads only
 * what is asked for: [open] reads the address book, [load] one game. The file is untrusted, so every offset, length
 * and string is checked against the file size. Encrypted databases (which melonDS does not read either) are refused.
 */
class R4Database private constructor(private val file: File, val name: String, val entries: List<R4Entry>, private val charset: Charset) {

    /** Entries for [key]: same game code and, when the key has one, the same ROM-header checksum. */
    fun find(key: GameKey): List<R4Entry> = entries.filter {
        it.gameCode == key.gameCode && (key.checksum == null || it.checksum.equals(key.checksum, ignoreCase = true))
    }

    fun load(entry: R4Entry): R4Game = RandomAccessFile(file, "r").use { f ->
        val r = Reader(f, f.length(), charset)
        r.seek(entry.offset)
        val gameName = r.string()
        r.align()
        val itemCount = (r.u32() and 0xFFFFFFu).toInt()
        r.skip(8 * 4)
        val cheats = ArrayList<R4Cheat>()
        var folder: String? = null
        var folderLeft = 0
        var i = 0
        while (i < itemCount) {
            val flags = r.u32()
            val length = (flags and 0xFFFFFFu).toInt()
            val itemName = r.string()
            r.string()
            val description = r.lastString
            r.align()
            if (flags and (1u shl 28) != 0u) {
                if (length == 0 || length >= 0x10000) throw R4FormatException("Unreasonable category length $length")
                folder = itemName
                folderLeft = length
            } else {
                val words = (r.u32()).toInt()
                val expected = ((itemName.toByteArray(charset).size + 1 + description.toByteArray(charset).size + 1 + 3) shr 2) + 1 + words
                if (expected != length) throw R4FormatException("Code \"$itemName\" has an inconsistent length")
                if (words < 0 || words >= 0x100000 || words and 1 != 0) throw R4FormatException("Unreasonable code length $words")
                val data = ArrayList<UInt>(words)
                repeat(words) { data += r.u32() }
                cheats += R4Cheat(itemName, description, flags and (1u shl 24) != 0u, if (folderLeft > 0) folder else null, data)
                if (folderLeft > 0) folderLeft--
            }
            i++
        }
        R4Game(gameName, entry, cheats)
    }

    fun toCheats(game: R4Game, fileName: String, newId: () -> String = { UUID.randomUUID().toString() }): ImportResult {
        val cheats = ArrayList<CheatEntry>()
        val issues = ArrayList<TextIssue>()
        val key = GameKey(game.entry.gameCode, game.entry.checksum)
        for (c in game.cheats) {
            if (c.words.isEmpty()) {
                issues += TextIssue(0, "\"${c.name}\" has no code; skipped", false)
                continue
            }
            cheats += CheatEntry(
                newId(), c.name.ifEmpty { "Cheat" }, Platform.NDS, CodeFormat.NDS_ACTION_REPLAY,
                c.words.chunked(2).map { "%08X %08X".format(it[0].toLong(), it[1].toLong()) },
                notes = c.description, origin = CheatOrigin(CheatOriginKind.IMPORTED, fileName, "r4-usrcheat"), folder = c.folder, gameKey = key,
            )
        }
        return ImportResult(cheats, issues)
    }

    private class Reader(private val f: RandomAccessFile, private val length: Long, private val charset: Charset) {
        var lastString = ""

        fun seek(position: Long) {
            if (position < 0 || position > length) throw R4FormatException("Offset $position is outside the file")
            f.seek(position)
        }

        fun skip(n: Int) = seek(f.filePointer + n)

        fun u32(): UInt {
            if (f.filePointer + 4 > length) throw R4FormatException("The file ends early")
            val b = ByteArray(4)
            f.readFully(b)
            return (b[0].toUInt() and 0xFFu) or ((b[1].toUInt() and 0xFFu) shl 8) or ((b[2].toUInt() and 0xFFu) shl 16) or ((b[3].toUInt() and 0xFFu) shl 24)
        }

        /** A NUL-terminated string of at most 4096 bytes. */
        fun string(): String {
            val bytes = java.io.ByteArrayOutputStream()
            while (true) {
                if (f.filePointer >= length || bytes.size() > 4096) throw R4FormatException("Unterminated or oversized string")
                val b = f.read()
                if (b <= 0) break
                bytes.write(b)
            }
            lastString = String(bytes.toByteArray(), charset)
            return lastString
        }

        fun align() {
            val pad = ((4 - (f.filePointer and 3)) and 3).toInt()
            if (pad > 0) skip(pad)
        }
    }

    companion object {
        private val magic = "R4 CheatCode".toByteArray(Charsets.US_ASCII) + byteArrayOf(0, 1, 0, 0)

        /** The checksum R4 databases key on: the logical NOT of the CRC-32 of the first 512 bytes of the ROM, 8 hex digits. */
        fun romChecksum(first512: ByteArray): String {
            require(first512.size >= 512) { "Need the first 512 bytes of the ROM" }
            val crc = CRC32().apply { update(first512, 0, 512) }
            return "%08X".format(crc.value.inv() and 0xFFFFFFFFL)
        }

        fun open(file: File): R4Database = RandomAccessFile(file, "r").use { f ->
            val length = f.length()
            if (length < 0x110 || length > 0xFFFFFFFFL) throw R4FormatException("Not a usrcheat.dat file")
            val header = ByteArray(0x100)
            f.readFully(header)
            if (!header.copyOf(16).contentEquals(magic)) {
                throw R4FormatException("Not a plain usrcheat.dat (encrypted databases are not supported)")
            }
            val charset = when (((header[0x4D].toInt() and 0xFF) shl 8) or (header[0x4C].toInt() and 0xFF)) {
                0x53D5 -> Charset.forName("GBK")
                0x53F5 -> Charset.forName("Big5")
                0x5375 -> Charset.forName("Shift_JIS")
                else -> Charsets.UTF_8
            }
            val name = String(header, 0x10, 0x3C, charset).substringBefore('\u0000')
            val entries = ArrayList<R4Entry>()
            val buf = ByteArray(16)
            f.seek(0x100)
            while (f.filePointer + 16 <= length) {
                f.readFully(buf)
                if (buf.copyOf(4).all { it == 0.toByte() }) break // a zero game code ends the address book
                val offset = (buf[8].toLong() and 0xFF) or ((buf[9].toLong() and 0xFF) shl 8) or ((buf[10].toLong() and 0xFF) shl 16) or ((buf[11].toLong() and 0xFF) shl 24)
                if (offset < 0x100 || offset >= length) throw R4FormatException("Invalid offset in the address book")
                val checksum = (buf[7].toLong() and 0xFF shl 24) or (buf[6].toLong() and 0xFF shl 16) or (buf[5].toLong() and 0xFF shl 8) or (buf[4].toLong() and 0xFF)
                entries += R4Entry(String(buf, 0, 4, Charsets.US_ASCII), "%08X".format(checksum), offset)
            }
            R4Database(file, name, entries, charset)
        }
    }
}
