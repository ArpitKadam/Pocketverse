// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds.api

import com.pocketverse.cheats.core.api.DecodeIssue

/**
 * One decoded Action Replay DS instruction. A code is a small register machine: an offset added to write addresses,
 * a data register, a condition stack and one loop. Addresses are the code's 28-bit field (`a and 0x0FFFFFFF`).
 */
sealed interface ArOp {
    /** Write the low [width] bytes of [value] to [address] plus the offset (opcodes 0x to 2x). */
    data class Write(val width: Int, val address: UInt, val value: UInt) : ArOp

    /** Push the condition, then set it to `value COMPARE memory32[address]` (opcodes 3x to 6x). */
    data class If(val compare: ArCompare, val address: UInt, val value: UInt) : ArOp

    /** As [If] on 16 bits: `value COMPARE (memory16[address] and not ignoreMask)` (opcodes 7x to Ax). */
    data class IfMasked(val compare: ArCompare, val address: UInt, val value: UInt, val ignoreMask: UInt) : ArOp

    /** Bx: offset = memory32[address + offset]. */
    data class LoadOffset(val address: UInt) : ArOp

    /** C0: repeat the instructions up to the next [Next] or [NextFlush] [count] more times. */
    data class For(val count: UInt) : ArOp

    /** C5: count one run of this instruction; if the condition holds, push it and test `(counter and mask) == check`. */
    data class IfCounter(val mask: UInt, val check: UInt) : ArOp

    /** C6: memory32[address] = offset. */
    data class StoreOffset(val address: UInt) : ArOp

    /** D0 */
    data object EndIf : ArOp

    /** D1 */
    data object Next : ArOp

    /** D2: like [Next], and on leaving the loop clears offset, data register and condition. */
    data object NextFlush : ArOp

    /** D3 */
    data class SetOffset(val value: UInt) : ArOp

    /** D4 (this core: data register += value) */
    data class AddData(val value: UInt) : ArOp

    /** D5 */
    data class SetData(val value: UInt) : ArOp

    /** D6 to D8: write the data register at [address] + offset, then offset += width. */
    data class StoreData(val width: Int, val address: UInt) : ArOp

    /** D9 to DB: data register = value of [width] bytes at [address] + offset. */
    data class LoadData(val width: Int, val address: UInt) : ArOp

    /** DC */
    data class AddOffset(val value: UInt) : ArOp

    /** Ex: copy the [length] bytes held in [words] (little-endian) to [address] + offset. */
    data class CopyIn(val address: UInt, val length: UInt, val words: List<UInt>) : ArOp

    /** Fx: copy [length] bytes from the address held in the offset to [address]. */
    data class CopyMem(val address: UInt, val length: UInt) : ArOp

    /** An opcode the DS core stops at (C4 and the unused values). Everything before it still ran. */
    data class Unsupported(val first: UInt, val second: UInt) : ArOp
}

/** `value COMPARE memory`, unsigned. [GT] means the code's value is greater than memory. */
enum class ArCompare { GT, LT, EQ, NE }

class ArDecoded(
    val ops: List<ArOp>,
    val issues: List<DecodeIssue> = emptyList(),
    /** Notes that do not stop the code from running (an opcode the core aborts on). */
    val warnings: List<DecodeIssue> = emptyList(),
) {
    val ok: Boolean get() = issues.isEmpty()
}
