// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketverse.feature.player.R

object PlayerTags {
    const val GAME_VIEW = "player_game_view"
    const val MENU = "player_menu"
    const val MENU_RESUME = "player_menu_resume"
    const val MENU_RESET = "player_menu_reset"
    const val MENU_EXIT = "player_menu_exit"
    const val FAILED = "player_failed"
    const val FAILED_OK = "player_failed_ok"
}

private val PadInk = Color.White
private const val PAD_OPACITY = 0.5f // the installed MelonDS default for soft-input opacity

/**
 * The in-game screen: the engine's picture, the on-screen pad over it, the pause menu, and the failure message.
 * [onClose] is called once the session has ended and the host should leave the screen.
 */
@Composable
fun PlayerScreen(controller: PlayerController, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val state by controller.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(state) { if (state == PlayerUiState.Ended) close() }

    BackHandler(enabled = state == PlayerUiState.Playing) { controller.openMenu() }
    BackHandler(enabled = state == PlayerUiState.Menu) { controller.closeMenu() }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        val engine = controller.engine
        if (engine != null) GameWithPad(controller)
        when (val s = state) {
            PlayerUiState.Menu -> PauseMenu(
                onResume = controller::closeMenu,
                onReset = controller::reset,
                onExit = { controller.finish() },
            )
            is PlayerUiState.Failed -> FailureDialog(s.message, onOk = { controller.finish() })
            else -> Unit
        }
    }
}

@Composable
private fun GameWithPad(controller: PlayerController) {
    val engine = controller.engine ?: return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val cutout = with(density) { WindowInsets.displayCutout.getTop(density).toDp().value }
        val layout = remember(maxWidth, maxHeight, cutout) { PadLayouts.gba(maxWidth.value, maxHeight.value, cutout) }
        val pad = remember(engine) { PadState { button, pressed -> engine.setButton(button, pressed) } }
        val view = remember(engine) { engine.view as View }

        // The picture. The engine keeps its own aspect ratio inside this box.
        AndroidView(
            factory = { view },
            modifier = Modifier
                .testTag(PlayerTags.GAME_VIEW)
                .offset(layout.screen.left.dp, layout.screen.top.dp)
                .size(layout.screen.width.dp, layout.screen.height.dp),
        )
        PadOverlay(layout, pad, onMenu = controller::openMenu, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun PadOverlay(layout: PadLayout, pad: PadState, onMenu: () -> Unit, modifier: Modifier) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val menu by rememberUpdatedState(onMenu)
    Canvas(
        modifier.alpha(PAD_OPACITY).pointerInput(layout) {
            var menuDown = false
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val held = mutableSetOf<com.pocketverse.engine.api.api.PadButton>()
                    var onMenuNow = false
                    for (change in event.changes) {
                        if (!change.pressed) continue
                        val x = change.position.x / density.density
                        val y = change.position.y / density.density
                        val hit = layout.buttonsAt(x, y)
                        val menuHit = layout.menuAt(x, y)
                        if (hit.isNotEmpty() || menuHit) change.consume()
                        held += hit
                        onMenuNow = onMenuNow || menuHit
                    }
                    pad.update(held)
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
                    drawRoundRect(PadInk, Offset(topLeft.x + arm, topLeft.y), Size(arm, size.height), CornerRadius(arm / 4f), style = Stroke(3f * d / 2f))
                    drawRoundRect(PadInk, Offset(topLeft.x, topLeft.y + arm), Size(size.width, arm), CornerRadius(arm / 4f), style = Stroke(3f * d / 2f))
                }
                PadKind.ROUND, PadKind.MENU -> {
                    drawCircle(PadInk, radius = size.width / 2f, center = topLeft + Offset(size.width / 2f, size.height / 2f), style = Stroke(3f * d / 2f))
                    label(measurer, c.label, topLeft, size, d)
                }
                PadKind.SHOULDER -> {
                    drawRoundRect(PadInk, topLeft, size, CornerRadius(size.width / 5f), style = Stroke(3f * d / 2f))
                    label(measurer, c.label, topLeft, size, d)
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
) {
    if (text.isEmpty()) return
    val style = TextStyle(color = PadInk, fontSize = if (text.length > 2) 9.sp else 14.sp)
    val laid = measurer.measure(text, style)
    drawText(laid, topLeft = topLeft + Offset((size.width - laid.size.width) / 2f, (size.height - laid.size.height) / 2f))
}

@Composable
private fun PauseMenu(onResume: () -> Unit, onReset: () -> Unit, onExit: () -> Unit) {
    // Structure and sizes follow the installed MelonDS pause dialog: 358 dp wide, 48 dp rows (UI_SPEC_NDS 2.12).
    Dialog(onDismissRequest = onResume) {
        Column(Modifier.width(358.dp).background(Color(0xFF424242)).testTag(PlayerTags.MENU)) {
            Text(stringResource(R.string.player_menu_title), color = Color.White, modifier = Modifier.padding(24.dp, 16.dp))
            MenuRow(stringResource(R.string.player_menu_resume), PlayerTags.MENU_RESUME, onResume)
            MenuRow(stringResource(R.string.player_menu_reset), PlayerTags.MENU_RESET, onReset)
            MenuRow(stringResource(R.string.player_menu_exit), PlayerTags.MENU_EXIT, onExit)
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
