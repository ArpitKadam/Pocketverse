// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.cheats.api

import com.pocketverse.cheats.core.api.CheatFileException
import com.pocketverse.cheats.core.api.CheatStore
import com.pocketverse.cheats.core.api.PlainTextCheats
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CodeFormat
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One line of the list. [problem]: it does not decode. [skipped]: it is on but the emulator cannot run it. */
data class CheatRow(val cheat: CheatEntry, val problem: String?, val skipped: String?)

/** [notes] are messages for the player (a file that could not be read or written, entries that were dropped). */
data class CheatsState(val rows: List<CheatRow> = emptyList(), val notes: List<String> = emptyList())

/** What [CheatsController.add] found: how many cheats were added, and what in the text could not be used. */
data class AddResult(val added: Int, val issues: List<String>)

/**
 * One game's cheat list: loads and saves it through [store], and after every change gives the engine the codes it
 * should run through [onCodes]. Main thread only. A list that could not be read is left alone on disk: changes are
 * refused (and said so in [CheatsState.notes]) rather than overwriting a file this build does not understand.
 */
class CheatsController(
    private val store: CheatStore,
    private val backend: CheatBackend,
    private val onCodes: (List<String>) -> Unit,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private var cheats: List<CheatEntry> = emptyList()
    private var loadNotes: List<String> = emptyList()
    private var writeNote: String? = null
    private var readable = true

    private val _state = MutableStateFlow(CheatsState())
    val state: StateFlow<CheatsState> = _state.asStateFlow()

    /** Reads the saved list and starts applying it. Call once, before the game runs. */
    fun load() {
        try {
            val loaded = store.load()
            cheats = loaded.cheats
            loadNotes = loaded.skipped.map { "A damaged cheat was left out: $it" }
        } catch (e: CheatFileException) {
            readable = false
            loadNotes = listOf("The cheat list could not be read and is left as it is: ${e.message}")
        }
        publish()
    }

    fun setEnabled(id: String, enabled: Boolean) = change { list -> list.map { if (it.id == id) it.copy(enabled = enabled) else it } }

    fun rename(id: String, name: String) {
        val clean = name.replace('\n', ' ').trim()
        if (clean.isNotEmpty()) change { list -> list.map { if (it.id == id) it.copy(name = clean) else it } }
    }

    fun setFormat(id: String, format: CodeFormat) = change { list -> list.map { if (it.id == id) it.copy(format = format) else it } }

    fun remove(id: String) = change { list -> list.filter { it.id != id } }

    /** Adds the cheats in pasted [text] (an optional name line above each code), off by default. */
    fun add(text: String): AddResult {
        if (!readable) return AddResult(0, listOf("The cheat list could not be read, so nothing can be added."))
        val imported = PlainTextCheats.import(text, backend.platform, fileName = null, newId = newId)
        val issues = imported.issues.map { if (it.line > 0) "Line ${it.line}: ${it.message}" else it.message }
        val fresh = imported.cheats.map { c ->
            if (c.format == CodeFormat.AUTO) backend.detect(c.rawLines)?.let { c.copy(format = it) } ?: c else c
        }
        if (fresh.isNotEmpty()) change { it + fresh }
        return AddResult(fresh.size, issues)
    }

    private fun change(edit: (List<CheatEntry>) -> List<CheatEntry>) {
        if (!readable) return
        val next = edit(cheats)
        try {
            store.save(next)
            writeNote = null
        } catch (e: IOException) {
            writeNote = "The cheat list could not be saved: ${e.message}"
        }
        cheats = next
        publish()
    }

    private fun publish() {
        val plan = backend.plan(cheats)
        val skipped = plan.skipped.associate { it.cheatId to it.reason }
        _state.value = CheatsState(
            rows = cheats.map { CheatRow(it, backend.check(it), skipped[it.id]) },
            notes = loadNotes + listOfNotNull(writeNote),
        )
        onCodes(plan.codes.map { it.text })
    }
}
