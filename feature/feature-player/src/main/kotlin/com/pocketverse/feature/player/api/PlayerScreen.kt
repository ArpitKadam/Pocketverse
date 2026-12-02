// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import android.view.View
import androidx.activity.compose.BackHandler
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import com.pocketverse.core.model.api.Platform
import com.pocketverse.ui.theme_api.api.PocketTheme
import com.pocketverse.engine.api.api.PadState
import com.pocketverse.engine.api.api.ScreenLayout
import com.pocketverse.engine.api.api.StateResult
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import com.pocketverse.engine.api.api.EngineRuntime
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketverse.feature.player.R

object PlayerTags {
    const val GAME_VIEW = "player_game_view"
    const val HUD_CLOCK = "player_hud_clock"
    const val HUD_BATTERY = "player_hud_battery"
    const val MENU = "player_menu"
    const val MENU_RESUME = "player_menu_resume"
    const val MENU_RESET = "player_menu_reset"
    const val MENU_SCREENSHOT = "player_menu_screenshot"
    const val MENU_EDIT = "player_menu_edit_controls"
    const val RESET_CONFIRM = "player_reset_confirm"
    const val RESET_CANCEL = "player_reset_cancel"
    const val ACTION_QUICK_SAVE = "player_action_quick_save"
    const val ACTION_QUICK_LOAD = "player_action_quick_load"
    const val ACTION_FAST = "player_action_fast"
    const val NOTICE = "player_notice"
    const val EDIT_DONE = "player_edit_done"
    const val EDIT_RESET = "player_edit_reset"
    const val MENU_EXIT = "player_menu_exit"
    const val MENU_CONTROLLER = "player_menu_controller"
    const val MENU_SPEED = "player_menu_speed"
    const val EXIT_SAVE = "player_exit_save"
    const val EXIT_DONT_SAVE = "player_exit_dont_save"
    const val EXIT_CANCEL = "player_exit_cancel"
    const val CONTROLLER_DIALOG = "player_controller_dialog"
    const val CONTROLLER_OK = "player_controller_ok"
    const val CONTROLLER_HIDE = "player_controller_hide"
    const val CONTROLLER_TURBO_A = "player_controller_turbo_a"
    const val CONTROLLER_TURBO_B = "player_controller_turbo_b"
    const val CONTROLLER_LATCH = "player_controller_latch"
    const val SPEED_DIALOG = "player_speed_dialog"
    const val SPEED_PREFIX = "player_speed_"
    const val MENU_SAVE = "player_menu_save"
    const val MENU_LOAD = "player_menu_load"
    const val MENU_CHEATS = "player_menu_cheats"
    const val CHEATS = "player_cheats"
    const val SLOT_DIALOG = "player_slot_dialog"
    const val SLOT_ERROR = "player_slot_error"
    const val SLOT_CANCEL = "player_slot_cancel"

    fun slot(id: String) = "player_slot_$id"
    fun slotDelete(id: String) = "player_slot_delete_$id"
    const val FAILED = "player_failed"
    const val FAILED_OK = "player_failed_ok"
}

private val PadInk = Color.White

/** The pad's line colour: the active mode's label colour, or white when there is no theme. */
@Composable
private fun padInk(): Color = PocketTheme.modeOrNull?.let { m ->
    // The brighter of the mode's stroke and label colours, so the lines read on the black game backdrop in every mode.
    listOf(m.colors.padStroke, m.colors.padLabel).maxBy { c -> ((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF) }.let { Color(it.toInt()) }
} ?: PadInk
private const val AUTOSAVE_INTERVAL_MS = 60_000L
private const val PAD_OPACITY = 0.5f // the installed MelonDS default for soft-input opacity

/**
 * The in-game screen: the engine's picture, the on-screen pad over it, the pause menu, and the failure message.
 * [onClose] is called once the session has ended and the host should leave the screen.
 */
@Composable
fun PlayerScreen(
    controller: PlayerController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** The cheat screen, supplied by the host so this module does not depend on the cheat features; null hides the menu row. */
    cheats: (@Composable (onClose: () -> Unit) -> Unit)? = null,
    /** How a DS game's screens are laid out. */
    dsScreens: DsScreens = DsScreens.AUTO,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(state) { if (state == PlayerUiState.Ended) close() }
    // A crash or a killed app should cost at most a minute of play.
    LaunchedEffect(state == PlayerUiState.Playing) {
        while (state == PlayerUiState.Playing) {
            delay(AUTOSAVE_INTERVAL_MS)
            controller.autosave()
        }
    }

    BackHandler(enabled = state == PlayerUiState.Playing) { controller.openMenu() }
    BackHandler(enabled = state == PlayerUiState.Menu) { controller.closeMenu() }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        val engine by controller.engineFlow.collectAsStateWithLifecycle()
        // A new engine (after Reset) has a new view: key the whole game layer on it.
        engine?.let { e -> key(e) { GameWithPad(controller, e, dsScreens) } }
        when (val s = state) {
            PlayerUiState.Menu -> PauseMenu(controller, cheats)
            is PlayerUiState.Failed -> FailureDialog(s.message, onOk = { controller.finish() })
            else -> Unit
        }
    }
}

