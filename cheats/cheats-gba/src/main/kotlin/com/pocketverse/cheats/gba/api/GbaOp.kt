// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba.api

/**
 * One decoded GBA cheat operation (mGBA calls them entries). Operations run in order each frame. A conditional that
 * is false skips the next [If.skip] operations, so a button code is two operations. ROM patches, the master code and
 * the game ID are not operations and live beside them in [GbaDecoded].
 *
 * Values are masked to their width when written. Addresses are full 32-bit GBA bus addresses.
 */
sealed interface GbaOp {
    /** Write [value] ([width] = 1, 2 or 4 bytes) to [address]. */
    data class Write(val width: Int, val address: UInt, val value: UInt) : GbaOp

    /**
     * Write [count] times: after each write the address moves by [addressStep] bytes and the value by [valueStep]
     * (a "slide"; a plain repeated assign is a slide with a zero value step).
     */
    data class Fill(
        val width: Int,
        val address: UInt,
        val value: UInt,
        val count: Int,
        val addressStep: UInt,
        val valueStep: UInt,
    ) : GbaOp

    /** Read the 32-bit pointer at [pointer], add [offset], and write [value] there. */
    data class IndirectWrite(val width: Int, val pointer: UInt, val offset: UInt, val value: UInt) : GbaOp

    /** Add [operand] to the [width]-byte value at [address]. */
    data class Add(val width: Int, val address: UInt, val operand: UInt) : GbaOp

    /** Bitwise AND of [operand] into the [width]-byte value at [address]. */
    data class And(val width: Int, val address: UInt, val operand: UInt) : GbaOp

    /** Bitwise OR of [operand] into the [width]-byte value at [address]. */
    data class Or(val width: Int, val address: UInt, val operand: UInt) : GbaOp

    /**
     * Compare the [width]-byte value at [address] with [operand]. When false, skip the next [skip] operations. When
     * true and [elseSkip] is above zero, run the next [skip] operations and then jump over [elseSkip] more.
     */
    data class If(
        val compare: Compare,
        val width: Int,
        val address: UInt,
        val operand: UInt,
        val skip: Int,
        val elseSkip: Int = 0,
    ) : GbaOp

    /** Runs the next operation only while the cheat button is held. */
    data object IfButton : GbaOp
}

/** Comparisons as mGBA does them: values are read as 32-bit signed numbers, [ULT] and [UGT] as unsigned. */
enum class Compare {
    EQ, NE, LT, GT, LE, GE, ULT, UGT,

    /** True when `value and operand` is not zero. */
    AND,

    /** True when `value and operand` is zero (Code Breaker key test). */
    NAND,
    NEVER,
}

/** Replace [width] bytes of ROM at [address]. Applied once, not counted by conditionals. */
data class RomPatch(val width: Int, val address: UInt, val value: UInt)

/**
 * A line that could not be decoded; [line] is the 0-based index into the cheat's lines. [strict] marks lines mGBA
 * would accept (and then ignore or mis-run) that this decoder refuses on purpose.
 */
data class DecodeIssue(val line: Int, val message: String, val strict: Boolean = false)

class GbaDecoded(
    val ops: List<GbaOp>,
    val romPatches: List<RomPatch> = emptyList(),
    /** Master code: the address the real device hooks. Recorded, not emulated (docs/architecture/CHEAT_ENGINE.md). */
    val hook: UInt? = null,
    /** Four letter game code from an ID line (`NNNNNNNN 001DC0DE`), if any. */
    val gameCode: String? = null,
    val issues: List<DecodeIssue> = emptyList(),
) {
    val ok: Boolean get() = issues.isEmpty()
}
