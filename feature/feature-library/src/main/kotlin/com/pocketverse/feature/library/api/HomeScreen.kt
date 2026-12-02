// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.library.api

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** One entrance of the home screen: [accent] is the mode's own colour (`0xAARRGGBB`). */
data class HomeEntry(val kind: LibraryKind, val accent: Long, val count: Int)

object HomeTags {
    fun entrance(kind: LibraryKind) = "home_${kind.name.lowercase()}"
    const val SETTINGS = "home_settings"
}

/**
 * The first screen: three entrances, GBA, NDS and .exe / PC. Each opens that kind's library in its own look
 * (`docs/design/PHASE6_ANSWERS.md`). The home screen itself has a neutral Pocketverse look: near-black with a soft
 * glow in each entrance's colour. The pictures are drawn here, so no artwork is shipped or copied.
 */
@Composable
fun HomeScreen(entries: List<HomeEntry>, onOpen: (LibraryKind) -> Unit, onSettings: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF14161B), Color(0xFF0B0C0F)))).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Pocketverse", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F2F2))
                Text("Pick where to play", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF9AA0A6))
            }
            if (onSettings != null) TextButton(onClick = onSettings, modifier = Modifier.testTag(HomeTags.SETTINGS)) { Text("Settings", color = Color(0xFFC6C6C6)) }
        }
        entries.forEach { e -> Entrance(e, onOpen, Modifier.weight(1f)) }
    }
}

@Composable
private fun Entrance(e: HomeEntry, onOpen: (LibraryKind) -> Unit, modifier: Modifier) {
    val accent = Color(e.accent.toInt())
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.34f), Color(0xFF181A20))))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
            .clickable { onOpen(e.kind) }
            .testTag(HomeTags.entrance(e.kind)),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Canvas(Modifier.heightIn(max = 88.dp).fillMaxHeight(0.72f).aspectRatio(1f)) {
                when (e.kind) {
                    LibraryKind.GBA -> drawHandheld(accent)
                    LibraryKind.NDS -> drawDualScreen(accent)
                    LibraryKind.PC -> drawMonitor(accent)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(e.kind.label, style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F2F2))
                Text(if (e.count == 1) "1 game" else "${e.count} games", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB5BAC1))
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = accent)
        }
    }
}

private fun DrawScope.drawHandheld(c: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(c.copy(alpha = 0.9f), Offset(0f, h * 0.2f), Size(w, h * 0.6f), CornerRadius(h * 0.14f))
    drawRoundRect(Color(0xFF0B0C0F), Offset(w * 0.3f, h * 0.28f), Size(w * 0.4f, h * 0.44f), CornerRadius(6f))
    drawCircle(Color(0xFF0B0C0F), h * 0.06f, Offset(w * 0.86f, h * 0.44f))
    drawCircle(Color(0xFF0B0C0F), h * 0.06f, Offset(w * 0.76f, h * 0.56f))
    drawRect(Color(0xFF0B0C0F), Offset(w * 0.08f, h * 0.48f), Size(w * 0.14f, h * 0.05f))
    drawRect(Color(0xFF0B0C0F), Offset(w * 0.125f, h * 0.43f), Size(w * 0.05f, h * 0.15f))
}

private fun DrawScope.drawDualScreen(c: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(c.copy(alpha = 0.9f), Offset(w * 0.12f, 0f), Size(w * 0.76f, h * 0.48f), CornerRadius(10f))
    drawRoundRect(c.copy(alpha = 0.9f), Offset(w * 0.12f, h * 0.52f), Size(w * 0.76f, h * 0.48f), CornerRadius(10f))
    drawRoundRect(Color(0xFF0B0C0F), Offset(w * 0.2f, h * 0.07f), Size(w * 0.6f, h * 0.34f), CornerRadius(4f))
    drawRoundRect(Color(0xFF0B0C0F), Offset(w * 0.2f, h * 0.59f), Size(w * 0.6f, h * 0.34f), CornerRadius(4f))
}

private fun DrawScope.drawMonitor(c: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(c.copy(alpha = 0.9f), Offset(0f, h * 0.06f), Size(w, h * 0.64f), CornerRadius(10f))
    drawRoundRect(Color(0xFF0B0C0F), Offset(w * 0.07f, h * 0.13f), Size(w * 0.86f, h * 0.5f), CornerRadius(4f))
    drawRect(c.copy(alpha = 0.9f), Offset(w * 0.42f, h * 0.7f), Size(w * 0.16f, h * 0.14f))
    drawRoundRect(c.copy(alpha = 0.9f), Offset(w * 0.28f, h * 0.84f), Size(w * 0.44f, h * 0.08f), CornerRadius(4f))
}