@Composable
private fun GameWithPad(controller: PlayerController, engine: EngineRuntime, dsScreens: DsScreens) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val cutout = with(density) { WindowInsets.displayCutout.getTop(density).toDp().value }
        val isDs = controller.platform == Platform.NDS
        val layout = remember(maxWidth, maxHeight, cutout, isDs, dsScreens) {
            if (isDs) PadLayouts.nds(maxWidth.value, maxHeight.value, cutout, dsScreens) else PadLayouts.gba(maxWidth.value, maxHeight.value, cutout)
        }
        // Two screens: stacked when upright, side by side when sideways.
        LaunchedEffect(engine, layout.sideBySide) {
            engine.setScreenLayout(if (layout.sideBySide) ScreenLayout.SIDE_BY_SIDE else ScreenLayout.STACKED)
        }
        val options by controller.options.collectAsStateWithLifecycle()
        val filter = remember(engine) { ButtonFilter { button, pressed -> engine.setButton(button, pressed) } }
        SideEffect { filter.options = options }
        // Autofire beats about 12 times a second.
        LaunchedEffect(options.anyTurbo) { var on = false; while (options.anyTurbo) { on = !on; filter.tick(on); delay(40) } }
        val pad = remember(filter) { PadState { button, pressed -> filter.set(button, pressed) } }
        val view = remember(engine) { engine.view as View }
        // The player's own tweaks to the default layout, per game and orientation.
        val store = remember(controller) { PadOverridesStore(controller.controlsDir) }
        var overrides by remember(layout.landscape) { mutableStateOf(store.load(layout.landscape)) }
        val editing by controller.editingControls.collectAsStateWithLifecycle()
        val shown = remember(layout, overrides) { layout.withOverrides(overrides) }

        // The picture. The engine keeps its own aspect ratio inside this box.
        AndroidView(
            factory = { view },
            modifier = Modifier
                .testTag(PlayerTags.GAME_VIEW)
                .offset(layout.screen.left.dp, layout.screen.top.dp)
                .size(layout.screen.width.dp, layout.screen.height.dp),
        )
        if (editing) {
            PadEditor(
                layout = shown,
                overrides = overrides,
                onChange = { overrides = it },
                onReset = { overrides = PadOverrides() },
                onDone = { store.save(layout.landscape, overrides); controller.finishEditingControls() },
            )
        } else if (!(options.hidePad && controller.platform == Platform.GBA)) {
            PadOverlay(
                shown,
                pad,
                onMenu = controller::openMenu,
                onTouch = if (engine.capabilities.dualScreen) engine::setTouch else null,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!editing) {
            if (controller.platform == Platform.GBA) ActionRow(controller, Modifier.align(Alignment.TopCenter).padding(top = 4.dp))
            if (controller.platform == Platform.GBA) GbaHud(Modifier.align(Alignment.BottomCenter).fillMaxWidth())
        }
    }
}

