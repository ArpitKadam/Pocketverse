// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.app

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.toArgb
import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.UiMode
import com.pocketverse.feature.library.api.LibraryKind
import com.pocketverse.feature.settings.api.AppSettings
import com.pocketverse.feature.settings.api.ChoiceOption
import com.pocketverse.ui.theme_api.api.ThemeMode
import com.pocketverse.ui.theme_gba.api.GbaTheme
import com.pocketverse.ui.theme_gba.api.GbaVariant
import com.pocketverse.ui.theme_gba.api.withVariant
import com.pocketverse.ui.theme_nds.api.NdsTheme
import com.pocketverse.ui.theme_pc.api.PcTheme
import com.pocketverse.ui.theme_pc.api.PcThemeChoice
import com.pocketverse.ui.theme_pc.api.WallpaperColors

/** Joins the three theme modules to the app's settings. Features never see the concrete themes; only this file does. */
object ThemeSelection {
    val gbaOptions: List<ChoiceOption> = GbaVariant.entries.map { ChoiceOption(it.id, it.displayName, it.toolbar) }

    val pcOptions: List<ChoiceOption> = listOf(
        ChoiceOption("system", "System", 0xFF7A7A7A),
        ChoiceOption("wallpaper", "Wallpaper", 0xFFA6C8FF),
        ChoiceOption("day", "Day", 0xFFF2F2F2),
        ChoiceOption("night", "Night", 0xFF1B1B1B),
        ChoiceOption("amoled", "Amoled", 0xFF000000),
    )

    /** The mode a kind's library wears, from the settings. */
    fun forKind(context: Context, kind: LibraryKind, s: AppSettings): ThemeMode = when (kind) {
        LibraryKind.GBA -> GbaTheme.withVariant(GbaVariant.fromId(s.gbaVariant))
        LibraryKind.NDS -> NdsTheme
        LibraryKind.PC -> pc(context, s)
    }

    /** The mode a game plays in, by its platform (the home screen's choice, not a global setting). */
    fun forPlatform(context: Context, platform: Platform, s: AppSettings): ThemeMode = forKind(context, LibraryKind.of(platform), s)

    fun forMode(context: Context, mode: UiMode, s: AppSettings): ThemeMode = forKind(context, LibraryKind.entries.first { it.mode == mode }, s)

    /** The accent shown on the home screen for a kind. */
    fun accent(context: Context, kind: LibraryKind, s: AppSettings): Long = forKind(context, kind, s).colors.let { if (kind == LibraryKind.GBA) it.toolbar else it.accent }

    private fun pc(context: Context, s: AppSettings): PcTheme {
        val choice = PcThemeChoice.entries.firstOrNull { it.name.equals(s.pcTheme, ignoreCase = true) } ?: PcThemeChoice.NIGHT
        val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return PcTheme.of(choice, dark, if (choice == PcThemeChoice.WALLPAPER) wallpaper(context, dark) else null)
    }

    /** The phone's dynamic colours (Android 12 and up), or null before that. */
    private fun wallpaper(context: Context, dark: Boolean): WallpaperColors? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val c = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        fun argb(color: androidx.compose.ui.graphics.Color) = color.toArgb().toLong() and 0xFFFFFFFFL
        return WallpaperColors(argb(c.primary), argb(c.onPrimary), argb(c.surface), argb(c.onSurface), argb(c.surfaceVariant))
    }
}

/** [base] with the pad opacity the settings give this game (global value, or the game's own). */
fun ThemeMode.withPadOpacity(percent: Int): ThemeMode = object : ThemeMode by this { override val padOpacity: Float = percent / 100f }
