// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba

import com.pocketverse.cheats.gba.api.CodeBreakerDecoder
import com.pocketverse.cheats.gba.api.Compare
import com.pocketverse.cheats.gba.api.GbaFormatDetector
import com.pocketverse.cheats.gba.api.GbaOp
import com.pocketverse.core.model.api.CodeFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Shape checks; behaviour and the cipher are compared with mGBA in MgbaConformanceTest. */
class CodeBreakerDecoderTest {
    private fun cb(vararg lines: String) = CodeBreakerDecoder.decode(lines.toList())

    @Test
    fun `plain write, or, and, add and condition codes`() {
        val r = cb("83000050 1234", "33000053 00AB", "23000050 000F", "63000050 00F0", "E3000050 0001", "73000050 0005")
        assertEquals(
            listOf(
                GbaOp.Write(2, 0x03000050u, 0x1234u),
                GbaOp.Write(1, 0x03000053u, 0xABu),
                GbaOp.Or(2, 0x03000050u, 0x0Fu),
                GbaOp.And(2, 0x03000050u, 0xF0u),
                GbaOp.Add(2, 0x03000050u, 1u),
                GbaOp.If(Compare.EQ, 2, 0x03000050u, 5u, 1),
            ),
            r.ops,
        )
    }

    @Test
    fun `slide takes its count and steps from the second line`() {
        val r = cb("43000050 0007", "00020003 0002")
        assertEquals(listOf(GbaOp.Fill(2, 0x03000050u, 7u, 3, 2u, 2u)), r.ops)
    }

    @Test
    fun `super code writes its half words byte swapped, three per line`() {
        val r = cb("53000050 0004", "11223344 5566", "77880000 0000")
        assertEquals(
            listOf(
                GbaOp.Write(2, 0x03000050u, 0x2211u),
                GbaOp.Write(2, 0x03000052u, 0x4433u),
                GbaOp.Write(2, 0x03000054u, 0x6655u),
                GbaOp.Write(2, 0x03000056u, 0x8877u),
            ),
            r.ops,
        )
    }

    @Test
    fun `key test, master code and refusals`() {
        assertEquals(listOf(GbaOp.If(Compare.NAND, 2, 0x04000130u, 0x0001u, 1)), cb("D0000020 0001").ops)
        assertEquals(0x08123456u, cb("10123456 0000").hook)
        assertFalse(cb("D0000010 0001").ok)
        assertFalse(cb("10123456 0000", "10123458 0000").ok)
        assertFalse(cb("not a code").ok)
        assertTrue(cb("50000050 0000").issues.single().strict)
        assertTrue(cb("43000050 0007").issues.single().strict)
    }

    @Test
    fun `format detection by shape`() {
        assertEquals(CodeFormat.GBA_RAW_VBA, GbaFormatDetector.detect(listOf("03001234:FF", "03001236:ABCD")).format)
        assertEquals(CodeFormat.GBA_CODEBREAKER, GbaFormatDetector.detect(listOf("83000050 1234")).format)
        assertEquals(CodeFormat.GBA_PAR_V3_RAW, GbaFormatDetector.detect(listOf("00300000 00000078", "02300002 00005678")).format)
        assertEquals(CodeFormat.GBA_GAMESHARK_V1_RAW, GbaFormatDetector.detect(listOf("03001234 000000FF", "13001236 0000ABCD")).format)
        assertEquals(null, GbaFormatDetector.detect(listOf("03001234:FF", "83000050 1234")).format)
        assertEquals(null, GbaFormatDetector.detect(emptyList()).format)
    }
}
