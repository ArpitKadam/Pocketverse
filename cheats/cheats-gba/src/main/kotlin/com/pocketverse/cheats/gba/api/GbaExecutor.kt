// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba.api

/** What the cheat executor needs from a GBA: the bus, as the CPU sees it. Multi-byte values are little-endian. */
interface GbaMemory {
    fun read(address: UInt, width: Int): UInt
    fun write(address: UInt, width: Int, value: UInt)
}

/**
 * Runs decoded GBA cheats against a [GbaMemory], once per call (call it every frame). This is a port of mGBA's cheat
 * loop (`mCheatRefresh`) over [GbaOp], quirks included, so its results can be compared with mGBA itself. The libretro
 * cores run the real thing; this exists to test the decoders and to preview what a code does.
 */
object GbaExecutor {
    fun run(cheat: GbaDecoded, memory: GbaMemory, buttonDown: Boolean) {
        val ops = cheat.ops
        var elseLoc = 0
        var endLoc = 0
        var i = 0
        while (i < ops.size) {
            var skip = 0
            var elseSkip = 0
            var condition = true
            when (val op = ops[i]) {
                is GbaOp.Write -> memory.write(op.address, op.width, op.value)
                is GbaOp.Fill -> {
                    var address = op.address
                    var value = op.value
                    repeat(op.count) {
                        memory.write(address, op.width, value)
                        address += op.addressStep
                        value += op.valueStep
                    }
                }
                is GbaOp.IndirectWrite -> memory.write(memory.read(op.pointer, 4) + op.offset, op.width, op.value)
                is GbaOp.Add -> memory.write(op.address, op.width, memory.read(op.address, op.width) + op.operand)
                is GbaOp.And -> memory.write(op.address, op.width, memory.read(op.address, op.width) and op.operand)
                is GbaOp.Or -> memory.write(op.address, op.width, memory.read(op.address, op.width) or op.operand)
                is GbaOp.If -> {
                    condition = test(op, memory)
                    skip = op.skip
                    elseSkip = op.elseSkip
                }
                GbaOp.IfButton -> {
                    condition = buttonDown
                    skip = 1
                }
            }
            if (elseLoc != 0 && i == elseLoc) {
                i = endLoc
                endLoc = 0
            }
            if (skip > 0 && !condition) {
                i += skip
            } else if (elseSkip > 0) {
                elseLoc = i + skip
                endLoc = elseLoc + elseSkip
            }
            i++
        }
    }

    private fun test(op: GbaOp.If, memory: GbaMemory): Boolean {
        if (op.compare == Compare.NEVER) return false
        val value = memory.read(op.address, op.width)
        val a = value.toInt()
        val b = op.operand.toInt()
        return when (op.compare) {
            Compare.EQ -> a == b
            Compare.NE -> a != b
            Compare.LT -> a < b
            Compare.GT -> a > b
            Compare.LE -> a <= b
            Compare.GE -> a >= b
            Compare.ULT -> value < op.operand
            Compare.UGT -> value > op.operand
            Compare.AND -> (a and b) != 0
            Compare.NAND -> (a and b) == 0
            Compare.NEVER -> false
        }
    }
}
