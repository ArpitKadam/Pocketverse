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
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.feature.cheats.R

object CheatsTags {
    const val ADD = "cheats_add"
    const val CLOSE = "cheats_close"
    const val ADD_TEXT = "cheats_add_text"
    const val ADD_CONFIRM = "cheats_add_confirm"
    const val ADD_ISSUES = "cheats_add_issues"
    const val EMPTY = "cheats_empty"
    const val NOTES = "cheats_notes"

    fun toggle(id: String) = "cheats_toggle_$id"
    fun delete(id: String) = "cheats_delete_$id"
    fun status(id: String) = "cheats_status_$id"
    fun type(id: String) = "cheats_type_$id"
}

private val Ink = Color.White
private val Dim = Color.LightGray
private val Bad = Color(0xFFFF8A80)
private val Warn = Color(0xFFFFD180)

/** Text buttons on the dark screen: the default purple is too dim on it (seen on the device). */
private val Link @Composable get() = ButtonDefaults.textButtonColors(contentColor = Color(0xFFD0BCFF))

/** One game's cheat list: toggle, add by pasting, delete, choose the code type, see what does not decode. */
@Composable
fun CheatsScreen(controller: CheatsController, backend: CheatBackend, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val state by controller.state.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(Color(0xFF303030))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.cheats_title), color = Ink, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { adding = true }, colors = Link, modifier = Modifier.testTag(CheatsTags.ADD)) { Text(stringResource(R.string.cheats_add)) }
            TextButton(onClick = onClose, colors = Link, modifier = Modifier.testTag(CheatsTags.CLOSE)) { Text(stringResource(R.string.cheats_close)) }
        }
        state.notes.forEach { Text(it, color = Warn, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp).testTag(CheatsTags.NOTES)) }
        if (state.rows.isEmpty()) {
            Text(stringResource(R.string.cheats_empty), color = Dim, modifier = Modifier.padding(16.dp).testTag(CheatsTags.EMPTY))
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            val groups = state.rows.groupBy { it.cheat.folder }
            for ((folder, rows) in groups) {
                if (folder != null) item(key = "folder:$folder") {
                    Text(folder, color = Dim, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp))
                }
                items(rows, key = { it.cheat.id }) { row -> CheatRowView(row, backend, controller) }
            }
        }
    }
    if (adding) AddDialog(controller, onDone = { adding = false })
}

@Composable
private fun CheatRowView(row: CheatRow, backend: CheatBackend, controller: CheatsController) {
    val c = row.cheat
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = c.enabled, onCheckedChange = { controller.setEnabled(c.id, it) }, modifier = Modifier.testTag(CheatsTags.toggle(c.id)))
        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(c.name, color = Ink)
            val type = stringResource(R.string.cheats_type, formatLabel(c.format))
            if (backend.formats.isEmpty()) {
                Text(type, color = Dim, style = MaterialTheme.typography.bodySmall)
            } else {
                TypePicker(type, menu, { menu = it }, backend.formats, c.format) { controller.setFormat(c.id, it) }
            }
            val (text, color) = when {
                row.problem != null -> stringResource(R.string.cheats_problem, row.problem) to Bad
                row.skipped != null -> stringResource(R.string.cheats_skipped, row.skipped) to Warn
                else -> (stringResource(R.string.cheats_lines, c.rawLines.size) + ", " + stringResource(R.string.cheats_ok)) to Dim
            }
            Text(text, color = color, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag(CheatsTags.status(c.id)))
        }
        TextButton(onClick = { controller.remove(c.id) }, modifier = Modifier.testTag(CheatsTags.delete(c.id))) { Text("✕", color = Ink) }
    }
}

/** The code type, as a button that opens the list of types to choose from. */
@Composable
private fun TypePicker(label: String, open: Boolean, setOpen: (Boolean) -> Unit, formats: List<CodeFormat>, current: CodeFormat, pick: (CodeFormat) -> Unit) {
    androidx.compose.foundation.layout.Box {
        TextButton(onClick = { setOpen(true) }, modifier = Modifier.padding(0.dp)) {
            Text(label, color = Dim, style = MaterialTheme.typography.bodySmall)
        }
        DropdownMenu(expanded = open, onDismissRequest = { setOpen(false) }) {
            for (f in formats) {
                DropdownMenuItem(text = { Text(formatLabel(f)) }, onClick = { pick(f); setOpen(false) }, enabled = f != current)
            }
        }
    }
}

@Composable
private fun AddDialog(controller: CheatsController, onDone: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var issues by remember { mutableStateOf<List<String>>(emptyList()) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.cheats_add_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.cheats_add_hint)) },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag(CheatsTags.ADD_TEXT),
                )
                issues.forEach { Text(it, color = Bad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag(CheatsTags.ADD_ISSUES)) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val result = controller.add(text)
                    // Stay open when nothing was added or something was refused, so the player can fix the text.
                    if (result.added > 0 && result.issues.isEmpty()) onDone() else issues = result.issues
                    if (result.added > 0) text = ""
                },
                modifier = Modifier.testTag(CheatsTags.ADD_CONFIRM),
            ) { Text(stringResource(R.string.cheats_add_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.cheats_add_cancel)) } },
    )
}

@Composable
private fun formatLabel(f: CodeFormat): String = stringResource(
    when (f) {
        CodeFormat.AUTO -> R.string.cheats_format_auto
        CodeFormat.GBA_RAW_VBA -> R.string.cheats_format_gba_raw
        CodeFormat.GBA_GAMESHARK_V1 -> R.string.cheats_format_gba_gameshark_v1
        CodeFormat.GBA_GAMESHARK_V1_RAW -> R.string.cheats_format_gba_gameshark_v1_raw
        CodeFormat.GBA_PAR_V3 -> R.string.cheats_format_gba_par_v3
        CodeFormat.GBA_PAR_V3_RAW -> R.string.cheats_format_gba_par_v3_raw
        CodeFormat.GBA_CODEBREAKER -> R.string.cheats_format_gba_codebreaker
        CodeFormat.NDS_ACTION_REPLAY -> R.string.cheats_format_nds_action_replay
    },
)
