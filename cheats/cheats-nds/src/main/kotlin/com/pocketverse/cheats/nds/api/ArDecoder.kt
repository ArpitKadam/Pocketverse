// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds.api

import com.pocketverse.cheats.core.api.DecodeIssue

/**
 * Decodes Action Replay DS codes from canonical `AAAAAAAA BBBBBBBB` lines, the way the libretro melonDS core reads
 * them. That core is older than upstream melonDS (`docs/research/CHEAT_FORMATS.md` section 3.3 describes upstream):
 * D4 is a plain add, and an `if` only reads its address, with no offset.
 *
 * - The core stops at `C4` and at the unused opcodes. These decode to [ArOp.Unsupported] with a warning, because
 *   everything before them still runs.
 * - The core holds 64 lines per code and does not check the length: a longer code is refused here.
 * - Strict (the core accepts and then mis-runs): `Ex` data lines missing at the end.
 */
object ArDecoder {
    /** Lines the DS core holds per code (`ARCode.Code[2 * 64]`). */
    const val MAX_LINES = 64

    private val line = Regex("^([0-9A-Fa-f]{8}) ?([0-9A-Fa-f]{8})$")

    fun decode(lines: List<String>): ArDecoded {
        val issues = ArrayList<DecodeIssue>()
        val warnings = ArrayList<DecodeIssue>()
        val pairs = ArrayList<Pair<UInt, UInt>>()
        lines.forEachIndexed { index, text ->
            val m = line.matchEntire(text.trim())
            if (m == null) issues += DecodeIssue(index, "Not a 16-digit Action Replay line")
            else pairs += m.groupValues[1].toUInt(16) to m.groupValues[2].toUInt(16)
        }
        if (lines.size > MAX_LINES) issues += DecodeIssue(MAX_LINES, "The DS core takes at most $MAX_LINES lines per code")
        if (issues.isNotEmpty()) return ArDecoded(emptyList(), issues, warnings)

        val ops = ArrayList<ArOp>()
        var i = 0
        while (i < pairs.size) {
            val (a, b) = pairs[i]
            val at = i
            i++
            val address = a and 0x0FFFFFFFu
            val op: ArOp? = when (val code = (a shr 24).toInt()) {
                in 0x00..0x0F -> ArOp.Write(4, address, b)
                in 0x10..0x1F -> ArOp.Write(2, address, b and 0xFFFFu)
                in 0x20..0x2F -> ArOp.Write(1, address, b and 0xFFu)
                in 0x30..0x3F -> ArOp.If(ArCompare.GT, address, b)
                in 0x40..0x4F -> ArOp.If(ArCompare.LT, address, b)
                in 0x50..0x5F -> ArOp.If(ArCompare.EQ, address, b)
                in 0x60..0x6F -> ArOp.If(ArCompare.NE, address, b)
                in 0x70..0x7F -> ArOp.IfMasked(ArCompare.GT, address, b and 0xFFFFu, b shr 16)
                in 0x80..0x8F -> ArOp.IfMasked(ArCompare.LT, address, b and 0xFFFFu, b shr 16)
                in 0x90..0x9F -> ArOp.IfMasked(ArCompare.EQ, address, b and 0xFFFFu, b shr 16)
                in 0xA0..0xAF -> ArOp.IfMasked(ArCompare.NE, address, b and 0xFFFFu, b shr 16)
                in 0xB0..0xBF -> ArOp.LoadOffset(address)
                0xC0 -> ArOp.For(b)
                0xC5 -> ArOp.IfCounter(b and 0xFFFFu, b shr 16)
                0xC6 -> ArOp.StoreOffset(b)
                0xD0 -> ArOp.EndIf
                0xD1 -> ArOp.Next
                0xD2 -> ArOp.NextFlush
                0xD3 -> ArOp.SetOffset(b)
                0xD4 -> ArOp.AddData(b)
                0xD5 -> ArOp.SetData(b)
                0xD6 -> ArOp.StoreData(4, b)
                0xD7 -> ArOp.StoreData(2, b)
                0xD8 -> ArOp.StoreData(1, b)
                0xD9 -> ArOp.LoadData(4, b)
                0xDA -> ArOp.LoadData(2, b)
                0xDB -> ArOp.LoadData(1, b)
                0xDC -> ArOp.AddOffset(b)
                in 0xE0..0xEF -> {
                    val needed = b / 8u + if (b % 8u != 0u) 1u else 0u
                    val available = (pairs.size - i).toUInt()
                    if (needed > available) {
                        issues += DecodeIssue(at, "This code needs ${needed - available} more data line(s)", strict = true)
                        i = pairs.size
                        null
                    } else {
                        val words = ArrayList<UInt>()
                        repeat(needed.toInt()) { words += pairs[i].first; words += pairs[i].second; i++ }
                        ArOp.CopyIn(address, b, words)
                    }
                }
                in 0xF0..0xFF -> ArOp.CopyMem(address, b)
                else -> {
                    warnings += DecodeIssue(at, "Opcode ${"%02X".format(code)} is not supported by the DS core; the code stops here")
                    ArOp.Unsupported(a, b)
                }
            }
            if (op != null) ops += op
        }
        return ArDecoded(if (issues.isEmpty()) ops else emptyList(), issues, warnings)
    }
}
