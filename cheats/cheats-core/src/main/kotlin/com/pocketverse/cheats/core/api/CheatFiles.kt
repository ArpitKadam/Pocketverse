// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.core.api

import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CheatOrigin
import com.pocketverse.core.model.api.CheatOriginKind
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.Platform
import java.util.UUID

/** Cheats found in an imported file, and what could not be used. Line numbers in [issues] are 1-based. */
data class ImportResult(val cheats: List<CheatEntry>, val issues: List<TextIssue>)

internal fun newCheatId(): String = UUID.randomUUID().toString()

/** The format an imported cheat starts with: DS is always Action Replay; GBA is decided later by detection. */
internal fun defaultFormat(platform: Platform): CodeFormat = if (platform == Platform.NDS) CodeFormat.NDS_ACTION_REPLAY else CodeFormat.AUTO

internal fun imported(fileName: String, importer: String) = CheatOrigin(CheatOriginKind.IMPORTED, fileName, importer)

/** Pasted or plain-text cheat lists: a title line, then its code lines (what [CheatText] reads). */
object PlainTextCheats {
    fun import(text: String, platform: Platform, fileName: String?, newId: () -> String = ::newCheatId): ImportResult {
        val parsed = CheatText.parse(text, platform)
        val origin = if (fileName == null) CheatOrigin.USER_ENTERED else imported(fileName, "text")
        val cheats = parsed.cheats.mapIndexed { i, c ->
            CheatEntry(newId(), c.name ?: "Cheat ${i + 1}", platform, defaultFormat(platform), c.lines, origin = origin)
        }
        return ImportResult(cheats, parsed.issues)
    }

    /** One block per cheat: the name, its lines, a blank line. [import] reads it back. */
    fun export(cheats: List<CheatEntry>): String = buildString {
        for (c in cheats) {
            appendLine(c.name.replace('\n', ' ').replace('\r', ' ').trim().ifEmpty { "Cheat" })
            c.rawLines.forEach { appendLine(it) }
            appendLine()
        }
    }
}

/**
 * libretro `.cht` files (RetroArch and mGBA): `cheatN_desc`, `cheatN_code` (lines joined with `+`), `cheatN_enable`.
 * Entries that only describe RetroArch's own memory search (`handler = 1`, no code) are skipped with a note.
 */
object LibretroCht {
    private const val MAX_CHEATS = 10_000
    private val entryKey = Regex("^cheat(\\d+)_(.+)$")

    fun import(text: String, platform: Platform, fileName: String, newId: () -> String = ::newCheatId): ImportResult {
        val fields = sortedMapOf<Int, MutableMap<String, String>>()
        val issues = ArrayList<TextIssue>()
        text.removePrefix("﻿").lines().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val eq = line.indexOf('=')
            if (eq < 0) {
                issues += TextIssue(index + 1, "Not a key = value line", false)
                return@forEachIndexed
            }
            val m = entryKey.matchEntire(line.substring(0, eq).trim()) ?: return@forEachIndexed
            val n = m.groupValues[1].toIntOrNull() ?: return@forEachIndexed
            if (n >= MAX_CHEATS) return@forEachIndexed
            fields.getOrPut(n) { HashMap() }[m.groupValues[2]] = unquote(line.substring(eq + 1).trim())
        }
        val cheats = ArrayList<CheatEntry>()
        for ((n, f) in fields) {
            val code = f["code"].orEmpty()
            if (code.isBlank()) {
                issues += TextIssue(0, "Cheat ${n + 1} has no code (a RetroArch memory-search cheat); skipped", false)
                continue
            }
            val parsed = CheatText.parse(code.replace('+', '\n'), platform)
            val lines = parsed.cheats.flatMap { it.lines }
            parsed.issues.forEach { issues += TextIssue(0, "Cheat ${n + 1}: ${it.message}", it.isError) }
            if (lines.isEmpty()) continue
            val name = f["desc"]?.takeIf { it.isNotBlank() } ?: "Cheat ${n + 1}"
            cheats += CheatEntry(newId(), name, platform, defaultFormat(platform), lines, f["enable"] == "true", origin = imported(fileName, "libretro-cht"))
        }
        return ImportResult(cheats, issues)
    }

    fun export(cheats: List<CheatEntry>): String = buildString {
        appendLine("cheats = ${cheats.size}")
        appendLine()
        cheats.forEachIndexed { i, c ->
            appendLine("cheat${i}_desc = \"${c.name.replace('"', '\'').replace('\n', ' ').replace('\r', ' ')}\"")
            appendLine("cheat${i}_code = \"${c.rawLines.joinToString("+")}\"")
            appendLine("cheat${i}_enable = ${c.enabled}")
            appendLine()
        }
    }

    private fun unquote(v: String): String =
        if (v.length >= 2 && v.startsWith('"') && v.endsWith('"')) v.substring(1, v.length - 1) else v
}
