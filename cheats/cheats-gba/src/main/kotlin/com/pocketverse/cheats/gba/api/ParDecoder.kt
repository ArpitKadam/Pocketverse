// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba.api

import com.pocketverse.cheats.core.api.DecodeIssue
/**
 * Decodes Pro Action Replay v3 / GameShark Advance v3 codes from canonical `XXXXXXXX YYYYYYYY` lines. The layout of
 * the first word is in `docs/research/CHEAT_FORMATS.md` section 2.6; behaviour follows mGBA entry for entry, because
 * mGBA runs the codes (the conformance test compares against mGBA itself). Deliberate differences are marked
 * `strict` in [DecodeIssue]:
 *
 * - a block (`80...` conditional) that is never closed with an end-if line (mGBA then ignores the condition),
 * - a special line (`00000000 xxxxxxxx`) whose function is unknown (mGBA ignores it),
 * - a fill, button or ROM-patch line without its value line,
 * - a width field of 3 on a write (mGBA's behaviour is undefined).
 *
 * Disable-type conditionals (`C0`), slowdown, end-if or else with no open block, a second master code and the
 * bit-24 rule are refused exactly as mGBA refuses them.
 */
object ParDecoder {
    private const val ID_MARKER = 0x001DC0DEu
    private const val RESEED = 0xDEADFACEu
    private const val COND = 0x38000000u
    private const val IO_BASE = 0x04000000u

    /** [encrypted] true: lines are run through the PAR v3 cipher first. */
    fun decode(lines: List<String>, encrypted: Boolean): GbaDecoded {
        val state = State()
        val cipher = if (encrypted) GameSharkCipher(CipherFamily.PAR_V3) else null
        lines.forEachIndexed { index, text ->
            val block = GbaLines.parse16(text)
            if (block == null) {
                state.issues += DecodeIssue(index, "Not a 16-digit Action Replay line")
            } else {
                val (op1, op2) = if (cipher != null) cipher.decrypt(block) else block
                state.line(index, op1, op2, cipher)
            }
        }
        state.finish(lines.size)
        val ok = state.issues.isEmpty()
        return GbaDecoded(if (ok) state.ops else emptyList(), state.patches, state.hook, state.gameCode, state.issues)
    }

    private class State {
        val ops = ArrayList<GbaOp>()
        val patches = ArrayList<RomPatch>()
        val issues = ArrayList<DecodeIssue>()
        var hook: UInt? = null
        var gameCode: String? = null

        /** The ROM patch waiting for its value line. */
        private var patchAddress: UInt? = null

        /** Index in [ops] of the entry waiting for its value line, with the line that started it. */
        private var pending: Int? = null
        private var pendingLine = 0

        /** Open block: index of its [GbaOp.If] in [ops], and the true-branch length if an else was seen. */
        private var block: Int? = null
        private var elseAt = 0

        fun line(index: Int, op1: UInt, op2: UInt, cipher: GameSharkCipher?) {
            patchAddress?.let {
                patches += RomPatch(2, it, op1 and 0xFFFFu)
                patchAddress = null
                return
            }
            pending?.let { completePending(it, op1, op2); return }
            if (op2 == ID_MARKER) {
                gameCode = GbaLines.ascii(op1)
                return
            }
            when {
                op1 == 0u -> special(index, op2)
                op1 == RESEED -> cipher?.reseed((op2 and 0xFFFFu).toInt())
                op1 shr 24 == 0xC4u ->
                    if (hook != null) issues += DecodeIssue(index, "Only one master code is allowed")
                    else hook = 0x08000000u or (op1 and 0x01FFFFFEu)
                op1 and COND != 0u -> conditional(index, op1, op2)
                else -> write(index, op1, op2)
            }
        }

        fun finish(lineCount: Int) {
            if (pending != null) issues += DecodeIssue(pendingLine, "This code needs a value line after it", strict = true)
            if (patchAddress != null) issues += DecodeIssue(lineCount - 1, "ROM patch needs a value line after it", strict = true)
            if (block != null) issues += DecodeIssue(lineCount - 1, "A conditional block is never closed (no end-if line)", strict = true)
        }

        private fun completePending(at: Int, op1: UInt, op2: UInt) {
            pending = null
            val entry = ops[at]
            if (entry is GbaOp.Write) {
                val value = op1 and mask(entry.width)
                if (at > 0 && ops[at - 1] == GbaOp.IfButton) {
                    ops[at] = entry.copy(value = value)
                } else {
                    ops[at] = GbaOp.Fill(
                        width = entry.width,
                        address = entry.address,
                        value = value,
                        count = ((op2 shr 16) and 0xFFu).toInt(),
                        addressStep = (op2 and 0xFFFFu) * entry.width.toUInt(),
                        valueStep = op2 shr 24,
                    )
                }
            }
        }

