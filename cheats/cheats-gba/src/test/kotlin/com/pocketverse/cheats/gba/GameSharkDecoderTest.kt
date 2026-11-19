// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba

import com.pocketverse.cheats.gba.api.Block
import com.pocketverse.cheats.gba.api.CipherFamily
import com.pocketverse.cheats.gba.api.Compare
import com.pocketverse.cheats.gba.api.GameSharkCipher
import com.pocketverse.cheats.gba.api.GameSharkDecoder
import com.pocketverse.cheats.gba.api.GbaOp
import com.pocketverse.cheats.gba.api.RawDecoder
import com.pocketverse.cheats.gba.api.RomPatch
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GameSharkDecoderTest {
    private fun plain(vararg lines: String) = GameSharkDecoder.decode(lines.toList(), encrypted = false)
    private fun line(a: UInt, b: UInt) = "%08X %08X".format(a.toLong(), b.toLong())

    @Test
    fun `write codes 0 1 and 2 give 8 16 and 32 bit writes with masked values`() {
        val r = plain("03001234 000000FF", "13001236 0000ABCD", "23001238 DEADBEEF", "03001234 12345678")
        assertEquals(
            listOf(
                GbaOp.Write(1, 0x03001234u, 0xFFu),
                GbaOp.Write(2, 0x03001236u, 0xABCDu),
                GbaOp.Write(4, 0x03001238u, 0xDEADBEEFu),
                GbaOp.Write(1, 0x03001234u, 0x78u),
            ),
            r.ops,
        )
        assertTrue(r.ok)
    }

    @Test
    fun `group write expands to one write per address, two addresses per continuation line`() {
        val r = plain("30000004 000000AA", "02000010 02000014", "02000018 0200001C")
        assertEquals(
            listOf(
                GbaOp.Write(4, 0xAAu, 0xAAu),
                GbaOp.Write(4, 0x02000010u, 0xAAu),
                GbaOp.Write(4, 0x02000014u, 0xAAu),
                GbaOp.Write(4, 0x02000018u, 0xAAu),
            ),
            r.ops,
        )
    }

    @Test
    fun `group write with an odd count ignores the unused second address`() {
        val r = plain("30000002 000000AA", "02000010 02000014")
        assertEquals(listOf(GbaOp.Write(4, 0xAAu, 0xAAu), GbaOp.Write(4, 0x02000010u, 0xAAu)), r.ops)
    }

    @Test
    fun `group write needs its continuation lines and rejects a zero count`() {
        assertTrue(plain("30000003 000000AA", "02000010 02000014").ok)
        assertFalse(plain("30000004 000000AA", "02000010 02000014").ok)
        assertFalse(plain("30000000 000000AA").ok)
    }

    @Test
    fun `rom patch address is doubled into the ROM region`() {
        assertEquals(listOf(RomPatch(2, 0x08000200u, 0x1234u)), plain("60000100 00001234").romPatches)
    }

    @Test
    fun `button codes are a button gate plus a write`() {
        assertEquals(listOf(GbaOp.IfButton, GbaOp.Write(1, 0x00001234u, 0x05u)), plain("80101234 00000005").ops)
        val r = plain("80201234 0000BEEF")
        assertEquals(listOf(GbaOp.IfButton, GbaOp.Write(2, 0x00001234u, 0xBEEFu)), r.ops)
        assertFalse(plain("80401234 00000000").ok)
        assertFalse(plain("80F00000 00000010").ok)
    }

    @Test
    fun `conditionals map the selector to a comparison and skip one op`() {
        val r = plain("D3001234 00000005", "D3001234 00100005", "D3001234 00200005", "D3001234 00300005")
        assertEquals(listOf(Compare.EQ, Compare.NE, Compare.LE, Compare.GE), r.ops.map { (it as GbaOp.If).compare })
        assertEquals(GbaOp.If(Compare.EQ, 2, 0x03001234u, 5u, 1), r.ops[0])
        assertFalse(plain("D3001234 00400005").ok)
    }

    @Test
    fun `range conditional skips the stated number of ops and tests equality at the second word address`() {
        assertEquals(listOf(GbaOp.If(Compare.EQ, 2, 0x03001234u, 0x0007u, 3)), plain("E0030007 03001234").ops)
    }

    @Test
    fun `master code becomes a hook and a second one is rejected`() {
        assertEquals(0x08123456u, plain("F0123456 00000000").hook)
        assertFalse(plain("F0123456 00000000", "F0123458 00000000").ok)
    }

    @Test
    fun `id line is recorded and does nothing`() {
        val r = plain("42503245 001DC0DE")
        assertEquals("BP2E", r.gameCode)
        assertTrue(r.ops.isEmpty())
    }

    @Test
    fun `unknown code types and malformed lines are reported with their line index`() {
        val r = plain("03001234 000000FF", "43001234 00000000", "xyz")
        assertEquals(listOf(1, 2), r.issues.map { it.line })
        assertTrue(r.ops.isEmpty())
    }

    @Test
    fun `encrypted lines decode to the same ops as the plain lines`() {
        val plainLines = listOf("03001234 000000FF", "13001236 0000ABCD", "D3001234 00000005")
        val cipher = GameSharkCipher(CipherFamily.GAMESHARK_V1)
        val coded = plainLines.map { text ->
            val e = cipher.encrypt(Block(text.substring(0, 8).toUInt(16), text.substring(9).toUInt(16)))
            line(e.op1, e.op2)
        }
        assertEquals(plain(*plainLines.toTypedArray()).ops, GameSharkDecoder.decode(coded, encrypted = true).ops)
    }

    @Test
    fun `deadface line reseeds the cipher for the lines after it`() {
        val sender = GameSharkCipher(CipherFamily.GAMESHARK_V1)
        val first = sender.encrypt(Block(0xDEADFACEu, 0x00001234u))
        sender.reseed(0x1234)
        val second = sender.encrypt(Block(0x03001234u, 0x000000FFu))
        val r = GameSharkDecoder.decode(listOf(line(first.op1, first.op2), line(second.op1, second.op2)), encrypted = true)
        assertTrue(r.ok)
        assertEquals(listOf(GbaOp.Write(1, 0x03001234u, 0xFFu)), r.ops)
    }

    @Test
    fun `wrong cipher choice yields noise or errors instead of the intended ops`() {
        val ciphered = GameSharkCipher(CipherFamily.PAR_V3).encrypt(Block(0x03001234u, 0x000000FFu))
        val r = GameSharkDecoder.decode(listOf(line(ciphered.op1, ciphered.op2)), encrypted = true)
        assertTrue(r.ops != listOf<GbaOp>(GbaOp.Write(1, 0x03001234u, 0xFFu)))
    }

    @Test
    fun `raw lines give writes in RAM and rom patches in the ROM range`() {
        val r = RawDecoder.decode(listOf("03001234:FF", "03001236:ABCD", "03001238:DEADBEEF", "08000200:1234", "0E000000:01"))
        assertEquals(
            listOf(
                GbaOp.Write(1, 0x03001234u, 0xFFu),
                GbaOp.Write(2, 0x03001236u, 0xABCDu),
                GbaOp.Write(4, 0x03001238u, 0xDEADBEEFu),
                GbaOp.Write(1, 0x0E000000u, 0x01u),
            ),
            r.ops,
        )
        assertEquals(listOf(RomPatch(2, 0x08000200u, 0x1234u)), r.romPatches)
        assertFalse(RawDecoder.decode(listOf("03001234:FFF")).ok)
    }
}
