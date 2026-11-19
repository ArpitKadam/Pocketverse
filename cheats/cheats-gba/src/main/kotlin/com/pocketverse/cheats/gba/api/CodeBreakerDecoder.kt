// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba.api

import com.pocketverse.cheats.core.api.DecodeIssue
/**
 * The Code Breaker cipher: a 48-bit scramble that a `9xxxxxxx yyyy` line seeds. Every line after the seed line is
 * encrypted. This is a port of mGBA's `codebreaker.c` (`docs/research/CHEAT_FORMATS.md` section 2.8); the table
 * shuffle uses a hand-rolled modulo, so it is copied step for step, not simplified.
 */
class CodeBreakerCipher {
    private val table = IntArray(0x30)
    private val seeds = Array(4) { 0u }
    private var rng = 0u

    /** The seed line's first word. Zero until a seed line was seen: lines are then plain. */
    var master = 0u
        private set

    val isSeeded: Boolean get() = master != 0u

    /** Seeds the cipher from a plain `9xxxxxxx yyyy` line. */
    fun reseed(op1: UInt, op2: Int) {
        rng = (op2 and 0xFF).toUInt() xor 0x1111u
        for (i in table.indices) table[i] = i
        repeat(0x50) {
            val x = swapIndex()
            val y = swapIndex()
            val t = table[x]
            table[x] = table[y]
            table[y] = t
        }
        rng = 0x4EFAD1C3u
        repeat(((op1 shr 24) and 0xFu).toInt()) { rng = rand() }
        seeds[2] = rand()
        seeds[3] = rand()
        rng = (op2 ushr 8).toUInt() xor 0xF254u
        repeat(op2 ushr 8) { rng = rand() }
        seeds[0] = rand()
        seeds[1] = rand()
        master = op1
    }

    /** Decrypts one line; [op2] is 16 bits. Only call when [isSeeded]. */
    fun decrypt(op1: UInt, op2: Int): Pair<UInt, Int> {
        val b = bytes(op1, op2)
        for (i in table.size - 1 downTo 0) {
            val j = table[i]
            val x = (b[i shr 3] shr (i and 7)) and 1
            val y = (b[j shr 3] shr (j and 7)) and 1
            b[i shr 3] = (b[i shr 3] and (1 shl (i and 7)).inv()) or (y shl (i and 7))
            b[j shr 3] = (b[j shr 3] and (1 shl (j and 7)).inv()) or (x shl (j and 7))
        }
        var a1 = word(b) xor seeds[0]
        var a2 = (half(b) xor seeds[1].toInt()) and 0xFFFF
        val c = bytes(a1, a2)
        val m = (master and 0xFFu).toInt()
        val m8 = ((master shr 8) and 0xFFu).toInt()
        for (i in 0 until 5) c[i] = (c[i] xor m8 xor c[i + 1]) and 0xFF
        c[5] = (c[5] xor m8) and 0xFF
        for (i in 5 downTo 1) c[i] = (c[i] xor m xor c[i - 1]) and 0xFF
        c[0] = (c[0] xor m) and 0xFF
        a1 = word(c) xor seeds[2]
        a2 = (half(c) xor seeds[3].toInt()) and 0xFFFF
        return a1 to a2
    }

    private fun bytes(op1: UInt, op2: Int) = intArrayOf(
        (op1 shr 24).toInt() and 0xFF, (op1 shr 16).toInt() and 0xFF, (op1 shr 8).toInt() and 0xFF, op1.toInt() and 0xFF,
        (op2 shr 8) and 0xFF, op2 and 0xFF,
    )

    private fun word(b: IntArray): UInt = (b[0].toUInt() shl 24) or (b[1].toUInt() shl 16) or (b[2].toUInt() shl 8) or b[3].toUInt()
    private fun half(b: IntArray): Int = (b[4] shl 8) or b[5]

    /** Three steps of the LCG, mixed into one 32-bit result. */
    private fun rand(): UInt {
        val roll = rng * 0x41C64E6Du + 0x3039u
        val roll2 = roll * 0x41C64E6Du + 0x3039u
        val roll3 = roll2 * 0x41C64E6Du + 0x3039u
        val mix = ((roll shl 14) and 0xC0000000u) or ((roll2 shr 1) and 0x3FFF8000u) or ((roll3 shr 16) and 0x7FFFu)
        rng = roll3
        return mix
    }

    private fun ror(v: UInt, n: Int): UInt = (v shr n) or (v shl ((32 - n) and 31))

    private fun swapIndex(): Int {
        var roll = rand()
        var count = table.size.toUInt()
        if (roll == count) roll = 0u
        if (roll < count) return roll.toInt()
        var bit = 1u
        while (count < 0x10000000u && count < roll) { count = count shl 4; bit = bit shl 4 }
        while (count < 0x80000000u && count < roll) { count = count shl 1; bit = bit shl 1 }
        var mask: UInt
        while (true) {
            mask = 0u
            if (roll >= count) roll -= count
            if (roll >= count shr 1) { roll -= count shr 1; mask = mask or ror(bit, 1) }
            if (roll >= count shr 2) { roll -= count shr 2; mask = mask or ror(bit, 2) }
            if (roll >= count shr 3) { roll -= count shr 3; mask = mask or ror(bit, 3) }
            if (roll == 0u || (bit shr 4) == 0u) break
            bit = bit shr 4
            count = count shr 4
        }
        mask = mask and 0xE0000000u
        if (mask == 0u || (bit and 7u) == 0u) return checked(roll)
        if (mask and ror(bit, 3) != 0u) roll += count shr 3
        if (mask and ror(bit, 2) != 0u) roll += count shr 2
        if (mask and ror(bit, 1) != 0u) roll += count shr 1
        return checked(roll)
    }

