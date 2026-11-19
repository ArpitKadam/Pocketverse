// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba.api

/**
 * One decoded GBA cheat operation. Operations run in order each frame. A conditional that is false skips the next
 * [If.skip] operations (counted in operations, as mGBA counts its entries), so a button code is two operations.
 *
 * Values are masked to their width. Addresses are full 32-bit GBA bus addresses.
 */
sealed interface GbaOp {
    /** Write [value] ([width] = 1, 2 or 4 bytes) to [address]. */
    data class Write(val width: Int, val address: UInt, val value: UInt) : GbaOp

    /** Replace [width] bytes of ROM at [address]. Applied once, not counted by conditionals. */
    data class RomPatch(val width: Int, val address: UInt, val value: UInt) : GbaOp

    /** If the 16-bit value at [address] does not satisfy [compare] against [operand], skip the next [skip] operations. */
    data class If(val compare: Compare, val address: UInt, val operand: UInt, val skip: Int) : GbaOp

    /** Runs the next operation only while the cheat button is held. */
    data object IfButton : GbaOp

    /** Master code: the address the real device hooks. Recorded, not emulated (docs/architecture/CHEAT_ENGINE.md). */
    data class Hook(val address: UInt) : GbaOp

    /** Game ID line (`NNNNNNNN 001DC0DE`); [gameCode] is the four ASCII letters. No effect. */
    data class IdCode(val gameCode: String) : GbaOp
}

/** Unsigned comparisons of a memory value against the operand. */
enum class Compare { EQ, NE, LE, GE }

/** A line that could not be decoded; [line] is the 0-based index into the cheat's lines. */
data class DecodeIssue(val line: Int, val message: String)

class GbaDecoded(val ops: List<GbaOp>, val issues: List<DecodeIssue>) {
    val ok: Boolean get() = issues.isEmpty()
}