        private fun special(index: Int, op2: UInt) {
            val address = parAddress(op2)
            when (op2 and 0xFF000000u) {
                0x00000000u -> Unit
                0x08000000u -> issues += DecodeIssue(index, "Slowdown codes are not supported")
                0x10000000u -> button(index, 1, address)
                0x12000000u -> button(index, 2, address)
                0x14000000u -> button(index, 4, address)
                0x18000000u, 0x1A000000u, 0x1C000000u, 0x1E000000u ->
                    patchAddress = 0x08000000u or ((op2 and 0xFFFFFFu) shl 1)
                0x40000000u -> if (block != null) endBlock() else issues += DecodeIssue(index, "End-if without a conditional block")
                0x60000000u -> if (block != null) elseAt = ops.size - block!! - 1 else issues += DecodeIssue(index, "Else without a conditional block")
                0x80000000u -> startFill(index, 1, address)
                0x82000000u -> startFill(index, 2, address)
                0x84000000u -> startFill(index, 4, address)
                else -> issues += DecodeIssue(index, "Unknown special code ${"%08X".format(op2.toLong())}", strict = true)
            }
        }

        private fun button(index: Int, width: Int, address: UInt) {
            ops += GbaOp.IfButton
            startFill(index, width, address)
        }

        private fun startFill(index: Int, width: Int, address: UInt) {
            ops += GbaOp.Write(width, address, 0u)
            pending = ops.lastIndex
            pendingLine = index
        }

        private fun write(index: Int, op1: UInt, op2: UInt) {
            val widthField = ((op1 shr 25) and 3u).toInt()
            var width = 1 shl widthField
            var address = parAddress(op1)
            val base = op1 and 0xC0000000u
            if (widthField == 3 && base != 0xC0000000u) {
                issues += DecodeIssue(index, "Width field 3 is not valid for a write", strict = true)
                return
            }
            val op: GbaOp = when (base) {
                0x00000000u -> {
                    val repeat = if (width < 4) (op2 shr (width * 8)) + 1u else 1u
                    val value = op2 and mask(width)
                    if (repeat == 1u) GbaOp.Write(width, address, value)
                    else GbaOp.Fill(width, address, value, repeat.toInt(), width.toUInt(), 0u)
                }
                0x40000000u -> {
                    val offset = if (width < 4) (op2 shr (width * 8)) * width.toUInt() else 0u
                    GbaOp.IndirectWrite(width, address, offset, op2 and mask(width))
                }
                0x80000000u -> GbaOp.Add(width, address, op2 and mask(width))
                else -> {
                    width = (((op1 shr 24) and 1u) + 1u).toInt()
                    address = IO_BASE or (op1 and 0x00FFFFFFu)
                    GbaOp.Write(width, address, op2 and mask(width))
                }
            }
            if (op1 and 0x01000000u != 0u && op1 and 0xFE000000u != 0xC6000000u) {
                issues += DecodeIssue(index, "Bit 24 must be 0 for this code type")
                return
            }
            ops += op
        }

        private fun conditional(index: Int, op1: UInt, op2: UInt) {
            val action = op1 and 0xC0000000u
            if (action == 0xC0000000u) {
                issues += DecodeIssue(index, "Disable-type conditionals are not supported")
                return
            }
            val widthField = ((op1 shr 25) and 3u).toInt()
            val width = 1 shl widthField
            val compare = if (widthField == 3) Compare.NEVER else when ((op1 and COND).toInt() ushr 27) {
                1 -> Compare.EQ
                2 -> Compare.NE
                3 -> Compare.LT
                4 -> Compare.GT
                5 -> Compare.ULT
                6 -> Compare.UGT
                else -> Compare.AND
            }
            val operand = if (widthField == 3) 0u else op2 and mask(width)
            val w = if (widthField == 3) 0 else width
            when (action) {
                0x00000000u -> ops += GbaOp.If(compare, w, parAddress(op1), operand, 1)
                0x40000000u -> ops += GbaOp.If(compare, w, parAddress(op1), operand, 2)
                else -> {
                    ops += GbaOp.If(compare, w, parAddress(op1), operand, 0)
                    // The new block's own line counts as part of the block it closes (mGBA does the same).
                    if (block != null) endBlock()
                    block = ops.lastIndex
                    elseAt = 0
                }
            }
        }

        private fun endBlock() {
            val start = block!!
            val size = ops.size - start - 1
            val opening = ops[start] as GbaOp.If
            ops[start] = if (elseAt != 0) opening.copy(skip = elseAt, elseSkip = size - elseAt) else opening.copy(skip = size)
            block = null
        }
    }

    /** Address field: low 20 bits stay, bits 23..20 move up to bits 27..24. */
    private fun parAddress(x: UInt): UInt = (x and 0xFFFFFu) or ((x shl 4) and 0x0F000000u)

    private fun mask(width: Int): UInt = if (width >= 4) 0xFFFFFFFFu else (1u shl (width * 8)) - 1u
}
