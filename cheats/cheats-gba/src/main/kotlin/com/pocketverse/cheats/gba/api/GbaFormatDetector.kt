// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba.api

import com.pocketverse.core.model.api.CodeFormat

/** [format] is null when the lines cannot be one cheat; [reason] then says why. */
data class Detection(val format: CodeFormat?, val reason: String? = null, val scores: Map<CodeFormat, Int> = emptyMap())

/**
 * Tells which GBA code family a cheat's canonical lines belong to. The line shape settles raw (`addr:value`) and Code
 * Breaker (12 digits). 16-digit lines are GameShark v1 or Pro Action Replay v3, each plain or encrypted, and only a
 * guess is possible: the lines are scored the way mGBA scores them (plausible address, sensible operands, valid code
 * type) under each of the four readings, and the best total wins, earlier candidates winning ties. mGBA looks at the
 * first line only; [detect] sums the first [maxLines], which is steadier, and treats a line that decrypts to the
 * `DEADFACE` reseed code as near proof of an encrypted family (a chance hit is one in four billion). [detectLikeMgba]
 * is mGBA's rule exactly, kept so the tests can check the scoring against mGBA. The result is a default: the user can
 * always choose the family (`docs/research/CHEAT_FORMATS.md` section 6).
 */
object GbaFormatDetector {
    private val candidates = listOf(
        CodeFormat.GBA_GAMESHARK_V1,
        CodeFormat.GBA_PAR_V3,
        CodeFormat.GBA_GAMESHARK_V1_RAW,
        CodeFormat.GBA_PAR_V3_RAW,
    )
    private val raw = Regex("^[0-9A-Fa-f]{8}:[0-9A-Fa-f]{2}(?:[0-9A-Fa-f]{2}|[0-9A-Fa-f]{6})?$")

    /** mGBA's own decision: the first line only, no extra evidence. */
    fun detectLikeMgba(lines: List<String>): Detection = detect(lines, maxLines = 1, proof = false)

    fun detect(lines: List<String>, maxLines: Int = 3, proof: Boolean = true): Detection {
        if (lines.isEmpty()) return Detection(null, "No code lines")
        val kinds = lines.map { shape(it) }.toSet()
        if (null in kinds) return Detection(null, "A line is not a recognised code")
        if (kinds.size > 1) return Detection(null, "Lines of different code types are mixed")
        return when (kinds.single()) {
            Shape.RAW -> Detection(CodeFormat.GBA_RAW_VBA)
            Shape.TWELVE -> Detection(CodeFormat.GBA_CODEBREAKER)
            else -> {
                val blocks = lines.take(maxLines).map { GbaLines.parse16(it)!! }
                val scores = candidates.associateWith { score(it, blocks, proof) }
                var best = candidates.first()
                for (c in candidates) if (scores.getValue(c) > scores.getValue(best)) best = c
                Detection(best, null, scores)
            }
        }
    }

    private enum class Shape { RAW, TWELVE, SIXTEEN }

    private fun shape(line: String): Shape? = when {
        raw.matches(line.trim()) -> Shape.RAW
        GbaLines.parse12(line) != null -> Shape.TWELVE
        GbaLines.parse16(line) != null -> Shape.SIXTEEN
        else -> null
    }

    private fun score(format: CodeFormat, blocks: List<Block>, proof: Boolean): Int {
        val par = format == CodeFormat.GBA_PAR_V3 || format == CodeFormat.GBA_PAR_V3_RAW
        val encrypted = format == CodeFormat.GBA_GAMESHARK_V1 || format == CodeFormat.GBA_PAR_V3
        val cipher = if (encrypted) GameSharkCipher(if (par) CipherFamily.PAR_V3 else CipherFamily.GAMESHARK_V1) else null
        var total = 0
        for (block in blocks) {
            val (op1, op2) = if (cipher != null) cipher.decrypt(block) else block
            total += if (par) parProbability(op1, op2) else gameSharkProbability(op1, op2)
            if (op1 == 0xDEADFACEu && cipher != null) {
                if (proof && op2 and 0xFFFF0000u == 0u) total += 0x400
                cipher.reseed((op2 and 0xFFFFu).toInt())
            }
        }
        return total
    }

