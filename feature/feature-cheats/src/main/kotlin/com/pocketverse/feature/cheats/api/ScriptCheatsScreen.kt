// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.cheats.api

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketverse.cheats.script.api.ScriptCheatKind
import com.pocketverse.cheats.script.api.ScriptCheatMode
import com.pocketverse.feature.cheats.R
import kotlinx.coroutines.delay

object ScriptCheatsTags {
    const val ADD = "script_cheats_add"
    const val CLOSE = "script_cheats_close"
    const val EMPTY = "script_cheats_empty"
    const val NAME = "script_cheats_name"
    const val A = "script_cheats_a"
    const val B = "script_cheats_b"
    const val KIND = "script_cheats_kind"
    const val FREEZE = "script_cheats_freeze"
    const val CONFIRM = "script_cheats_confirm"
    const val ERROR = "script_cheats_error"

    fun toggle(id: String) = "script_cheats_toggle_$id"
    fun delete(id: String) = "script_cheats_delete_$id"
    fun status(id: String) = "script_cheats_status_$id"
}

private val Ink = Color.White
private val Dim = Color.LightGray
private val Bad = Color(0xFFFF8A80)
private val Warn = Color(0xFFFFD180)
private val Link @Composable get() = ButtonDefaults.textButtonColors(contentColor = Color(0xFFD0BCFF))

/**
 * A script game's cheats: switch each on or off, add a cheat of a kind the engine supports ("once" or "keep applying"),
 * delete, and see what the running game said about each one. Changes reach a running game within about a second.
 */
@Composable
fun ScriptCheatsScreen(controller: ScriptCheatsController, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val state by controller.state.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    // The game answers after its next poll, so the list is read again now and then.
    LaunchedEffect(controller) { while (true) { delay(1500); controller.refresh() } }
    Column(modifier.fillMaxSize().background(Color(0xFF303030))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.cheats_title), color = Ink, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { adding = true }, colors = Link, modifier = Modifier.testTag(ScriptCheatsTags.ADD)) { Text(stringResource(R.string.cheats_add)) }
            TextButton(onClick = onClose, colors = Link, modifier = Modifier.testTag(ScriptCheatsTags.CLOSE)) { Text(stringResource(R.string.cheats_close)) }
        }
        state.notes.forEach { Text(it, color = Warn, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) }
        if (state.rows.isEmpty()) {
            Text(stringResource(R.string.script_cheats_empty), color = Dim, modifier = Modifier.padding(16.dp).testTag(ScriptCheatsTags.EMPTY))
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(state.rows, key = { it.cheat.id }) { row -> RowView(row, controller) }
        }
    }
    if (adding) AddDialog(controller) { adding = false }
}

@Composable
private fun RowView(row: ScriptCheatRow, controller: ScriptCheatsController) {
    val c = row.cheat
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = c.enabled, onCheckedChange = { controller.setEnabled(c.id, it) }, modifier = Modifier.testTag(ScriptCheatsTags.toggle(c.id)))
        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(c.name, color = Ink)
            val mode = stringResource(if (c.mode == ScriptCheatMode.FREEZE) R.string.script_mode_freeze else R.string.script_mode_once)
            Text(kindLabel(c.kind) + " · " + mode, color = Dim, style = MaterialTheme.typography.bodySmall)
            val result = row.result
            val (text, color) = when {
                row.problem != null -> stringResource(R.string.cheats_problem, row.problem) to Bad
                !c.enabled -> stringResource(R.string.script_status_off) to Dim
                result == null -> stringResource(R.string.script_status_waiting_game) to Dim
                result.state == "ok" -> stringResource(R.string.script_status_ok) to Dim
                result.state == "wait" -> stringResource(R.string.script_status_wait, result.message) to Warn
                else -> stringResource(R.string.script_status_error, result.message) to Bad
            }
            Text(text, color = color, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag(ScriptCheatsTags.status(c.id)))
        }
        TextButton(onClick = { controller.remove(c.id) }, modifier = Modifier.testTag(ScriptCheatsTags.delete(c.id))) { Text("✕", color = Ink) }
    }
}

