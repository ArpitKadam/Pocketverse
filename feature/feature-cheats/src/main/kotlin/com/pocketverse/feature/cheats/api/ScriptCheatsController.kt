// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.cheats.api

import com.pocketverse.cheats.script.api.ScriptCheat
import com.pocketverse.cheats.script.api.ScriptCheatCheck
import com.pocketverse.cheats.script.api.ScriptCheatFileException
import com.pocketverse.cheats.script.api.ScriptCheatKind
import com.pocketverse.cheats.script.api.ScriptCheatMode
import com.pocketverse.cheats.script.api.ScriptCheatProtocol
import com.pocketverse.cheats.script.api.ScriptCheatResult
import com.pocketverse.cheats.script.api.ScriptCheatStore
import com.pocketverse.cheats.script.api.ScriptEngine
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One line of the list. [problem]: the arguments are not usable. [result]: what the running game said about it. */
data class ScriptCheatRow(val cheat: ScriptCheat, val problem: String?, val result: ScriptCheatResult?)

data class ScriptCheatsState(val rows: List<ScriptCheatRow> = emptyList(), val notes: List<String> = emptyList())

/**
 * One script game's cheat list. After every change the list is saved through [store] and published to the game through
 * [protocol] (`docs/architecture/SCRIPT_CHEATS.md`), so a running game picks it up within about a second. Main thread
 * only. A list that cannot be read is left on disk as it is and changes are refused, as in [CheatsController].
 */
class ScriptCheatsController(
    private val store: ScriptCheatStore,
    private val protocol: ScriptCheatProtocol,
    private val engine: ScriptEngine,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private var cheats: List<ScriptCheat> = emptyList()
    private var notes: List<String> = emptyList()
    private var readable = true

    private val _state = MutableStateFlow(ScriptCheatsState())
    val state: StateFlow<ScriptCheatsState> = _state.asStateFlow()

    /** The kinds this game's engine can run, for the add dialog. */
    val kinds: List<ScriptCheatKind> = ScriptCheatKind.entries.filter { it.engine == engine }

    /** Reads the saved list. Call once when the screen opens. */
    fun load() {
        try {
            val loaded = store.load()
            cheats = loaded.cheats.filter { it.engine == engine }
            notes = loaded.skipped.map { "A damaged cheat was left out: $it" }
        } catch (e: ScriptCheatFileException) {
            readable = false
            notes = listOf("The cheat list could not be read and is left as it is: ${e.message}")
        }
        publishState()
    }

    /** Adds a cheat. Returns why it was refused, or null when it was added. */
    fun add(name: String, kind: ScriptCheatKind, mode: ScriptCheatMode, a: String, b: String): String? {
        val cheat = ScriptCheat(newId(), name.replace('\n', ' ').trim().ifEmpty { kind.wire }, kind, mode, a.trim(), b.trim(), enabled = true)
        ScriptCheatCheck.problem(cheat)?.let { return it }
        return if (change { it + cheat }) null else "The list could not be saved."
    }

    fun setEnabled(id: String, enabled: Boolean) { change { list -> list.map { if (it.id == id) it.copy(enabled = enabled) else it } } }

    fun setMode(id: String, mode: ScriptCheatMode) { change { list -> list.map { if (it.id == id) it.copy(mode = mode) else it } } }

    fun remove(id: String) { change { list -> list.filterNot { it.id == id } } }

    /** Reads what the game reported; call now and then while the screen is open. */
    fun refresh() = publishState()

    private fun change(edit: (List<ScriptCheat>) -> List<ScriptCheat>): Boolean {
        if (!readable) return false
        val next = edit(cheats)
        return try {
            store.save(next)
            cheats = next
            protocol.publish(cheats, engine)
            publishState()
            true
        } catch (e: IOException) {
            notes = listOf("The cheat list could not be saved: ${e.message}")
            publishState()
            false
        }
    }

    private fun publishState() {
        // The game's answer counts only when it has read the revision now in the command file.
        val status = protocol.readStatus()?.takeIf { it.revision == protocol.revision() }
        val rows = cheats.map { c -> ScriptCheatRow(c, ScriptCheatCheck.problem(c), status?.results?.firstOrNull { it.cheatId == c.id }) }
        _state.value = ScriptCheatsState(rows, notes)
    }
}