    // ---- scoring, a port of mGBA's GBACheatGameSharkProbability and GBACheatProActionReplayProbability --------------

    internal fun gameSharkProbability(op1: UInt, op2: UInt): Int {
        if (op2 == 0x001DC0DEu) return 0x100
        val address = op1 and 0x0FFFFFFFu
        var p = 0
        when (op1 shr 28) {
            0u -> { p += 0x20; if (op2 and 0xFFFFFF00u != 0u) p -= 0x10; p += addressIsReal(address) }
            1u -> { p += 0x20; if (op2 and 0xFFFF0000u != 0u) p -= 0x10; p += addressIsReal(address) }
            2u -> { p += 0x20; p += addressIsReal(address) }
            6u -> { p += 0x20; if (op2 and 0xCFFF0000u != 0u) p -= 0x10 }
            8u -> p += 0x10
            0xDu -> { p += 0x20; if (op2 and 0xFFCF0000u != 0u) p -= 0x10; p += addressIsReal(address) }
            0xEu -> { p += 0x20; p += addressIsReal(op2); if (op1 and 0x0F000000u != 0u) p -= 0x10 }
            0xFu -> { p += 0x20; if (op2 and 0xFFFF0000u != 0u) p -= 0x10 }
            else -> p -= 0x40
        }
        return p
    }

    internal fun parProbability(op1: UInt, op2: UInt): Int {
        if (op2 == 0x001DC0DEu) return 0x100
        if (op1 == 0xDEADFACEu && op2 and 0xFFFF0000u == 0u) return 0x100
        var p = 0
        if (op1 == 0u) {
            p += 0x40
            when (op2 and 0xFE000000u) {
                0x80000000u, 0x82000000u, 0x84000000u -> p += addressIsReal(parAddress(op2))
                0x18000000u, 0x1A000000u, 0x1C000000u, 0x1E000000u -> Unit
                0x00000000u, 0x08000000u, 0x10000000u, 0x12000000u, 0x14000000u, 0x40000000u, 0x60000000u ->
                    if (op2 and 0x01000000u != 0u) p -= 0x40
                else -> p -= 0x40
            }
            return p
        }
        val width = ((op1 and 0x06000000u) shr 22).toInt()
        val unusedBits = (((1 shl width) - 1).toUInt()).inv()
        if (op1 and 0x38000000u != 0u) {
            p += 0x20
            if (width >= 24) return 0
            if (op2 and unusedBits != 0u) p -= 0x10
        } else {
            p += 0x20
            val base = op1 and 0xC0000000u
            if (base == 0x80000000u && op2 and unusedBits != 0u) p -= 0x10
            if (base != 0xC0000000u) {
                p += addressIsReal(parAddress(op1))
                if (op1 and 0x01000000u != 0u) return 0
            }
        }
        return p
    }

    private fun parAddress(x: UInt): UInt = (x and 0xFFFFFu) or ((x shl 4) and 0x0F000000u)

    private fun addressIsReal(address: UInt): Int {
        val offset = address and 0x00FFFFFFu
        return when ((address shr 24).toInt()) {
            0x0 -> -0x80
            0x2 -> if (offset > 0x40000u) -0x40 else 0x20
            0x3 -> if (offset > 0x8000u) -0x40 else 0x20
            0x4 -> if (offset > 0x400u) -0x80 else 0x10
            0x5, 0x7 -> if (offset > 0x400u) -0x80 else -0x8
            0x6 -> if (offset > 0x18000u) -0x80 else -0x8
            in 0x8..0xD -> -0x8
            0xE, 0xF -> if (offset > 0x10000u) -0x80 else -0x8
            else -> -0xC0
        }
    }
}
