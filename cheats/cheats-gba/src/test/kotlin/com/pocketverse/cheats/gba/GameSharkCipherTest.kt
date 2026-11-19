// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba

import com.pocketverse.cheats.gba.api.Block
import com.pocketverse.cheats.gba.api.CipherFamily
import com.pocketverse.cheats.gba.api.GameSharkCipher
import java.security.MessageDigest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GameSharkCipherTest {
    private val vectors: List<List<String>> =
        GameSharkCipherTest::class.java.getResourceAsStream("/com/pocketverse/cheats/gba/gameshark-vectors.txt")!!
            .bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split(' ') }

    private fun family(id: String) = if (id == "v1") CipherFamily.GAMESHARK_V1 else CipherFamily.PAR_V3
    private fun u(s: String) = s.toUInt(16)

    @Test
    fun `table bytes match the pinned hash of the mGBA tables`() {
        val digest = MessageDigest.getInstance("SHA-256")
        for (f in CipherFamily.entries) for (t in 1..2) {
            val table = com.pocketverse.cheats.gba.api.GameSharkTables.table(f, t)
            digest.update(ByteArray(256) { table[it].toByte() })
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        assertEquals("75a49f9054df9443b31dd1ff945abda7cfc80a130f0e867b8f1986b4bce0ed5e", hex)
        assertEquals(hex, vectors.single { it[0] == "tables-sha256" }[1])
    }

    @Test
    fun `reseeding with zero rebuilds the initial seeds, which checks all four seeds of both families`() {
        for (family in CipherFamily.entries) {
            val cipher = GameSharkCipher(family)
            cipher.reseed(0)
            assertEquals(family.initialSeeds.toList(), cipher.currentSeeds)
        }
    }

    @Test
    fun `encrypt and decrypt match the reference vectors`() {
        val rows = vectors.filter { it[0] == "cipher" }
        assertEquals(16, rows.size)
        for (row in rows) {
            val cipher = GameSharkCipher(family(row[1]))
            val plain = Block(u(row[2]), u(row[3]))
            val coded = Block(u(row[4]), u(row[5]))
            assertEquals(coded, cipher.encrypt(plain), row.joinToString(" "))
            assertEquals(plain, cipher.decrypt(coded), row.joinToString(" "))
        }
    }

    @Test
    fun `reseed produces the reference seeds and ciphertext`() {
        val seedRows = vectors.filter { it[0] == "reseed" }
        val cipherRows = vectors.filter { it[0] == "cipher-reseeded" }
        assertTrue(seedRows.size == 12 && cipherRows.size == 12)
        for (row in seedRows) {
            val cipher = GameSharkCipher(family(row[1]))
            cipher.reseed(row[2].toInt(16))
            assertEquals(row.drop(3).map(::u), cipher.currentSeeds, row.joinToString(" "))
        }
        for (row in cipherRows) {
            val cipher = GameSharkCipher(family(row[1]))
            cipher.reseed(row[2].toInt(16))
            assertEquals(Block(u(row[5]), u(row[6])), cipher.encrypt(Block(u(row[3]), u(row[4]))), row.joinToString(" "))
        }
    }

    @Test
    fun `reseeding depends only on the parameter, not on earlier seeds`() {
        val a = GameSharkCipher(CipherFamily.GAMESHARK_V1)
        val b = GameSharkCipher(CipherFamily.GAMESHARK_V1)
        a.reseed(0x1234)
        b.reseed(0xFFFF)
        b.reseed(0x1234)
        assertEquals(a.currentSeeds, b.currentSeeds)
    }
}
