// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.ui.theme_api.api

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketverse.ui.theme_api.R

private val LocalThemeMode = staticCompositionLocalOf<ThemeMode?> { null }

/** The active mode and its parts, read inside [PocketverseTheme]. */
object PocketTheme {
    /** The active mode, or null where no [PocketverseTheme] is above (a screen that can also run bare). */
    val modeOrNull: ThemeMode?
        @Composable @ReadOnlyComposable get() = LocalThemeMode.current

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
        MaterialTheme(
            colorScheme = effective.colors.toColorScheme(),
            typography = effective.type.toTypography(),
            shapes = effective.shapes.toShapes(),
            content = content,
        )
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

/** Montserrat (SIL OFL 1.1, `ui/ui-theme-api/OFL-Montserrat.txt`) in the weights the modes use; one variable font file. */
val MontserratFamily = FontFamily(
    listOf(400, 500, 600, 700).map { w ->
        Font(R.font.montserrat, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

/** Material's text styles filled from the mode's sizes; the roles the app uses map to the spec's roles. */
fun ThemeType.toTypography(): Typography {
    fun style(size: Float, weight: Int) = TextStyle(fontFamily = MontserratFamily, fontWeight = FontWeight(weight), fontSize = size.sp)
    return Typography(
        titleLarge = style(toolbarTitle, 600),
        titleMedium = style(itemTitle, 600),
        titleSmall = style(itemSub, 500),
        bodyLarge = style(prefTitle, 400),
        bodyMedium = style(prefSummary, 400),
        bodySmall = style(itemSub, 400),
        headlineSmall = style(dialogTitle, 600),
        labelLarge = style(button, 600),
        labelMedium = style(itemSub, 500),
    )
}

fun ThemeShapes.toShapes(): Shapes = Shapes(
    small = RoundedCornerShape(buttonRadiusDp.dp),
    medium = RoundedCornerShape(dialogRadiusDp.dp),
    large = RoundedCornerShape((dialogRadiusDp * 1.5f).dp),
)
