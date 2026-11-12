// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.api.api

import java.io.File
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class StateContainerTest {
    @TempDir
    lateinit var tmp: File

    private val header = StateHeader("libretro-mgba", "mgba-662dada", "ab".repeat(32))
    private val payload = ByteArray(1000) { (it * 3).toByte() }

    private fun rejected(bytes: ByteArray, expected: StateHeader = header) =
        (StateContainer.check(bytes, expected) as StateRead.Rejected).message

    @Test
    fun `a state round trips and the payload starts after the header`() {
        val bytes = StateContainer.encode(header, payload)
        val ok = StateContainer.check(bytes, header) as StateRead.Ok
        assertArrayEquals(payload, bytes.copyOfRange(ok.payloadOffset, bytes.size))
    }

    @Test
    fun `a state for another game is refused by name`() {
        val bytes = StateContainer.encode(header, payload)
        assertTrue(rejected(bytes, header.copy(contentSha256 = "cd".repeat(32))).contains("different game"))
    }

    @Test
    fun `a state from another engine or engine build is refused`() {
        val bytes = StateContainer.encode(header, payload)
        assertTrue(rejected(bytes, header.copy(engineId = "libretro-melonds")).contains("different emulator"))
        assertTrue(rejected(bytes, header.copy(engineTag = "mgba-newer")).contains("older emulator"))
    }

    @Test
    fun `anything that is not a state is refused, never a crash`() {
        assertTrue(rejected(ByteArray(0)).contains("not a save state"))
        assertTrue(rejected(byteArrayOf(1, 2, 3, 4, 5, 6)).contains("not a save state"))
        val good = StateContainer.encode(header, payload)
        for (cut in listOf(4, 5, 6, 10, 30, 60)) assertTrue(rejected(good.copyOf(cut)).isNotEmpty(), "cut at $cut")
    }

    @Test
    fun `a newer format version is reported as such`() {
        val bytes = StateContainer.encode(header, payload).also { it[4] = 9 }
        assertTrue(rejected(bytes).contains("newer version"))
    }

    @Test
    fun `write is atomic and leaves no temp file`() {
        val f = File(tmp, "state/slot1.state")
        StateContainer.write(f, header, payload)
        StateContainer.write(f, header, byteArrayOf(7))
        val bytes = f.readBytes()
        val ok = StateContainer.check(bytes, header) as StateRead.Ok
        assertEquals(1, bytes.size - ok.payloadOffset)
        assertFalse(File(f.path + ".tmp").exists())
    }

    @Test
    fun `a header with a bad hash or empty names cannot be built`() {
        assertThrows<IllegalArgumentException> { StateHeader("e", "t", "xyz") }
        assertThrows<IllegalArgumentException> { StateHeader("", "t", "ab".repeat(32)) }
        assertThrows<IllegalArgumentException> { StateHeader("e", "t", "AB".repeat(32)) }
    }
}