    private fun checked(index: UInt): Int {
        check(index < table.size.toUInt()) { "Code Breaker table index out of range" }
        return index.toInt()
    }
}

/**
 * Decodes Code Breaker codes from canonical `XXXXXXXX YYYY` lines, plain or encrypted (an encrypted set starts with a
 * `9xxxxxxx yyyy` seed line). Behaviour follows mGBA (`docs/research/CHEAT_FORMATS.md` section 2.8):
 *
 * - `0xxxxxxx` game-ID lines do nothing, `1` is the master code, `D0000020 yyyy` is the only key test, other `D`
 *   forms are refused.
 * - Strict (mGBA accepts and mis-runs): a super code (`5`) with a count of 0, and data lines missing at the end of a
 *   super code or slide.
 */
object CodeBreakerDecoder {
    private const val KEYINPUT = 0x04000130u

    /** [encrypted] false ignores seed lines and never decrypts (used to compare with a ciphertext run). */
    fun decode(lines: List<String>, encrypted: Boolean = true): GbaDecoded {
        val cipher = CodeBreakerCipher()
        val ops = ArrayList<GbaOp>()
        val issues = ArrayList<DecodeIssue>()
        var hook: UInt? = null
        /** Index in [ops] of the entry still waiting for data lines. */
        var pending: Int? = null
        var remaining = 0

        lines.forEachIndexed { index, text ->
            val parsed = GbaLines.parse12(text)
            if (parsed == null) {
                issues += DecodeIssue(index, "Not a 12-digit Code Breaker line")
                return@forEachIndexed
            }
            var (op1, op2) = parsed
            if (encrypted && cipher.isSeeded) cipher.decrypt(op1, op2).let { op1 = it.first; op2 = it.second }

            val at = pending
            if (at != null) {
                if (remaining > 0) {
                    var last = at
                    ops[last] = (ops[last] as GbaOp.Write).copy(value = swap16(op1 shr 16))
                    remaining--
                    if (remaining > 0) {
                        ops += GbaOp.Write(2, (ops[last] as GbaOp.Write).address + 2u, swap16(op1 and 0xFFFFu))
                        last = ops.lastIndex
                        remaining--
                    }
                    if (remaining > 0) {
                        ops += GbaOp.Write(2, (ops[last] as GbaOp.Write).address + 2u, swap16(op2.toUInt()))
                        last = ops.lastIndex
                        remaining--
                    }
                    if (remaining == 0) {
                        pending = null
                    } else {
                        ops += GbaOp.Write(2, (ops[last] as GbaOp.Write).address + 2u, 0u)
                        pending = ops.lastIndex
                    }
                } else {
                    val w = ops[at] as GbaOp.Write
                    ops[at] = GbaOp.Fill(2, w.address, w.value, (op1 and 0xFFFFu).toInt(), op2.toUInt(), op1 shr 16)
                    pending = null
                }
                return@forEachIndexed
            }

            val address = op1 and 0x0FFFFFFFu
            val value = op2.toUInt()
            when (op1 shr 28) {
                0x0u -> Unit
                0x1u -> if (hook != null) issues += DecodeIssue(index, "Only one master code is allowed")
                else hook = 0x08000000u or (op1 and 0x01FFFFFFu)
                0x2u -> ops += GbaOp.Or(2, address, value)
                0x3u -> ops += GbaOp.Write(1, address, value and 0xFFu)
                0x4u -> { ops += GbaOp.Write(2, address, value); pending = ops.lastIndex }
                0x5u -> {
                    if (op2 == 0) {
                        issues += DecodeIssue(index, "Super code with a count of 0", strict = true)
                    } else {
                        ops += GbaOp.Write(2, address, value)
                        pending = ops.lastIndex
                        remaining = op2
                    }
                }
                0x6u -> ops += GbaOp.And(2, address, value)
                0x7u -> ops += GbaOp.If(Compare.EQ, 2, address, value, 1)
                0x8u -> ops += GbaOp.Write(2, address, value)
                0x9u -> if (encrypted) cipher.reseed(op1, op2)
                0xAu -> ops += GbaOp.If(Compare.NE, 2, address, value, 1)
                0xBu -> ops += GbaOp.If(Compare.GT, 2, address, value, 1)
                0xCu -> ops += GbaOp.If(Compare.LT, 2, address, value, 1)
                0xDu -> if (address == 0x20u) ops += GbaOp.If(Compare.NAND, 2, KEYINPUT, value, 1)
                else issues += DecodeIssue(index, "This Code Breaker condition is not supported")
                0xEu -> ops += GbaOp.Add(2, address, value)
                else -> ops += GbaOp.If(Compare.AND, 2, address, value, 1)
            }
        }
        if (pending != null) issues += DecodeIssue(lines.size - 1, "This code needs more data lines after it", strict = true)
        return GbaDecoded(if (issues.isEmpty()) ops else emptyList(), emptyList(), hook, null, issues)
    }

    private fun swap16(v: UInt): UInt = ((v shr 8) or (v shl 8)) and 0xFFFFu
}
