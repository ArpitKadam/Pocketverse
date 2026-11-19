// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba.api

import com.pocketverse.cheats.core.api.CoreCode
import com.pocketverse.cheats.core.api.CorePlan
import com.pocketverse.cheats.core.api.CoreSkip
import com.pocketverse.cheats.core.api.DecodeIssue
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.Platform

/**
 * Turns the enabled GBA cheats into what mGBA's libretro `retro_cheat_set` can take (`docs/architecture/CHEAT_ENGINE.md`,
 * "Applying"). That entry point has three limits, and the plan works inside them:
 *
 * - It accepts only 12 and 16 digit lines. Raw `AAAAAAAA:VV` lines are rewritten as plain Code Breaker writes
 *   (`3AAAAAAA 00VV` for a byte, `8AAAAAAA VVVV` for each half word). A raw line in the ROM range is a patch, which
 *   that route cannot do, so its cheat is skipped.
 * - Every cheat goes into one set, and the set reads all its 16 digit lines in the family it detects from the first
 *   one. So one family runs at a time: the first cheat whose own family is what mGBA detects for it sets the
 *   family, and cheats of another family are skipped. A cheat whose family mGBA would not detect (a chosen format
 *   that disagrees with mGBA's first-line guess) is skipped too, since the core would run it wrongly.
 * - A Code Breaker seed line (`9...`) decrypts every Code Breaker line after it in the set. The plain lines go in
 *   first; only one seeding cheat is kept.
 *
 * Cheats that do not decode cleanly are skipped with the decoder's reason.
 */
object GbaCorePlanner {
    private val raw = Regex("^([0-9A-Fa-f]{8}):([0-9A-Fa-f]{2}|[0-9A-Fa-f]{4}|[0-9A-Fa-f]{8})$")
    private const val ROM_START = 0x08000000L
    private const val SRAM_START = 0x0E000000L

    private class Item(val cheat: CheatEntry, val format: CodeFormat, val lines: List<String>)

    fun plan(cheats: List<CheatEntry>): CorePlan {
        val skipped = ArrayList<CoreSkip>()
        fun skip(c: CheatEntry, reason: String) { skipped += CoreSkip(c.id, reason) }

        val plainCb = ArrayList<Item>()
        val cb = ArrayList<Item>()
        val sixteen = ArrayList<Item>()
        for (c in cheats) {
            if (!c.enabled || c.platform != Platform.GBA) continue
            val (format, problem) = resolve(c)
            if (format == null || problem != null) { skip(c, problem ?: "The code type is not recognised."); continue }
            when (format) {
                CodeFormat.GBA_RAW_VBA -> {
                    val lines = c.rawLines.map { rawToCodeBreaker(it) }
                    if (lines.any { it == null }) skip(c, "Writes to the game ROM cannot be applied through the emulator.")
                    else plainCb += Item(c, format, lines.flatMap { it!! })
                }
                CodeFormat.GBA_CODEBREAKER -> cb += Item(c, format, c.rawLines.map(::normalize))
                else -> sixteen += Item(c, format, c.rawLines.map(::normalize))
            }
        }

        val ordered = ArrayList<Item>(plainCb)
        // A seed line decrypts all Code Breaker lines after it, so with one present the rest are taken as encrypted.
        val seeding = cb.filter { it.lines.first().startsWith("9") }
        seeding.drop(1).forEach { skip(it.cheat, "Only one Code Breaker master code can be active.") }
        ordered += seeding.take(1) + cb.filter { it !in seeding }

        val family = sixteen.firstOrNull { GbaFormatDetector.detectLikeMgba(it.lines).format == it.format }?.format
        for (item in sixteen) when {
            family == null -> skip(
                item.cheat,
                "The emulator would read this code as ${GbaFormatDetector.detectLikeMgba(item.lines).format?.name ?: "an unknown type"}, not ${item.format.name}.",
            )
            item.format != family -> skip(item.cheat, "The emulator runs one code type at a time and is using ${family.name}; this code is ${item.format.name}.")
            else -> ordered += item
        }
        return CorePlan(ordered.map { CoreCode(it.cheat.id, it.lines.joinToString("+")) }, skipped)
    }

    /** Why [cheat] cannot be decoded as its chosen (or detected) type, in plain language; null when it decodes cleanly. */
    fun check(cheat: CheatEntry): String? = resolve(cheat).second

    private fun resolve(c: CheatEntry): Pair<CodeFormat?, String?> {
        val format = if (c.format == CodeFormat.AUTO) GbaFormatDetector.detect(c.rawLines).format else c.format
        if (format == null) return null to "The code type is not recognised. Choose it by hand."
        val problem = decode(format, c.rawLines).issues.firstOrNull()
        return format to problem?.let { "Line ${it.line + 1}: ${it.message}" }
    }

    private fun decode(format: CodeFormat, lines: List<String>): GbaDecoded = when (format) {
        CodeFormat.GBA_RAW_VBA -> RawDecoder.decode(lines)
        CodeFormat.GBA_GAMESHARK_V1 -> GameSharkDecoder.decode(lines, encrypted = true)
        CodeFormat.GBA_GAMESHARK_V1_RAW -> GameSharkDecoder.decode(lines, encrypted = false)
        CodeFormat.GBA_PAR_V3 -> ParDecoder.decode(lines, encrypted = true)
        CodeFormat.GBA_PAR_V3_RAW -> ParDecoder.decode(lines, encrypted = false)
        CodeFormat.GBA_CODEBREAKER -> CodeBreakerDecoder.decode(lines, encrypted = true)
        else -> GbaDecoded(emptyList(), issues = listOf(DecodeIssue(0, "Not a GBA code type")))
    }

    /** `AAAAAAAA XXXXXXXX` or `AAAAAAAA XXXX`, upper case, the shape the core's line splitter wants. */
    private fun normalize(line: String): String {
        val s = line.filterNot { it.isWhitespace() }.uppercase()
        return s.substring(0, 8) + " " + s.substring(8)
    }

    private fun rawToCodeBreaker(line: String): List<String>? {
        val m = raw.matchEntire(line.trim()) ?: return null
        val address = m.groupValues[1].toLong(16)
        if (address in ROM_START until SRAM_START) return null
        val digits = m.groupValues[2].uppercase()
        val a = address and 0x0FFFFFFFL
        return when (digits.length) {
            2 -> listOf("%08X 00%s".format(0x30000000L or a, digits))
            4 -> listOf("%08X %s".format(0x80000000L or a, digits))
            else -> listOf(
                "%08X %s".format(0x80000000L or a, digits.substring(4)),
                "%08X %s".format(0x80000000L or ((a + 2) and 0x0FFFFFFFL), digits.substring(0, 4)),
            )
        }
    }
}
