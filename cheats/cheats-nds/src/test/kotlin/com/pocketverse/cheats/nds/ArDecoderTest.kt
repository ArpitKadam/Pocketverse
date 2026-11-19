// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds

import com.pocketverse.cheats.nds.api.ArCompare
import com.pocketverse.cheats.nds.api.ArDecoder
import com.pocketverse.cheats.nds.api.ArOp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Shape checks; behaviour is compared with the melonDS core in MelonDsConformanceTest. */
class ArDecoderTest {
    private fun ar(vararg lines: String) = ArDecoder.decode(lines.toList())

    @Test
    fun `the low nibble of the opcode byte belongs to the address`() {
        assertEquals(listOf(ArOp.Write(4, 0x02001234u, 0xDEADBEEFu)), ar("02001234 DEADBEEF").ops)
        assertEquals(listOf(ArOp.Write(2, 0x02001234u, 0xBEEFu)), ar("12001234 DEADBEEF").ops)
        assertEquals(listOf(ArOp.Write(1, 0x02001234u, 0xEFu)), ar("22001234 DEADBEEF").ops)
    }

    @Test
    fun `conditions, masked conditions and register codes`() {
        val r = ar("32001234 00000005", "92001234 00FF0007", "B2001234 00000000", "C0000000 00000003", "D1000000 00000000", "D5000000 00001234")
        assertEquals(
            listOf(
                ArOp.If(ArCompare.GT, 0x02001234u, 5u),
                ArOp.IfMasked(ArCompare.EQ, 0x02001234u, 7u, 0xFFu),
                ArOp.LoadOffset(0x02001234u),
                ArOp.For(3u),
                ArOp.Next,
                ArOp.SetData(0x1234u),
            ),
            r.ops,
        )
    }

    @Test
    fun `inline data follows the copy code, one pair per started 8 bytes`() {
        val r = ar("E2001234 0000000A", "04030201 08070605", "00000A09 00000000", "02001000 00000001")
        assertEquals(ArOp.CopyIn(0x02001234u, 10u, listOf(0x04030201u, 0x08070605u, 0x0A09u, 0u)), r.ops[0])
        assertEquals(2, r.ops.size)
        assertTrue(ar("E2001234 00000010", "00000000 00000000").issues.single().strict)
    }

    @Test
    fun `opcodes the core stops at decode with a warning, not an error`() {
        val r = ar("02001234 00000001", "C4000000 00000000")
        assertTrue(r.ok)
        assertEquals(ArOp.Unsupported(0xC4000000u, 0u), r.ops.last())
        assertEquals(listOf(1), r.warnings.map { it.line })
    }

    @Test
    fun `lines must be 16 digits and a code may not pass 64 lines`() {
        assertFalse(ar("02001234 0000000").ok)
        assertFalse(ar("02001234 00000001 00000000").ok)
        assertTrue(ArDecoder.decode(List(64) { "02001234 00000001" }).ok)
        assertFalse(ArDecoder.decode(List(65) { "02001234 00000001" }).ok)
    }
}