/** The GBA's action row (`UI_SPEC_GBA.md` S9): quick save, quick load, fast forward, and a short message. */
@Composable
private fun ActionRow(controller: PlayerController, modifier: Modifier) {
    val notice by controller.notice.collectAsStateWithLifecycle()
    val fast by controller.fastForward.collectAsStateWithLifecycle()
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(1200)
            controller.clearNotice()
        }
    }
    val ink = padInk()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.alpha(0.7f)) {
            TextButton(onClick = controller::quickSave, modifier = Modifier.testTag(PlayerTags.ACTION_QUICK_SAVE)) { Text("▼", color = ink) }
            TextButton(onClick = controller::quickLoad, modifier = Modifier.testTag(PlayerTags.ACTION_QUICK_LOAD)) { Text("▲", color = ink) }
            TextButton(onClick = controller::toggleFastForward, modifier = Modifier.testTag(PlayerTags.ACTION_FAST)) { Text(if (fast) "2x ▶▶" else "▶▶", color = ink) }
        }
        notice?.let { Text(it, color = Color.White, modifier = Modifier.background(Color(0x99000000)).padding(horizontal = 12.dp, vertical = 4.dp).testTag(PlayerTags.NOTICE)) }
    }
}

/**
 * Moves and resizes the pad's controls: drag a control to move it, then use the slider to make it bigger or smaller.
 * Done keeps the layout for this game and orientation; Reset goes back to the default.
 */
@Composable
private fun PadEditor(layout: PadLayout, overrides: PadOverrides, onChange: (PadOverrides) -> Unit, onReset: () -> Unit, onDone: () -> Unit) {
    val density = LocalDensity.current
    var selected by remember { mutableStateOf<String?>(null) }
    val current by rememberUpdatedState(layout)
    val tweaks by rememberUpdatedState(overrides)
    val change by rememberUpdatedState(onChange)
    val ink = padInk()
    Box(Modifier.fillMaxSize().background(Color(0x99000000))) {
        androidx.compose.foundation.Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { at ->
                        val x = at.x / density.density
                        val y = at.y / density.density
                        selected = current.controls
                            .minByOrNull { c -> (c.box.centerX - x) * (c.box.centerX - x) + (c.box.centerY - y) * (c.box.centerY - y) }?.key
                    },
                ) { pointer, drag ->
                    pointer.consume()
                    selected?.let { k -> change(tweaks.moved(k, drag.x / density.density, drag.y / density.density)) }
                }
            },
        ) {
            val d = density.density
            for (c in current.controls) {
                val on = c.key == selected
                val stroke = androidx.compose.ui.graphics.drawscope.Stroke(if (on) 5f else 3f)
                drawRoundRect(if (on) Color(0xFFFFD54F) else ink, Offset(c.box.left * d, c.box.top * d), Size(c.box.width * d, c.box.height * d), CornerRadius(12f), style = stroke)
            }
        }
        Row(Modifier.align(Alignment.TopCenter).background(Color(0xCC000000)).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Drag", color = Color.White, maxLines = 1)
            val key = selected
            val scale = key?.let { overrides.tweaks[it]?.scale } ?: 1f
            androidx.compose.material3.Slider(
                value = scale,
                onValueChange = { v -> key?.let { onChange(overrides.scaled(it, v)) } },
                valueRange = PadOverrides.MIN_SCALE..PadOverrides.MAX_SCALE,
                enabled = key != null,
                modifier = Modifier.width(110.dp).padding(horizontal = 4.dp),
            )
            TextButton(onClick = onReset, modifier = Modifier.testTag(PlayerTags.EDIT_RESET)) { Text("Reset", color = Color(0xFFD0BCFF), maxLines = 1) }
            TextButton(onClick = onDone, modifier = Modifier.testTag(PlayerTags.EDIT_DONE)) { Text("Done", color = Color(0xFFD0BCFF), maxLines = 1) }
        }
    }
}