@Composable
private fun AddDialog(controller: ScriptCheatsController, onDone: () -> Unit) {
    var kind by remember { mutableStateOf(controller.kinds.first()) }
    var kindMenu by remember { mutableStateOf(false) }
    var freeze by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val labelA = argLabelA(kind)
    val labelB = argLabelB(kind)
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.script_add_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.script_field_name)) }, singleLine = true, modifier = Modifier.testTag(ScriptCheatsTags.NAME))
                KindPicker(kindMenu, { kindMenu = it }, kind, controller.kinds) { kind = it; a = ""; b = "" }
                if (labelA != null) OutlinedTextField(a, { a = it }, label = { Text(labelA) }, modifier = Modifier.testTag(ScriptCheatsTags.A))
                if (labelB != null) OutlinedTextField(b, { b = it }, label = { Text(labelB) }, singleLine = true, modifier = Modifier.testTag(ScriptCheatsTags.B))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = freeze, onCheckedChange = { freeze = it }, modifier = Modifier.testTag(ScriptCheatsTags.FREEZE))
                    Text(stringResource(R.string.script_field_freeze), modifier = Modifier.padding(start = 12.dp))
                }
                error?.let { Text(it, color = Bad, modifier = Modifier.testTag(ScriptCheatsTags.ERROR)) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val problem = controller.add(name, kind, if (freeze) ScriptCheatMode.FREEZE else ScriptCheatMode.ONCE, a, b)
                    if (problem == null) onDone() else error = problem
                },
                modifier = Modifier.testTag(ScriptCheatsTags.CONFIRM),
            ) { Text(stringResource(R.string.cheats_add_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.cheats_add_cancel)) } },
    )
}

/** The kind, as a button that opens the list of kinds. */
@Composable
private fun KindPicker(open: Boolean, setOpen: (Boolean) -> Unit, current: ScriptCheatKind, kinds: List<ScriptCheatKind>, pick: (ScriptCheatKind) -> Unit) {
    androidx.compose.foundation.layout.Box {
        TextButton(onClick = { setOpen(true) }, modifier = Modifier.testTag(ScriptCheatsTags.KIND)) { Text(kindLabel(current)) }
        DropdownMenu(expanded = open, onDismissRequest = { setOpen(false) }) {
            kinds.forEach { k -> DropdownMenuItem(text = { Text(kindLabel(k)) }, onClick = { setOpen(false); pick(k) }) }
        }
    }
}

@Composable
private fun kindLabel(kind: ScriptCheatKind): String = stringResource(
    when (kind) {
        ScriptCheatKind.SWITCH -> R.string.script_kind_switch
        ScriptCheatKind.VARIABLE -> R.string.script_kind_variable
        ScriptCheatKind.GOLD -> R.string.script_kind_gold
        ScriptCheatKind.ITEM -> R.string.script_kind_item
        ScriptCheatKind.HEAL -> R.string.script_kind_heal
        ScriptCheatKind.RUBY -> R.string.script_kind_ruby
        ScriptCheatKind.SET -> R.string.script_kind_set
        ScriptCheatKind.PYTHON -> R.string.script_kind_python
    },
)

@Composable
private fun argLabelA(kind: ScriptCheatKind): String? = when (kind) {
    ScriptCheatKind.SWITCH -> stringResource(R.string.script_a_switch)
    ScriptCheatKind.VARIABLE -> stringResource(R.string.script_a_variable)
    ScriptCheatKind.GOLD -> stringResource(R.string.script_a_gold)
    ScriptCheatKind.ITEM -> stringResource(R.string.script_a_item)
    ScriptCheatKind.HEAL -> null
    ScriptCheatKind.RUBY -> stringResource(R.string.script_a_ruby)
    ScriptCheatKind.SET -> stringResource(R.string.script_a_set)
    ScriptCheatKind.PYTHON -> stringResource(R.string.script_a_python)
}

@Composable
private fun argLabelB(kind: ScriptCheatKind): String? = when (kind) {
    ScriptCheatKind.SWITCH -> stringResource(R.string.script_b_switch)
    ScriptCheatKind.VARIABLE -> stringResource(R.string.script_b_value)
    ScriptCheatKind.ITEM -> stringResource(R.string.script_b_count)
    ScriptCheatKind.SET -> stringResource(R.string.script_b_literal)
    else -> null
}
