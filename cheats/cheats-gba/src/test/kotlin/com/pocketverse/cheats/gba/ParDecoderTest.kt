// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba

import com.pocketverse.cheats.gba.api.Compare
import com.pocketverse.cheats.gba.api.GbaOp
import com.pocketverse.cheats.gba.api.ParDecoder
import com.pocketverse.cheats.gba.api.RomPatch
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Shape checks; behaviour against mGBA is in MgbaConformanceTest. */
class ParDecoderTest {
    private fun par(vararg lines: String) = ParDecoder.decode(lines.toList(), encrypted = false)

    @Test
    fun `base assign repeats for narrow widths and moves bits 23 to 20 into the address`() {
        // mGBA test doPARv3Assign: 00300000 00000078 writes byte 0x78 at 0x03000000.
        assertEquals(listOf(GbaOp.Write(1, 0x03000000u, 0x78u)), par("00300000 00000078").ops)
        assertEquals(listOf(GbaOp.Write(2, 0x03000002u, 0x5678u)), par("02300002 00005678").ops)
        assertEquals(listOf(GbaOp.Write(4, 0x03000004u, 0x12345678u)), par("04300004 12345678").ops)
        assertEquals(listOf(GbaOp.Fill(1, 0x03000000u, 0x78u, 3, 1u, 0u)), par("00300000 00000278").ops)
    }

    @Test
    fun `slide line pair becomes a fill`() {
        // mGBA test doPARv3Slide1.
        assertEquals(listOf(GbaOp.Fill(1, 0x03000000u, 1u, 2, 2u, 1u)), par("00000000 80300000", "00000001 01020002").ops)
    }

    @Test
    fun `io writes use the two C6 and C7 widths of mGBA`() {
        assertEquals(listOf(GbaOp.Write(1, 0x04000208u, 0x01u)), par("C6000208 00000001").ops)
        assertEquals(listOf(GbaOp.Write(2, 0x04000208u, 0x0001u)), par("C7000208 00000001").ops)
        assertFalse(par("C5000208 00000001").ok)
    }

    @Test
    fun `block with else has both branch lengths`() {
        val r = par("88300040 00000005", "00300050 00000011", "00000000 60000000", "00300051 00000022", "00300052 00000033", "00000000 40000000")
        assertEquals(GbaOp.If(Compare.EQ, 1, 0x03000040u, 5u, 1, 2), r.ops[0])
    }

    @Test
    fun `master code rom patch and id line are kept beside the operations`() {
        val r = par("C4123456 00000000", "00000000 18000100", "00001234 00000000", "42503245 001DC0DE")
        assertEquals(0x08123456u, r.hook)
        assertEquals(listOf(RomPatch(2, 0x08000200u, 0x1234u)), r.romPatches)
        assertEquals("BP2E", r.gameCode)
        assertTrue(r.ops.isEmpty())
    }

    @Test
    fun `codes mGBA cannot run are refused with a plain reason`() {
        assertFalse(par("C8300040 00000000").ok)
        assertFalse(par("00000000 08000000").ok)
        assertFalse(par("00000000 40000000").ok)
        assertFalse(par("C4123456 00000000", "C4123458 00000000").ok)
        val unclosed = par("88300040 00000005", "00300050 00000011")
        assertTrue(unclosed.issues.single().strict)
    }
}