@Composable
private fun PadOverlay(layout: PadLayout, pad: PadState, onMenu: () -> Unit, onTouch: ((Float, Float, Boolean) -> Unit)?, modifier: Modifier) {
    val ink = padInk()
    val opacity = PocketTheme.modeOrNull?.padOpacity ?: PAD_OPACITY
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val menu by rememberUpdatedState(onMenu)
    Canvas(
        modifier.alpha(opacity).pointerInput(layout) {
            var menuDown = false
            var touching = false
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val held = mutableSetOf<com.pocketverse.engine.api.api.PadButton>()
                    var onMenuNow = false
                    var stylus: Offset? = null // a finger on the game picture, not on a control
                    for (change in event.changes) {
                        if (!change.pressed) continue
                        val x = change.position.x / density.density
                        val y = change.position.y / density.density
                        val hit = layout.buttonsAt(x, y)
                        val menuHit = layout.menuAt(x, y)
                        if (hit.isNotEmpty() || menuHit) {
                            change.consume()
                        } else if (stylus == null && onTouch != null && layout.screen.contains(x, y)) {
                            stylus = Offset(x, y)
                        }
                        held += hit
                        onMenuNow = onMenuNow || menuHit
                    }
                    pad.update(held)
                    val s = stylus
                    if (s != null && onTouch != null) {
                        onTouch((s.x - layout.screen.left) / layout.screen.width, (s.y - layout.screen.top) / layout.screen.height, true)
                        touching = true
                    } else if (touching) {
                        onTouch?.invoke(0f, 0f, false)
                        touching = false
                    }
                    if (onMenuNow && !menuDown) menu()
                    menuDown = onMenuNow
                }
            }
        },
    ) {
        val d = density.density
        for (c in layout.controls) {
            val topLeft = Offset(c.box.left * d, c.box.top * d)
            val size = Size(c.box.width * d, c.box.height * d)
            when (c.kind) {
                PadKind.DPAD -> {
                    val arm = size.width / 3f
                    drawRoundRect(ink, Offset(topLeft.x + arm, topLeft.y), Size(arm, size.height), CornerRadius(arm / 4f), style = Stroke(3f * d / 2f))
                    drawRoundRect(ink, Offset(topLeft.x, topLeft.y + arm), Size(size.width, arm), CornerRadius(arm / 4f), style = Stroke(3f * d / 2f))
                }
                PadKind.ROUND, PadKind.MENU -> {
                    drawCircle(ink, radius = size.width / 2f, center = topLeft + Offset(size.width / 2f, size.height / 2f), style = Stroke(3f * d / 2f))
                    label(measurer, c.label, topLeft, size, d, ink)
                }
                PadKind.SHOULDER -> {
                    drawRoundRect(ink, topLeft, size, CornerRadius(size.width / 5f), style = Stroke(3f * d / 2f))
                    label(measurer, c.label, topLeft, size, d, ink)
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.label(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    topLeft: Offset,
    size: Size,
    density: Float,
    ink: Color,
) {
    if (text.isEmpty()) return
    val style = TextStyle(color = ink, fontSize = if (text.length > 2) 9.sp else 14.sp)
    val laid = measurer.measure(text, style)
    drawText(laid, topLeft = topLeft + Offset((size.width - laid.size.width) / 2f, (size.height - laid.size.height) / 2f))
}

@Composable
private fun PauseMenu(controller: PlayerController, cheats: (@Composable (onClose: () -> Unit) -> Unit)?) {
    var slotMode by remember { mutableStateOf<SlotMode?>(null) }
    var showCheats by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var showController by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    // Structure and sizes follow the installed MelonDS pause dialog: 358 dp wide, 48 dp rows (UI_SPEC_NDS 2.12).
    Dialog(onDismissRequest = { if (slotMode == null) controller.closeMenu() }) {
        Column(Modifier.width(358.dp).background(Color(0xFF424242)).verticalScroll(rememberScrollState()).testTag(PlayerTags.MENU)) {
            Text(stringResource(R.string.player_menu_title), color = Color.White, modifier = Modifier.padding(24.dp, 16.dp))
            MenuRow(stringResource(R.string.player_menu_resume), PlayerTags.MENU_RESUME, controller::closeMenu)
            MenuRow(stringResource(R.string.player_menu_save), PlayerTags.MENU_SAVE) { slotMode = SlotMode.SAVE }
            MenuRow(stringResource(R.string.player_menu_load), PlayerTags.MENU_LOAD) { slotMode = SlotMode.LOAD }
            if (cheats != null) MenuRow(stringResource(R.string.player_menu_cheats), PlayerTags.MENU_CHEATS) { showCheats = true }
            MenuRow("Screenshot", PlayerTags.MENU_SCREENSHOT) { controller.screenshot(); controller.closeMenu() }
            MenuRow("Edit controls", PlayerTags.MENU_EDIT, controller::startEditingControls)
            if (controller.platform == Platform.GBA) MenuRow("Controller settings", PlayerTags.MENU_CONTROLLER) { showController = true }
            MenuRow("Speed", PlayerTags.MENU_SPEED) { showSpeed = true }
            MenuRow(stringResource(R.string.player_menu_reset), PlayerTags.MENU_RESET) { confirmReset = true }
            MenuRow(stringResource(R.string.player_menu_exit), PlayerTags.MENU_EXIT) { confirmExit = true }
        }
    }
    if (confirmReset) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Start over?") },
            text = { Text("The game restarts. Progress you have not saved in the game is lost.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; controller.reset() }, modifier = Modifier.testTag(PlayerTags.RESET_CONFIRM)) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }, modifier = Modifier.testTag(PlayerTags.RESET_CANCEL)) { Text("Cancel") } },
        )
    }
    if (confirmExit) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Leave the game?") },
            text = { Text("Save where you are so the game resumes here next time?\n\nPlay time: ${formatPlayTime(controller.sessionMillis())}") },
            confirmButton = { TextButton(onClick = { confirmExit = false; controller.finish() }, modifier = Modifier.testTag(PlayerTags.EXIT_SAVE)) { Text("Save") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmExit = false; controller.finish(saveResume = false) }, modifier = Modifier.testTag(PlayerTags.EXIT_DONT_SAVE)) { Text("Don't save") }
                    TextButton(onClick = { confirmExit = false }, modifier = Modifier.testTag(PlayerTags.EXIT_CANCEL)) { Text("Cancel") }
                }
            },
        )
    }
    if (showController) ControllerDialog(controller) { showController = false }
    if (showSpeed) SpeedDialog(controller) { showSpeed = false }
    if (showCheats && cheats != null) {
        Dialog(onDismissRequest = { showCheats = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xFF303030)).testTag(PlayerTags.CHEATS)) { cheats { showCheats = false } }
        }
    }
    slotMode?.let { mode ->
        SlotDialog(
            mode = mode,
            controller = controller,
            onDone = {
                slotMode = null
                if (mode == SlotMode.LOAD) controller.closeMenu()
            },
            onCancel = { slotMode = null },
        )
    }
}

