// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds.api

import com.pocketverse.cheats.core.api.ImportResult
import com.pocketverse.cheats.core.api.TextIssue
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CheatOrigin
import com.pocketverse.core.model.api.CheatOriginKind
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.Platform
import java.util.UUID

/**
 * melonDS cheat files (`<rom>.mch`): `ROOT`, `CAT <0|1> <name>`, `CODE <0|1> <name>`, `DESC <text>` and code lines
 * of two hex words (`docs/research/CHEAT_FORMATS.md` section 3.7). A category becomes the cheat's folder; its
 * "only one code" flag is not kept. Unlike melonDS, which gives up at the first bad line, a bad line is skipped and
 * reported.
 */
object MchFile {
    private val cat = Regex("^CAT\\s+([01])\\s+(.*)$", RegexOption.IGNORE_CASE)
    private val catPlain = Regex("^CAT\\s+(.*)$", RegexOption.IGNORE_CASE)
    private val code = Regex("^CODE\\s+([01])\\s+(.*)$", RegexOption.IGNORE_CASE)
    private val data = Regex("^([0-9A-Fa-f]{8})\\s+([0-9A-Fa-f]{8})$")

    private class Pending(val name: String, val enabled: Boolean, val folder: String?, var notes: String = "") {
        val lines = ArrayList<String>()
    }

    fun import(text: String, fileName: String, newId: () -> String = { UUID.randomUUID().toString() }): ImportResult {
        val cheats = ArrayList<CheatEntry>()
        val issues = ArrayList<TextIssue>()
        var folder: String? = null
        var current: Pending? = null

        fun finish() {
            val c = current ?: return
            current = null
            if (c.lines.isEmpty()) {
                issues += TextIssue(0, "Code \"${c.name}\" has no code lines; skipped", false)
            } else {
                cheats += CheatEntry(
                    newId(), c.name, Platform.NDS, CodeFormat.NDS_ACTION_REPLAY, c.lines, c.enabled, c.notes,
                    CheatOrigin(CheatOriginKind.IMPORTED, fileName, "melonds-mch"), c.folder,
                )
            }
        }

        text.removePrefix("﻿").lines().forEachIndexed { index, raw ->
            val line = raw.trim()
            val number = index + 1
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val word = line.substringBefore(' ').uppercase()
            when {
                word == "ROOT" -> { finish(); folder = null }
                word == "CAT" -> {
                    finish()
                    folder = (cat.matchEntire(line)?.groupValues?.get(2) ?: catPlain.matchEntire(line)?.groupValues?.get(1))?.trim()?.ifEmpty { null }
                }
                word == "CODE" -> {
                    finish()
                    val m = code.matchEntire(line)
                    if (m == null) issues += TextIssue(number, "Expected CODE 0|1 name", true)
                    else current = Pending(m.groupValues[2].trim().ifEmpty { "Cheat" }, m.groupValues[1] == "1", folder)
                }
                word == "DESC" -> current?.notes = line.substring(4).trim()
                data.matches(line) -> {
                    val c = current
                    if (c == null) issues += TextIssue(number, "Code line outside a CODE block", true)
                    else c.lines += line.replace(Regex("\\s+"), " ").uppercase()
                }
                else -> issues += TextIssue(number, "Not understood: ${line.take(40)}", true)
            }
        }
        finish()
        return ImportResult(cheats, issues)
    }

    /** Writes melonDS's own grammar: top-level codes first (`ROOT`), then each folder as a category. */
    fun export(cheats: List<CheatEntry>): String = buildString {
        fun write(c: CheatEntry) {
            appendLine("CODE ${if (c.enabled) 1 else 0} ${one(c.name).ifEmpty { "Cheat" }}")
            if (c.notes.isNotBlank()) appendLine("DESC ${one(c.notes)}")
            c.rawLines.forEach { appendLine(it.uppercase()) }
            appendLine()
        }
        val root = cheats.filter { it.folder == null }
        if (root.isNotEmpty()) {
            appendLine("ROOT")
            root.forEach(::write)
        }
        cheats.mapNotNull { it.folder }.distinct().forEach { name ->
            appendLine("CAT 0 ${one(name)}")
            cheats.filter { it.folder == name }.forEach(::write)
        }
    }

    private fun one(s: String) = s.replace('\n', ' ').replace('\r', ' ').trim()
}
