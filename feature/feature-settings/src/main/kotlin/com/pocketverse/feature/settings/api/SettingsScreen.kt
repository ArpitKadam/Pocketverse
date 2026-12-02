// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.settings.api

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketverse.core.model.api.UiOrientation

/** What the settings screen shows about the DS boot files, and how to add some. */
data class BootFilesSection(val statuses: List<BootFileStatus>, val message: String?, val onPick: () -> Unit)

/** A pick in a list of looks: [swatch] is the colour shown (`0xAARRGGBB`). */
data class ChoiceOption(val id: String, val label: String, val swatch: Long)

object SettingsTags {
    const val PAD_OPACITY = "settings_pad_opacity"
    const val PAD_INHERITED = "settings_pad_inherited"
    const val USE_GLOBAL = "settings_use_global"
    const val ACCESSIBILITY = "settings_accessibility"
    const val CLOSE = "settings_close"
    fun gba(id: String) = "settings_gba_$id"
    fun pc(id: String) = "settings_pc_$id"
    fun orientation(o: UiOrientation) = "settings_orientation_${o.id}"
    fun dsLayout(id: String) = "settings_ds_layout_$id"
    fun bootFile(f: BootFile) = "settings_boot_${f.name.lowercase()}"
    const val BOOT_ADD = "settings_boot_add"
    const val BOOT_MESSAGE = "settings_boot_message"
}

/**
 * Settings. On the app-wide screen: the looks (GBA colour, PC theme), accessibility, pad opacity and the library's
 * orientation. On a game's screen ([title] set, a controller with a game store): only what a game may override, shown
 * dimmed with a marker while it uses the global value.
 */
@Composable
fun SettingsScreen(
    controller: SettingsController,
    gbaVariants: List<ChoiceOption>,
    pcThemes: List<ChoiceOption>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    versionText: String = "",
    /** The DS boot files section: what is in place, and the action that picks files to add. Null hides it. */
    bootFiles: BootFilesSection? = null,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val s = state.global
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title ?: "Settings", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose, modifier = Modifier.testTag(SettingsTags.CLOSE)) { Text("Close", color = MaterialTheme.colorScheme.secondary) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            if (!controller.isGameScreen) {
                Section("GBA colour") { Swatches(gbaVariants, s.gbaVariant, SettingsTags::gba, controller::setGbaVariant) }
                Section("PC theme") { Swatches(pcThemes, s.pcTheme, SettingsTags::pc, controller::setPcTheme) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Larger touch targets", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                        Text("Controls and rows are at least 48 dp", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = s.accessibility, onCheckedChange = controller::setAccessibility, modifier = Modifier.testTag(SettingsTags.ACCESSIBILITY))
                }
            }
            PadOpacity(controller, state)
            if (!controller.isGameScreen) {
                Section("DS screens") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("side" to "Side by side", "stacked" to "Stacked", "auto" to "Automatic").forEach { (id, label) ->
                            val on = s.dsLayout == id
                            TextButton(
                                onClick = { controller.setDsLayout(id) },
                                modifier = Modifier.testTag(SettingsTags.dsLayout(id)).border(1.dp, if (on) MaterialTheme.colorScheme.secondary else Color.Transparent, MaterialTheme.shapes.small),
                            ) { Text(label, color = if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onBackground) }
                        }
                    }
                    Text("Automatic stacks the screens when the phone is upright and puts them side by side when it is turned.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (bootFiles != null) {
                    Section("DS boot files") {
                        bootFiles.statuses.forEach { st ->
                            Text((if (st.present) "✓ " else "– ") + st.file.label + (if (st.present) "" else " (not added)"), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag(SettingsTags.bootFile(st.file)))
                        }
                        TextButton(onClick = bootFiles.onPick, modifier = Modifier.testTag(SettingsTags.BOOT_ADD)) { Text("Add your dumps…", color = MaterialTheme.colorScheme.secondary) }
                        bootFiles.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag(SettingsTags.BOOT_MESSAGE)) }
                        Text("Optional. Without them games use the built-in open BIOS. Pocketverse includes none of these files; use your own dumps.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Section("Library orientation") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(UiOrientation.AUTO to "Automatic", UiOrientation.PORTRAIT to "Portrait", UiOrientation.LANDSCAPE to "Landscape").forEach { (o, label) ->
                            val on = s.libraryOrientation == o
                            TextButton(
                                onClick = { controller.setLibraryOrientation(o) },
                                modifier = Modifier.testTag(SettingsTags.orientation(o)).border(1.dp, if (on) MaterialTheme.colorScheme.secondary else Color.Transparent, MaterialTheme.shapes.small),
                            ) { Text(label, color = if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onBackground) }
                        }
                    }
                    Text("A game's own rotation never changes this.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Section("About") {
                    Text("Pocketverse $versionText", color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyMedium)
                    Text("Free software, GPL-3.0-only. Montserrat font under the SIL Open Font License.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun PadOpacity(controller: SettingsController, state: SettingsUiState) {
    val game = controller.isGameScreen
    val overridden = state.overrides?.padOpacityPercent != null
    val value = state.effective.padOpacityPercent
    var drag by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Section("On-screen controls opacity") {
        // On a game's screen the value is dimmed, with a marker, while it still comes from the global setting.
        Column(Modifier.alpha(if (game && !overridden) 0.55f else 1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = drag,
                    onValueChange = { drag = it },
                    onValueChangeFinished = { controller.setPadOpacity(drag.toInt()) },
                    valueRange = AppSettings.MIN_PAD_OPACITY.toFloat()..AppSettings.MAX_PAD_OPACITY.toFloat(),
                    modifier = Modifier.weight(1f).testTag(SettingsTags.PAD_OPACITY),
                )
                Text("${drag.toInt()} %", color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(start = 12.dp))
            }
        }
        if (game) {
            if (overridden) {
                TextButton(onClick = controller::useGlobalPadOpacity, modifier = Modifier.testTag(SettingsTags.USE_GLOBAL)) { Text("Use the global value", color = MaterialTheme.colorScheme.secondary) }
            } else {
                Text("Using the global value", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag(SettingsTags.PAD_INHERITED))
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
        content()
    }
}

@Composable
private fun Swatches(options: List<ChoiceOption>, current: String, tag: (String) -> String, pick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        options.forEach { o ->
            Column(
                Modifier.clickable { pick(o.id) }.testTag(tag(o.id)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier.size(44.dp).background(Color(o.swatch.toInt()), CircleShape)
                        .border(if (o.id == current) 3.dp else 1.dp, if (o.id == current) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant, CircleShape),
                )
                Text(o.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
                Box(Modifier.height(0.dp))
            }
        }
    }
}