private enum class SlotMode { SAVE, LOAD }

@Composable
private fun SlotDialog(mode: SlotMode, controller: PlayerController, onDone: () -> Unit, onCancel: () -> Unit) {
    var version by remember { mutableIntStateOf(0) } // bumps after a delete or a failed attempt so the list is re-read
    var error by remember { mutableStateOf<String?>(null) }
    val slots = remember(version) { controller.slots.list() }
    val format = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    Dialog(onDismissRequest = onCancel) {
        Column(Modifier.width(358.dp).background(Color(0xFF424242)).testTag(PlayerTags.SLOT_DIALOG)) {
            Text(
                stringResource(if (mode == SlotMode.SAVE) R.string.player_slot_title_save else R.string.player_slot_title_load),
                color = Color.White,
                modifier = Modifier.padding(24.dp, 16.dp),
            )
            error?.let {
                Text(it, color = Color(0xFFFF8A80), modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp).testTag(PlayerTags.SLOT_ERROR))
            }
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                for (info in slots) {
                    val label = if (info.slot is StateSlot.Numbered) {
                        stringResource(R.string.player_slot_n, info.slot.number)
                    } else {
                        stringResource(R.string.player_slot_quick)
                    }
                    SlotRow(
                        info = info,
                        label = label,
                        whenSaved = info.savedAtMillis?.let { format.format(Date(it)) } ?: stringResource(R.string.player_slot_empty),
                        enabled = mode == SlotMode.SAVE || !info.isEmpty,
                        onClick = {
                            val result = if (mode == SlotMode.SAVE) controller.saveSlot(info.slot) else controller.loadSlot(info.slot)
                            when (result) {
                                StateResult.Done -> onDone()
                                is StateResult.Failed -> {
                                    error = result.message
                                    version++
                                }
                            }
                        },
                        onDelete = {
                            controller.deleteSlot(info.slot)
                            version++
                        },
                    )
                }
            }
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End).padding(8.dp).testTag(PlayerTags.SLOT_CANCEL)) {
                Text(stringResource(R.string.player_slot_cancel))
            }
        }
    }
}

