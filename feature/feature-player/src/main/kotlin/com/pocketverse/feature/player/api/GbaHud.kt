// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import kotlinx.coroutines.delay

/** "2:28 am": the 12-hour clock the GBA reference draws in the bottom-left corner (`UI_SPEC_GBA.md` section 4.3). */
internal fun formatClock(time: LocalTime): String {
    val hour = when (val h = time.hour % 12) { 0 -> 12; else -> h }
    return "%d:%02d %s".format(hour, time.minute, if (time.hour < 12) "am" else "pm")
}

/** The battery as a whole percent, or null when the system does not say (a missing level or a zero scale). */
internal fun batteryPercent(level: Int, scale: Int): Int? = if (level < 0 || scale <= 0) null else (level * 100 / scale).coerceIn(0, 100)

/** Small grey clock (left) and battery percent (right) along the bottom edge, as in the reference's in-game screens. */
@Composable
internal fun GbaHud(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalTime.now(); delay(15_000) } }
    var battery by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(context) {
        val read = { i: Intent? -> i?.let { batteryPercent(it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)) } }
        val receiver = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) { battery = read(i) } }
        // The battery broadcast is sticky: registering returns the latest value at once.
        battery = read(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { context.unregisterReceiver(receiver) }
    }
    val ink = Color(0xFFA9A9A9) // the reference's measured hud text grey
    Box(modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 2.dp)) {
        Text(formatClock(now), Modifier.align(Alignment.BottomStart).testTag(PlayerTags.HUD_CLOCK), color = ink, style = MaterialTheme.typography.bodySmall)
        battery?.let { Text("$it%", Modifier.align(Alignment.BottomEnd).testTag(PlayerTags.HUD_BATTERY), color = ink, style = MaterialTheme.typography.bodySmall) }
    }
}
