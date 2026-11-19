// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba.api

import com.pocketverse.cheats.core.api.DecodeIssue
/**
 * Decodes original GameShark codes (also Pro Action Replay v1/v2) from canonical `XXXXXXXX YYYYYYYY` lines.
 * Behaviour follows mGBA (`docs/research/CHEAT_FORMATS.md` section 2.5), because mGBA is the core that runs the codes;
 * where this decoder is deliberately stricter than mGBA, the line below says so.
 *
 * - `001DC0DE` ID lines are recorded as [GbaDecoded.gameCode] and do nothing (mGBA would run them as a write).
 * - Group write (`3`): a count of 0 is an error, and a count of 1 takes no continuation line (mGBA swallows one).
 * - Conditional (`D`) selectors above 3 are an error (mGBA leaves the type undefined).
 * - Unimplemented button forms (`8A4`, `80F` slowdown), a second master code and unknown top nibbles are errors.
 */
object GameSharkDecoder {
    private const val ID_MARKER = 0x001DC0DEu
    private const val RESEED = 0xDEADFACEu

    /** [encrypted] true: lines are run through the GameShark v1 cipher first. */
    fun decode(lines: List<String>, encrypted: Boolean): GbaDecoded {
        val ops = ArrayList<GbaOp>()
        val patches = ArrayList<RomPatch>()
        val issues = ArrayList<DecodeIssue>()
        var gameCode: String? = null
        var hook: UInt? = null
        val cipher = if (encrypted) GameSharkCipher(CipherFamily.GAMESHARK_V1) else null
        var pendingValue = 0u
        var pendingAddresses = 0

        lines.forEachIndexed { index, text ->
            val block = GbaLines.parse16(text) ?: return@forEachIndexed run {
                issues += DecodeIssue(index, "Not a 16-digit GameShark line")
            }
            val (op1, op2) = if (cipher != null) cipher.decrypt(block) else block

            if (pendingAddresses > 0) {
                ops += GbaOp.Write(4, op1, pendingValue)
                if (--pendingAddresses > 0) {
                    ops += GbaOp.Write(4, op2, pendingValue)
                    --pendingAddresses
                }
                return@forEachIndexed
            }
            if (op2 == ID_MARKER) {
                gameCode = GbaLines.ascii(op1)
                return@forEachIndexed
            }
            val address = op1 and 0x0FFFFFFFu
            when (op1 shr 28) {
                0u -> ops += GbaOp.Write(1, address, op2 and 0xFFu)
                1u -> ops += GbaOp.Write(2, address, op2 and 0xFFFFu)
                2u -> ops += GbaOp.Write(4, address, op2)
                3u -> {
                    val count = (op1 and 0xFFFFu).toInt()
                    if (count == 0) {
                        issues += DecodeIssue(index, "Group write with a count of 0", strict = true)
                    } else {
                        ops += GbaOp.Write(4, op2, op2)
                        pendingValue = op2
                        pendingAddresses = count - 1
                    }
                }
                6u -> patches += RomPatch(2, 0x08000000u or ((op1 and 0xFFFFFFu) shl 1), op2 and 0xFFFFu)
                8u -> when ((op1 and 0x00F00000u).toInt()) {
                    0x00100000 -> { ops += GbaOp.IfButton; ops += GbaOp.Write(1, op1 and 0x0F0FFFFFu, op2 and 0xFFu) }
                    0x00200000 -> { ops += GbaOp.IfButton; ops += GbaOp.Write(2, op1 and 0x0F0FFFFFu, op2 and 0xFFFFu) }
                    else -> issues += DecodeIssue(index, "This button code type is not supported")
                }
                0xDu -> if (op1 == RESEED) {
                    cipher?.reseed((op2 and 0xFFFFu).toInt())
                } else {
                    val compare = when (op2 shr 20) {
                        0u -> Compare.EQ
                        1u -> Compare.NE
                        2u -> Compare.LE
                        3u -> Compare.GE
                        else -> null
                    }
                    if (compare == null) issues += DecodeIssue(index, "Unknown condition type ${op2 shr 20}", strict = true)
                    else ops += GbaOp.If(compare, 2, address, op2 and 0xFFFFu, 1)
                }
                0xEu -> ops += GbaOp.If(Compare.EQ, 2, op2 and 0x0FFFFFFFu, op1 and 0xFFFFu, ((op1 shr 16) and 0xFFu).toInt())
                0xFu -> if (hook != null) {
                    issues += DecodeIssue(index, "Only one master code is allowed")
                } else {
                    hook = 0x08000000u or (op1 and 0x01FFFFFFu)
                }
                else -> issues += DecodeIssue(index, "Unsupported GameShark code type ${(op1 shr 28).toString(16).uppercase()}")
            }
        }
        if (pendingAddresses > 0) issues += DecodeIssue(lines.size - 1, "Group write is missing $pendingAddresses address(es)", strict = true)
        return GbaDecoded(if (issues.isEmpty()) ops else emptyList(), patches, hook, gameCode, issues)
    }
}

/** Decodes raw `AAAAAAAA:VV`, `:VVVV` and `:VVVVVVVV` lines (VBA style). */
object RawDecoder {
    fun decode(lines: List<String>): GbaDecoded {
        val ops = ArrayList<GbaOp>()
        val patches = ArrayList<RomPatch>()
        val issues = ArrayList<DecodeIssue>()
        lines.forEachIndexed { index, text ->
            val m = Regex("^([0-9A-Fa-f]{8}):([0-9A-Fa-f]{2}|[0-9A-Fa-f]{4}|[0-9A-Fa-f]{8})$").matchEntire(text.trim())
            if (m == null) {
                issues += DecodeIssue(index, "Not a raw address:value line")
                return@forEachIndexed
            }
            val address = m.groupValues[1].toUInt(16)
            val value = m.groupValues[2].toUInt(16)
            val width = m.groupValues[2].length / 2
            // Same split as mGBA: below ROM or at/after the SRAM end is memory, between is a ROM patch.
            if (address < 0x08000000u || address >= 0x0E000000u) ops += GbaOp.Write(width, address, value)
            else patches += RomPatch(width, address, value)
        }
        return GbaDecoded(if (issues.isEmpty()) ops else emptyList(), patches, null, null, issues)
    }
}

internal object GbaLines {
    private val sixteen = Regex("^([0-9A-Fa-f]{8}) ?([0-9A-Fa-f]{8})$")

    fun parse16(text: String): Block? {
        val m = sixteen.matchEntire(text.trim()) ?: return null
        return Block(m.groupValues[1].toUInt(16), m.groupValues[2].toUInt(16))
    }

    private val twelve = Regex("^([0-9A-Fa-f]{8}) ?([0-9A-Fa-f]{4})$")

    /** `XXXXXXXX YYYY` as the 32-bit word and the 16-bit half word. */
    fun parse12(text: String): Pair<UInt, Int>? {
        val m = twelve.matchEntire(text.trim()) ?: return null
        return m.groupValues[1].toUInt(16) to m.groupValues[2].toInt(16)
    }

    fun ascii(word: UInt): String =
        (24 downTo 0 step 8).map { ((word shr it) and 0xFFu).toInt().toChar() }.joinToString("") {
            if (it.code in 0x20..0x7E) it.toString() else "?"
        }
}
