// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds.api

/** The ARM7 bus as the cheat engine sees it. Multi-byte values are little-endian. */
interface NdsMemory {
    fun read8(address: UInt): UInt
    fun read16(address: UInt): UInt
    fun read32(address: UInt): UInt
    fun write8(address: UInt, value: UInt)
    fun write16(address: UInt, value: UInt)
    fun write32(address: UInt, value: UInt)
}

/**
 * Runs a decoded Action Replay DS code once (call it every frame, as the real device does at each vertical blank).
 * A port of the libretro melonDS core's `AREngine::RunCheat`, quirks included: an `if` met while the condition is
 * false is skipped without being pushed, but its `D0` still pops. The conformance test compares it with that code.
 */
object ArExecutor {
    /** Safety net for codes whose loops never end; the real core has none. */
    private const val STEP_LIMIT = 5_000_000

    fun run(ops: List<ArOp>, memory: NdsMemory) {
        var offset = 0u
        var data = 0u
        var cond = 1u
        var condStack = 0u
        var loopStart = 0
        var loopCount = 0u
        var loopCond = 1u
        var loopCondStack = 0u
        var counter = 0u
        var i = 0
        var steps = 0

        while (i < ops.size && steps++ < STEP_LIMIT) {
            val op = ops[i++]
            val alwaysRuns = op === ArOp.EndIf || op === ArOp.Next || op === ArOp.NextFlush || op is ArOp.IfCounter
            if (cond == 0u && !alwaysRuns) continue
            when (op) {
                is ArOp.Write -> {
                    val at = op.address + offset
                    when (op.width) {
                        4 -> memory.write32(at, op.value)
                        2 -> memory.write16(at, op.value)
                        else -> memory.write8(at, op.value)
                    }
                }
                is ArOp.If -> {
                    condStack = (condStack shl 1) or cond
                    cond = if (compare(op.compare, op.value, memory.read32(op.address))) 1u else 0u
                }
                is ArOp.IfMasked -> {
                    condStack = (condStack shl 1) or cond
                    val check = memory.read16(op.address) and op.ignoreMask.inv() and 0xFFFFu
                    cond = if (compare(op.compare, op.value, check)) 1u else 0u
                }
                is ArOp.LoadOffset -> offset = memory.read32(op.address + offset)
                is ArOp.For -> {
                    loopStart = i
                    loopCount = op.count
                    loopCond = cond
                    loopCondStack = condStack
                }
                is ArOp.IfCounter -> {
                    counter++
                    if (cond != 0u) {
                        condStack = (condStack shl 1) or cond
                        cond = if ((counter and op.mask) == op.check) 1u else 0u
                    }
                }
                is ArOp.StoreOffset -> memory.write32(op.address, offset)
                ArOp.EndIf -> {
                    cond = condStack and 1u
                    condStack = condStack shr 1
                }
                ArOp.Next -> if (loopCount > 0u) {
                    loopCount--
                    i = loopStart
                } else {
                    cond = loopCond
                    condStack = loopCondStack
                }
                ArOp.NextFlush -> if (loopCount > 0u) {
                    loopCount--
                    i = loopStart
                } else {
                    offset = 0u
                    data = 0u
                    condStack = 0u
                    cond = 1u
                }
                is ArOp.SetOffset -> offset = op.value
                is ArOp.AddData -> data += op.value
                is ArOp.SetData -> data = op.value
                is ArOp.StoreData -> {
                    val at = op.address + offset
                    when (op.width) {
                        4 -> memory.write32(at, data)
                        2 -> memory.write16(at, data and 0xFFFFu)
                        else -> memory.write8(at, data and 0xFFu)
                    }
                    offset += op.width.toUInt()
                }
                is ArOp.LoadData -> {
                    val at = op.address + offset
                    data = when (op.width) {
                        4 -> memory.read32(at)
                        2 -> memory.read16(at)
                        else -> memory.read8(at)
                    }
                }
                is ArOp.AddOffset -> offset += op.value
                is ArOp.CopyIn -> copyIn(op, offset, memory)
                is ArOp.CopyMem -> {
                    var src = offset
                    var dst = op.address
                    var left = op.length
                    while (left >= 4u) {
                        memory.write32(dst, memory.read32(src))
                        src += 4u
                        dst += 4u
                        left -= 4u
                    }
                    while (left > 0u) {
                        memory.write8(dst, memory.read8(src))
                        src++
                        dst++
                        left--
                    }
                }
                is ArOp.Unsupported -> return
            }
        }
    }

    private fun compare(kind: ArCompare, value: UInt, memory: UInt): Boolean = when (kind) {
        ArCompare.GT -> value > memory
        ArCompare.LT -> value < memory
        ArCompare.EQ -> value == memory
        ArCompare.NE -> value != memory
    }

    private fun copyIn(op: ArOp.CopyIn, offset: UInt, memory: NdsMemory) {
        var dst = op.address + offset
        var left = op.length
        var word = 0
        while (left >= 8u) {
            memory.write32(dst, op.words[word++])
            dst += 4u
            memory.write32(dst, op.words[word++])
            dst += 4u
            left -= 8u
        }
        if (left > 0u) {
            // The last pair holds the leftover bytes, low byte first.
            var index = 0
            if (left >= 4u) {
                memory.write32(dst, op.words[word])
                dst += 4u
                index = 4
                left -= 4u
            }
            while (left > 0u) {
                memory.write8(dst, (op.words[word + index / 4] shr (8 * (index % 4))) and 0xFFu)
                index++
                dst++
                left--
            }
        }
    }
}
