// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.settings.api

import com.pocketverse.core.common.api.AtomicFiles
import com.pocketverse.core.model.api.UiOrientation
import java.io.File
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * The app-wide settings. There is no global UI mode: the home screen picks the mode (`docs/design/PHASE6_ANSWERS.md`).
 * [gbaVariant] and [pcTheme] are ids that the app maps to its theme modules (features never name a concrete theme).
 * [libraryOrientation] belongs to the library and settings screens only; a game's own rotation never leaks into it.
 */
data class AppSettings(
    val padOpacityPercent: Int = DEFAULT_PAD_OPACITY,
    val accessibility: Boolean = false,
    val gbaVariant: String = "amber",
    val pcTheme: String = "night",
    val libraryOrientation: UiOrientation = UiOrientation.AUTO,
    /** How a DS game's two screens are laid out: `side` (the owner's choice, default), `stacked`, or `auto` (stacked upright, side by side sideways). */
    val dsLayout: String = "side",
) {
    companion object {
        const val DEFAULT_PAD_OPACITY = 50
        const val MIN_PAD_OPACITY = 10
        const val MAX_PAD_OPACITY = 100
    }
}

/** What one game sets for itself. A null field means "use the global value". */
data class GameOverrides(val padOpacityPercent: Int? = null) {
    val isEmpty: Boolean get() = padOpacityPercent == null

    /** The settings this game actually runs with. */
    fun applyTo(global: AppSettings): AppSettings = global.copy(padOpacityPercent = padOpacityPercent ?: global.padOpacityPercent)
}

private val json = Json { prettyPrint = true; prettyPrintIndent = "  " }

/** `settings.json` in the app's private folder. A missing or damaged file gives the defaults and is never overwritten by reading. */
class SettingsStore(private val file: File) {
    fun load(): AppSettings = try {
        decode(file.readText(Charsets.UTF_8))
    } catch (e: java.io.IOException) {
        AppSettings()
    }

    fun save(settings: AppSettings) {
        file.parentFile?.mkdirs()
        AtomicFiles.write(file, encode(settings).toByteArray(Charsets.UTF_8))
    }

    companion object {
        fun encode(s: AppSettings): String = json.encodeToString(
            JsonObject.serializer(),
            buildJsonObject {
                put("schemaVersion", 1)
                put("padOpacityPercent", s.padOpacityPercent)
                put("accessibility", s.accessibility)
                put("gbaVariant", s.gbaVariant)
                put("pcTheme", s.pcTheme)
                put("libraryOrientation", s.libraryOrientation.id)
                put("dsLayout", s.dsLayout)
            },
        ) + "\n"

        /** Unknown or out-of-range values fall back to the defaults one by one. */
        fun decode(text: String): AppSettings {
            val o = try { json.parseToJsonElement(text) as? JsonObject } catch (e: SerializationException) { null } ?: return AppSettings()
            fun str(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull
            val d = AppSettings()
            return AppSettings(
                padOpacityPercent = ((o["padOpacityPercent"] as? JsonPrimitive)?.intOrNull ?: d.padOpacityPercent)
                    .coerceIn(AppSettings.MIN_PAD_OPACITY, AppSettings.MAX_PAD_OPACITY),
                accessibility = (o["accessibility"] as? JsonPrimitive)?.booleanOrNull ?: d.accessibility,
                gbaVariant = str("gbaVariant") ?: d.gbaVariant,
                pcTheme = str("pcTheme") ?: d.pcTheme,
                libraryOrientation = UiOrientation.fromId(str("libraryOrientation") ?: "") ?: d.libraryOrientation,
                dsLayout = str("dsLayout")?.takeIf { it in setOf("side", "stacked", "auto") } ?: d.dsLayout,
            )
        }
    }
}

/** `settings.json` in a game's own folder. Only what the game overrides is written. */
class GameOverridesStore(private val file: File) {
    fun load(): GameOverrides = try {
        val o = Json.parseToJsonElement(file.readText(Charsets.UTF_8)) as? JsonObject
        GameOverrides((o?.get("padOpacityPercent") as? JsonPrimitive)?.intOrNull?.coerceIn(AppSettings.MIN_PAD_OPACITY, AppSettings.MAX_PAD_OPACITY))
    } catch (e: java.io.IOException) {
        GameOverrides()
    } catch (e: SerializationException) {
        GameOverrides()
    }

    /** An empty override removes the file, so a game that inherits everything has no settings file. */
    fun save(o: GameOverrides) {
        if (o.isEmpty) {
            file.delete()
            return
        }
        file.parentFile?.mkdirs()
        AtomicFiles.write(
            file,
            (json.encodeToString(JsonObject.serializer(), buildJsonObject { put("schemaVersion", 1); o.padOpacityPercent?.let { put("padOpacityPercent", it) } }) + "\n")
                .toByteArray(Charsets.UTF_8),
        )
    }
}
