// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba

import com.pocketverse.cheats.gba.api.CodeBreakerDecoder
import com.pocketverse.cheats.gba.api.GameSharkDecoder
import com.pocketverse.cheats.gba.api.GbaDecoded
import com.pocketverse.cheats.gba.api.GbaExecutor
import com.pocketverse.cheats.gba.api.GbaFormatDetector
import com.pocketverse.cheats.gba.api.GbaMemory
import com.pocketverse.cheats.gba.api.ParDecoder
import com.pocketverse.cheats.gba.api.RawDecoder
import com.pocketverse.core.model.api.CodeFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Runs every scenario in gba-scenarios.txt through our decoders and executor and compares the memory with what
 * mGBA's own cheat engine produced (gba-expected.txt, made by tools/cheats/mgba_cheat_ref.c). Regenerate both files
 * with tools/cheats/gen_gba_scenarios.py and tools/cheats/build_mgba_ref.sh.
 */
class MgbaConformanceTest {
    private class Scenario(val name: String, val format: String, val button: Boolean) {
        val inits = ArrayList<Pair<UInt, ByteArray>>()
        val lines = ArrayList<String>()
        val dumps = ArrayList<Pair<UInt, Int>>()
    }

    private class Expected(
        var added: String = "",
        val dumps: MutableMap<UInt, String> = HashMap(),
        val cipher: MutableList<String> = ArrayList(),
        var detect: Int = 0,
    )

    /** EWRAM and IWRAM with their mirrors; everything else reads as zero and ignores writes. */
    private class FakeGba : GbaMemory {
        private val ewram = ByteArray(0x40000)
        private val iwram = ByteArray(0x8000)

        private fun cell(address: UInt): Pair<ByteArray, Int>? = when (address shr 24) {
            2u -> ewram to (address and 0x3FFFFu).toInt()
            3u -> iwram to (address and 0x7FFFu).toInt()
            else -> null
        }

        fun byte(address: UInt): Int = cell(address)?.let { (a, i) -> a[i].toInt() and 0xFF } ?: 0
        fun put(address: UInt, value: Int) { cell(address)?.let { (a, i) -> a[i] = value.toByte() } }

        override fun read(address: UInt, width: Int): UInt {
            if (address == 0x04000130u) return 0x3FFu // KEYINPUT: no key pressed
            var v = 0u
            for (k in 0 until width) v = v or (byte(address + k.toUInt()).toUInt() shl (8 * k))
            return v
        }

        override fun write(address: UInt, width: Int, value: UInt) {
            for (k in 0 until width) put(address + k.toUInt(), ((value shr (8 * k)) and 0xFFu).toInt())
        }
    }

    private fun resource(name: String) =
        MgbaConformanceTest::class.java.getResourceAsStream("/com/pocketverse/cheats/gba/$name")!!.bufferedReader().readLines()

    private fun scenarios(): List<Scenario> {
        val out = ArrayList<Scenario>()
        var current: Scenario? = null
        var name = ""
        var format = ""
        var button = false
        for (raw in resource("gba-scenarios.txt")) {
            val text = raw.trim()
            val arg = text.substringAfter(' ', "")
            when {
                text.startsWith("scenario ") -> { name = arg; format = ""; button = false; current = null }
                text.startsWith("format ") -> format = arg
                text.startsWith("button ") -> button = arg == "1"
                text.startsWith("init ") || text.startsWith("line ") || text.startsWith("dump ") -> {
                    val s = current ?: Scenario(name, format, button).also { current = it }
                    when (text.substringBefore(' ')) {
                        "init" -> s.inits += arg.substringBefore(' ').toUInt(16) to arg.substringAfter(' ').chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                        "line" -> s.lines += arg
                        "dump" -> s.dumps += arg.substringBefore(' ').toUInt(16) to arg.substringAfter(' ').toInt()
                    }
                }
                text == "end" -> { current?.let { out += it }; current = null }
            }
        }
        return out
    }

    private fun expected(): Map<String, Expected> {
        val map = HashMap<String, Expected>()
        for (text in resource("gba-expected.txt")) {
            val parts = text.split(' ')
            val e = map.getOrPut(parts[0]) { Expected() }
            when (parts[1]) {
                "add" -> e.added = parts.getOrElse(2) { "" }
                "dump" -> e.dumps[parts[2].toUInt(16)] = parts[3]
                "cipher" -> e.cipher += "${parts[2]} ${parts[3]}"
                "detect" -> e.detect = parts[2].toInt()
            }
        }
        return map
    }

    private fun decode(s: Scenario, cipherLines: List<String> = emptyList()): GbaDecoded = when (s.format) {
        "cb" -> CodeBreakerDecoder.decode(s.lines)
        "cbenc" -> CodeBreakerDecoder.decode(cipherLines)
        "gs1raw" -> GameSharkDecoder.decode(s.lines, encrypted = false)
        "gs1" -> GameSharkDecoder.decode(s.lines, encrypted = true)
        "par3raw" -> ParDecoder.decode(s.lines, encrypted = false)
        "par3" -> ParDecoder.decode(s.lines, encrypted = true)
        "vba" -> RawDecoder.decode(s.lines)
        else -> error("format ${s.format}")
    }

