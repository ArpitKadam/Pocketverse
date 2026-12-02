// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_api.api

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val LocalThemeMode = staticCompositionLocalOf<ThemeMode?> { null }

/** The active mode and its parts, read inside [PocketverseTheme]. */
object PocketTheme {
    val mode: ThemeMode
        @Composable @ReadOnlyComposable get() = LocalThemeMode.current ?: error("PocketverseTheme is missing above this screen")
}

/**
 * Applies [mode] to everything below: Material colours from its tokens, and [PocketTheme.mode] for what Material has no
 * slot for. Switching mode is a new argument here and a recomposition, so no restart and no lost state. With
 * [accessibility] the mode's spacing is raised to 48 dp touch targets.
 */
@Composable
fun PocketverseTheme(mode: ThemeMode, accessibility: Boolean = false, content: @Composable () -> Unit) {
    val effective = if (accessibility) AccessibleMode(mode) else mode
    CompositionLocalProvider(LocalThemeMode provides effective) {
        MaterialTheme(colorScheme = effective.colors.toColorScheme(), content = content)
    }
}

/** [mode] with the accessibility spacing. Everything else is the mode's own. */
private class AccessibleMode(private val base: ThemeMode) : ThemeMode by base {
    override val spacing: ThemeSpacing = base.spacing.accessible()
}

/** Material's slots filled from the tokens; the rest of Material's roles follow from these. */
fun ThemeColors.toColorScheme(): ColorScheme {
    val primary = Color(primary.toInt())
    val onPrimary = Color(onPrimary.toInt())
    val surface = Color(surface.toInt())
    val onSurface = Color(onSurface.toInt())
    val accent = Color(accent.toInt())
    return if (dark) {
        darkColorScheme(
            primary = primary, onPrimary = onPrimary, secondary = accent, background = surface, onBackground = onSurface,
            surface = surface, onSurface = onSurface, surfaceVariant = Color(dialog.toInt()), onSurfaceVariant = Color(onSurfaceMuted.toInt()),
            outlineVariant = Color(divider.toInt()), scrim = Color(scrim.toInt()),
        )
    } else {
        lightColorScheme(
            primary = primary, onPrimary = onPrimary, secondary = accent, background = surface, onBackground = onSurface,
            surface = surface, onSurface = onSurface, surfaceVariant = Color(dialog.toInt()), onSurfaceVariant = Color(onSurfaceMuted.toInt()),
            outlineVariant = Color(divider.toInt()), scrim = Color(scrim.toInt()),
        )
    }
}
