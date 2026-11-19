// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds

import com.pocketverse.cheats.nds.api.ArDecoder
import com.pocketverse.cheats.nds.api.ArExecutor
import com.pocketverse.cheats.nds.api.NdsMemory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Runs every scenario in nds-scenarios.txt through our decoder and executor and compares main RAM with what the
 * libretro melonDS core's own AREngine produced (nds-expected.txt, made by tools/cheats/melonds_ar_ref.cpp).
 * Regenerate both with tools/cheats/gen_nds_scenarios.py and tools/cheats/build_melonds_ar_ref.sh.
 */
class MelonDsConformanceTest {
    private class Scenario(val name: String) {
        val inits = ArrayList<Pair<UInt, ByteArray>>()
        val lines = ArrayList<String>()
        val dumps = ArrayList<Pair<UInt, Int>>()
    }

    /** 4 MiB of main RAM at 0x02000000, mirrored; everything else reads zero and ignores writes. */
    private class FakeNds : NdsMemory {
        val ram = ByteArray(0x400000)
        private fun index(a: UInt): Int = if (a shr 24 == 2u) (a and 0x3FFFFFu).toInt() else -1
        override fun read8(address: UInt): UInt = index(address).let { if (it < 0) 0u else (ram[it].toInt() and 0xFF).toUInt() }
        override fun read16(address: UInt): UInt = read8(address) or (read8(address + 1u) shl 8)
        override fun read32(address: UInt): UInt = read16(address) or (read16(address + 2u) shl 16)
        override fun write8(address: UInt, value: UInt) { index(address).let { if (it >= 0) ram[it] = value.toByte() } }
        override fun write16(address: UInt, value: UInt) { write8(address, value); write8(address + 1u, value shr 8) }
        override fun write32(address: UInt, value: UInt) { write16(address, value); write16(address + 2u, value shr 16) }
    }

    private fun resource(name: String) =
        MelonDsConformanceTest::class.java.getResourceAsStream("/com/pocketverse/cheats/nds/$name")!!.bufferedReader().readLines()

    private fun scenarios(): List<Scenario> {
        val out = ArrayList<Scenario>()
        var s: Scenario? = null
        for (raw in resource("nds-scenarios.txt")) {
            val arg = raw.substringAfter(' ', "")
            when (raw.substringBefore(' ')) {
                "scenario" -> s = Scenario(arg)
                "init" -> s!!.inits += arg.substringBefore(' ').toUInt(16) to arg.substringAfter(' ').chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                "line" -> s!!.lines += arg
                "dump" -> s!!.dumps += arg.substringBefore(' ').toUInt(16) to arg.substringAfter(' ').toInt()
                "end" -> out += s!!
            }
        }
        return out
    }

    @Test
    fun `decoder and executor reproduce the melonDS core on every scenario`() {
        val expected = resource("nds-expected.txt").associate { text ->
            val p = text.split(' ')
            (p[0] + " " + p[2]) to p[3]
        }
        val all = scenarios()
        assertTrue(all.size > 400, "scenarios loaded: ${all.size}")
        val failures = ArrayList<String>()
        var withWarnings = 0
        val coverage = java.util.TreeMap<String, Int>()
        for (s in all) {
            val decoded = ArDecoder.decode(s.lines)
            if (!decoded.ok) {
                failures += "${s.name}: refused ${decoded.issues.first()}"
                continue
            }
            if (decoded.warnings.isNotEmpty()) withWarnings++
            val memory = FakeNds()
            s.inits.forEach { (address, bytes) -> bytes.forEachIndexed { i, b -> memory.write8(address + i.toUInt(), b.toUInt() and 0xFFu) } }
            ArExecutor.run(decoded.ops, memory)
            decoded.ops.forEach { coverage.merge(it::class.simpleName!!, 1, Int::plus) }
            for ((address, length) in s.dumps) {
                val got = (0 until length).joinToString("") { "%02X".format(memory.read8(address + it.toUInt()).toInt()) }
                if (got != expected.getValue(s.name + " " + "%08X".format(address.toLong()))) failures += "${s.name}: memory differs"
            }
        }
        println("scenarios=${all.size} stoppedAtUnsupported=$withWarnings")
        println("coverage " + coverage.toSortedMap())
        assertEquals(emptyList<String>(), failures.take(15))
        assertTrue(withWarnings in 1 until all.size)
    }
}