    @Test
    fun `decoders and executor reproduce mGBA on every scenario`() {
        val expected = expected()
        val all = scenarios()
        assertTrue(all.size > 600, "scenarios loaded: ${all.size}")
        val failures = ArrayList<String>()
        var compared = 0
        var rejected = 0
        var strict = 0
        val coverage = sortedMapOf<String, java.util.SortedMap<String, Int>>()
        for (s in all.filter { it.format != "auto" }) {
            val want = expected.getValue(s.name)
            val decoded = decode(s, want.cipher)
            if (s.format == "cbenc" && decoded.ok) {
                // Independent of mGBA: the ciphertext must decode to what the plain lines mean.
                val plain = CodeBreakerDecoder.decode(s.lines, encrypted = false)
                if (plain.ops != decoded.ops) failures += "${s.name}: ciphertext decodes differently from the plain lines"
            }
            val firstRejected = want.added.indexOf('0')
            if (firstRejected >= 0) {
                rejected++
                if (decoded.ok) failures += "${s.name}: mGBA rejected line $firstRejected, we accepted"
                else if (decoded.issues.minOf { it.line } != firstRejected) failures += "${s.name}: first rejected line ${decoded.issues.minOf { it.line }} vs mGBA $firstRejected"
                continue
            }
            if (!decoded.ok) {
                strict++
                if (decoded.issues.any { !it.strict }) failures += "${s.name}: we rejected ${decoded.issues.first()} but mGBA accepted"
                continue
            }
            val memory = FakeGba()
            s.inits.forEach { (address, bytes) -> bytes.forEachIndexed { i, b -> memory.put(address + i.toUInt(), b.toInt()) } }
            GbaExecutor.run(decoded, memory, s.button)
            decoded.ops.forEach { coverage.getOrPut(s.format) { sortedMapOf() }.merge(it::class.simpleName!!, 1, Int::plus) }
            for ((address, length) in s.dumps) {
                val got = (0 until length).joinToString("") { "%02X".format(memory.byte(address + it.toUInt())) }
                if (got != want.dumps.getValue(address)) {
                    failures += "${s.name}: memory at ${address.toString(16)} differs"
                    if (failures.size <= 3) {
                        val w = want.dumps.getValue(address)
                        val at = got.indices.filter { it % 2 == 0 && got.substring(it, it + 2) != w.substring(it, it + 2) }.map { "+" + (it / 2).toString(16) + " got " + got.substring(it, it + 2) + " want " + w.substring(it, it + 2) }
                        println("DEBUG ${s.name} button=${s.button} lines=${s.lines} ops=${decoded.ops} diff=$at")
                    }
                }
            }
            compared++
        }
        println("scenarios=${all.size} compared=$compared rejectedByBoth=$rejected strictRefusals=$strict")
        println("coverage $coverage")
        assertEquals(emptyList<String>(), failures.take(15))
        assertTrue(compared > 150 && rejected > 20 && strict >= 2)
    }

    private val versions = mapOf(1 to CodeFormat.GBA_GAMESHARK_V1, 2 to CodeFormat.GBA_GAMESHARK_V1_RAW, 3 to CodeFormat.GBA_PAR_V3, 4 to CodeFormat.GBA_PAR_V3_RAW)

    @Test
    fun `format detection on the first line picks what mGBA picks`() {
        val expected = expected()
        val auto = scenarios().filter { it.format == "auto" }
        assertTrue(auto.size >= 150)
        val wrong = auto.filter { GbaFormatDetector.detectLikeMgba(it.lines).format != versions.getValue(expected.getValue(it.name).detect) }
        assertEquals(emptyList<String>(), wrong.map { it.name }.take(10))
    }

    @Test
    fun `format detection over three lines finds the family the codes were written in`() {
        val truth = mapOf("gs1raw" to CodeFormat.GBA_GAMESHARK_V1_RAW, "par3raw" to CodeFormat.GBA_PAR_V3_RAW, "gs1" to CodeFormat.GBA_GAMESHARK_V1, "par3" to CodeFormat.GBA_PAR_V3)
        val cases = scenarios().filter { it.format == "auto" && !it.name.startsWith("auto-noise") }
        fun rate(maxLines: Int) = cases.count { GbaFormatDetector.detect(it.lines, maxLines, proof = maxLines > 1).format == truth.getValue(it.name.split('-')[1]) }.toDouble() / cases.size
        println("detection accuracy: first line ${rate(1)}, three lines ${rate(3)} over ${cases.size} cheats")
        assertTrue(rate(3) >= rate(1), "summing lines must not do worse than the first line")
        assertTrue(rate(3) > 0.85, "accuracy ${rate(3)}")
    }

    @Test
    fun `scenarios marked dev are refused by us on purpose`() {
        for (s in scenarios().filter { it.name.startsWith("dev-") }) {
            val decoded = decode(s)
            assertTrue(!decoded.ok && decoded.issues.all { it.strict }, s.name)
        }
    }
}
