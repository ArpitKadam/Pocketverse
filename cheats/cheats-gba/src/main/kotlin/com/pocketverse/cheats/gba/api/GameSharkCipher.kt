// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba.api

/** The two seed sets and table pairs of the shared GameShark / Action Replay cipher. */
enum class CipherFamily(internal val tablePrefix: String, internal val initialSeeds: List<UInt>) {
    /** Original GameShark (and Pro Action Replay v1/v2). */
    GAMESHARK_V1("v1", listOf(0x09F4FBBDu, 0x9681884Au, 0x352027E9u, 0xF3DEE5A7u)),

    /** GameShark Advance v3 = Pro Action Replay v3. */
    PAR_V3("v3", listOf(0x7AA9648Fu, 0x7FAE6994u, 0xC0EFAAD5u, 0x42712C57u)),
}

/** One encrypted or decrypted code line: its two 32-bit words. */
data class Block(val op1: UInt, val op2: UInt)

/**
 * The 64-bit block cipher (TEA with 32 rounds) behind encrypted GameShark and Action Replay codes. The seeds start
 * at the family's defaults and are replaced by [reseed] when a `DEADFACE` line is met. Instances hold that state, so
 * use one per cheat.
 */
class GameSharkCipher(private val family: CipherFamily) {
    private val seeds = family.initialSeeds.toTypedArray()
    private val t1 = GameSharkTables.table(family, 1)
    private val t2 = GameSharkTables.table(family, 2)

    val currentSeeds: List<UInt> get() = seeds.toList()

    fun decrypt(block: Block): Block {
        var a = block.op1
        var b = block.op2
        var sum = 0xC6EF3720u
        repeat(32) {
            b -= round(a, seeds[2], seeds[3], sum)
            a -= round(b, seeds[0], seeds[1], sum)
            sum -= DELTA
        }
        return Block(a, b)
    }

    fun encrypt(block: Block): Block {
        var a = block.op1
        var b = block.op2
        var sum = 0u
        repeat(32) {
            sum += DELTA
            a += round(b, seeds[0], seeds[1], sum)
            b += round(a, seeds[2], seeds[3], sum)
        }
        return Block(a, b)
    }

    /** Replaces all four seeds from the low 16 bits of a `DEADFACE` line's second word. */
    fun reseed(params: Int) {
        val s0 = (params shr 8) and 0xFF
        val s1 = params and 0xFF
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                val z = (t1[(s0 + x) and 0xFF] + t2[(s1 + y) and 0xFF]) and 0xFF
                seeds[y] = (seeds[y] shl 8) or z.toUInt()
            }
        }
    }

    private fun round(v: UInt, a: UInt, b: UInt, sum: UInt): UInt = ((v shl 4) + a) xor (v + sum) xor ((v shr 5) + b)

    private companion object {
        const val DELTA = 0x9E3779B9u
    }
}

/** The 256-byte tables, loaded from the MPL-licensed data file next to the code. */
internal object GameSharkTables {
    private val tables: Map<String, IntArray> by lazy {
        val stream = GameSharkTables::class.java.getResourceAsStream("/com/pocketverse/cheats/gba/gameshark-tables.txt")
            ?: error("gameshark-tables.txt missing from the cheats-gba jar")
        stream.bufferedReader().useLines { lines ->
            lines.filter { it.isNotBlank() && !it.startsWith("#") }.associate { line ->
                val (name, hex) = line.split(' ')
                name to IntArray(256) { hex.substring(it * 2, it * 2 + 2).toInt(16) }
            }
        }
    }

    fun table(family: CipherFamily, which: Int): IntArray = tables.getValue("${family.tablePrefix}.t$which")
}