@Composable
private fun SlotRow(info: SlotInfo, label: String, whenSaved: String, enabled: Boolean, onClick: () -> Unit, onDelete: () -> Unit) {
    val thumb = remember(info.thumbnail, info.savedAtMillis) { info.thumbnail?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() } }
    Row(
        Modifier.fillMaxWidth().height(64.dp).clickable(enabled = enabled, onClick = onClick).testTag(PlayerTags.slot(info.slot.id)).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp, 43.dp).background(Color.Black)) {
            thumb?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize()) }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(label, color = if (enabled) Color.White else Color.Gray)
            Text(whenSaved, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        }
        if (!info.isEmpty) {
            TextButton(onClick = onDelete, modifier = Modifier.testTag(PlayerTags.slotDelete(info.slot.id))) { Text("\u2715", color = Color.White) }
        }
    }
}

@Composable
private fun MenuRow(text: String, tag: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick).testTag(tag).padding(horizontal = 24.dp), contentAlignment = Alignment.CenterStart) {
        Text(text, color = Color.White)
    }
}

@Composable
private fun FailureDialog(message: String, onOk: () -> Unit) {
    Dialog(onDismissRequest = onOk) {
        Column(Modifier.width(358.dp).background(Color(0xFF424242)).padding(24.dp).testTag(PlayerTags.FAILED), horizontalAlignment = Alignment.Start) {
            Text(stringResource(R.string.player_failed_title), color = Color.White)
            Text(message, color = Color.White, modifier = Modifier.padding(top = 12.dp))
            TextButton(onClick = onOk, modifier = Modifier.align(Alignment.End).testTag(PlayerTags.FAILED_OK)) {
                Text(stringResource(R.string.player_failed_ok))
            }
        }
    }
}

/** The GBA reference's Controller Settings (S16): four check rows. */
@Composable
private fun ControllerDialog(controller: PlayerController, onClose: () -> Unit) {
    val options by controller.options.collectAsStateWithLifecycle()
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.width(358.dp).background(Color(0xFF424242)).testTag(PlayerTags.CONTROLLER_DIALOG)) {
            Text("Controller settings", color = Color.White, modifier = Modifier.padding(24.dp, 16.dp))
            CheckRow("Hide virtual pad", options.hidePad, PlayerTags.CONTROLLER_HIDE) { controller.setOptions(options.copy(hidePad = it)) }
            CheckRow("Button A autofire", options.turboA, PlayerTags.CONTROLLER_TURBO_A) { controller.setOptions(options.copy(turboA = it)) }
            CheckRow("Button B autofire", options.turboB, PlayerTags.CONTROLLER_TURBO_B) { controller.setOptions(options.copy(turboB = it)) }
            CheckRow("L and R stay held until tapped again", options.latchShoulders, PlayerTags.CONTROLLER_LATCH) { controller.setOptions(options.copy(latchShoulders = it)) }
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End).padding(8.dp).testTag(PlayerTags.CONTROLLER_OK)) { Text("OK") }
        }
    }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).clickable { onChange(!checked) }.testTag(tag).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Checkbox(checked, null)
        Text(text, color = Color.White, modifier = Modifier.padding(start = 12.dp))
    }
}

/** The GBA reference's Speed dialog (S17). The reference also offers x0.25 and x0.5; the emulator core here only speeds up. */
@Composable
private fun SpeedDialog(controller: PlayerController, onClose: () -> Unit) {
    val speed by controller.speed.collectAsStateWithLifecycle()
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.width(358.dp).background(Color(0xFF424242)).testTag(PlayerTags.SPEED_DIALOG)) {
            Text("Speed", color = Color.White, modifier = Modifier.padding(24.dp, 16.dp))
            listOf(1, 2, 4, 8, 16).forEach { x ->
                Row(Modifier.fillMaxWidth().height(48.dp).clickable { controller.setSpeed(x); onClose() }.testTag(PlayerTags.SPEED_PREFIX + x).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(speed == x, null)
                    Text("x$x" + if (x == 1) " (default)" else "", color = Color.White, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}
