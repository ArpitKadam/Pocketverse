// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.core.api

import com.pocketverse.core.model.api.Platform

/** One cheat found in pasted text. [name] is null for code lines that came before any title. */
data class ParsedCheat(val name: String?, val lines: List<String>)

/** A problem on input line [line] (1-based). Errors drop the line; warnings keep it. */
data class TextIssue(val line: Int, val message: String, val isError: Boolean)

data class ParsedText(val cheats: List<ParsedCheat>, val issues: List<TextIssue>)

/**
 * Turns pasted cheat text into named cheats made of canonical code lines. This only recognises the *shape* of a
 * line; which code family a 16-digit GBA line belongs to, and what it does, is decided by the decoders.
 *
 * Canonical lines: upper case hex; `AAAAAAAA BBBBBBBB` (16 digits), `AAAAAAAA BBBB` (12 digits, Code Breaker) or
 * `AAAAAAAA:VV` / `:VVVV` / `:VVVVVVVV` (GBA raw). Rules follow `docs/research/CHEAT_FORMATS.md` section 6.
 */
object CheatText {
    private val vbaLine = Regex("^([0-9A-Fa-f]{8}):([0-9A-Fa-f]{2}|[0-9A-Fa-f]{4}|[0-9A-Fa-f]{8})$")

    fun parse(text: String, platform: Platform): ParsedText {
        require(platform.isCartridge) { "Cartridge cheats only" }
        val cheats = ArrayList<ParsedCheat>()
        val issues = ArrayList<TextIssue>()
        var name: String? = null
        var lines = ArrayList<String>()
        var open = false

        fun close() {
            if (lines.isNotEmpty()) cheats += ParsedCheat(name, lines)
            lines = ArrayList()
        }

        text.removePrefix("﻿").lines().forEachIndexed { index, raw ->
            val number = index + 1
            val line = raw.trim()
            if (line.isEmpty()) return@forEachIndexed
            val classified = classifyLine(line, platform)
            when (classified) {
                is Classified.Code -> {
                    lines += classified.lines
                    classified.warnings.forEach { issues += TextIssue(number, it, false) }
                    open = true
                }
                is Classified.Bad -> issues += TextIssue(number, classified.reason, true)
                Classified.Title -> {
                    if (open && lines.isEmpty() && name != null) issues += TextIssue(number - 1, "No code lines under \"$name\"", false)
                    close()
                    name = line.removePrefix("#").trim().ifEmpty { null }
                    open = true
                }
            }
        }
        if (open && lines.isEmpty() && name != null) issues += TextIssue(text.lines().size, "No code lines under \"$name\"", false)
        close()
        return ParsedText(cheats, issues)
    }

    private sealed interface Classified {
        data class Code(val lines: List<String>, val warnings: List<String> = emptyList()) : Classified
        data class Bad(val reason: String) : Classified
        data object Title : Classified
    }

    /** Handles `+` joins (only when every piece is code) and a trailing `; description`. */
    private fun classifyLine(line: String, platform: Platform): Classified {
        if ('+' in line) {
            val parts = line.split('+').map { it.trim() }.filter { it.isNotEmpty() }
            val results = parts.map { classifyCode(stripComment(it), platform) }
            if (parts.size > 1 && results.none { it === Classified.Title }) return merge(results)
        }
        return classifyCode(stripComment(line), platform)
    }

    private fun merge(results: List<Classified>): Classified {
        results.filterIsInstance<Classified.Bad>().firstOrNull()?.let { return it }
        val codes = results.filterIsInstance<Classified.Code>()
        return Classified.Code(codes.flatMap { it.lines }, codes.flatMap { it.warnings })
    }

    /** `CODE ; note` keeps CODE only when the left side is a code line; otherwise the whole text is a title. */
    private fun stripComment(piece: String): String {
        val cut = piece.indexOf(';')
        return if (cut < 0) piece else piece.substring(0, cut).trim().ifEmpty { piece }
    }

    private fun classifyCode(text: String, platform: Platform): Classified {
        vbaLine.matchEntire(text)?.let {
            if (platform != Platform.GBA) return Classified.Bad("Raw \"address:value\" codes are for GBA games, not DS games")
            return Classified.Code(listOf("${it.groupValues[1]}:${it.groupValues[2]}".uppercase()))
        }
        val compact = text.filterNot { it.isWhitespace() || it == ',' }
        var digits = compact
        var warnings = emptyList<String>()
        if (!digits.all(::isHex)) {
            val fixed = digits.replace('O', '0').replace('o', '0')
            if (fixed == digits || !fixed.all(::isHex)) return Classified.Title
            digits = fixed
            warnings = listOf("The letter O was read as the digit 0")
        }
        val n = digits.length
        val hasDigit = digits.any { it in '0'..'9' }
        return when {
            n == 16 -> Classified.Code(listOf(pair(digits)), warnings)
            n == 12 -> when (platform) {
                Platform.GBA -> Classified.Code(listOf("${digits.substring(0, 8)} ${digits.substring(8)}".uppercase()), warnings)
                else -> Classified.Bad("12-digit codes are Code Breaker (GBA); DS games take 16-digit Action Replay lines")
            }
            n > 16 && n % 16 == 0 -> when (platform) {
                Platform.NDS -> Classified.Code(digits.chunked(16).map(::pair), warnings)
                else -> Classified.Bad("Put one code per line ($n digits found)")
            }
            n >= 8 && hasDigit -> Classified.Bad("Codes have 12 or 16 hex digits per line; this line has $n")
            else -> Classified.Title
        }
    }

    private fun pair(sixteen: String): String = "${sixteen.substring(0, 8)} ${sixteen.substring(8)}".uppercase()

    private fun isHex(c: Char) = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
}
