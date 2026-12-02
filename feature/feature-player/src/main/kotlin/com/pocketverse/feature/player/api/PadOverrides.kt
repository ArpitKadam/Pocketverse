// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.core.common.api.AtomicFiles
import java.io.File
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.put

/** Where one control was moved to, in dp from where the default layout puts it, and how much larger or smaller it was made. */
data class ControlTweak(val dx: Float = 0f, val dy: Float = 0f, val scale: Float = 1f)

/**
 * The player's own changes to a pad layout, kept per game and per orientation (`<game>/controls/portrait.json` and
 * `landscape.json`). The default layout stays the source of truth: a tweak is applied on top of it, so a new screen
 * size still gets a sensible layout and "Reset" simply deletes the file.
 */
data class PadOverrides(val tweaks: Map<String, ControlTweak> = emptyMap()) {
    val isEmpty: Boolean get() = tweaks.values.all { it == ControlTweak() }

    fun moved(key: String, dx: Float, dy: Float): PadOverrides {
        val t = tweaks[key] ?: ControlTweak()
        return PadOverrides(tweaks + (key to t.copy(dx = t.dx + dx, dy = t.dy + dy)))
    }

    fun scaled(key: String, scale: Float): PadOverrides {
        val t = tweaks[key] ?: ControlTweak()
        return PadOverrides(tweaks + (key to t.copy(scale = scale.coerceIn(MIN_SCALE, MAX_SCALE))))
    }

    companion object {
        const val MIN_SCALE = 0.6f
        const val MAX_SCALE = 1.8f
    }
}

/** A control's name in the files: its kind and its button (or label). */
val PadControl.key: String get() = "${kind.name}:${button?.name ?: label}"

/** The layout with the tweaks applied: controls move and grow around their own centre. */
fun PadLayout.withOverrides(o: PadOverrides): PadLayout {
    if (o.isEmpty) return this
    return copy(
        controls = controls.map { c ->
            val t = o.tweaks[c.key] ?: return@map c
            val w = c.box.width * t.scale
            val h = c.box.height * t.scale
            c.copy(box = DpBox(c.box.centerX + t.dx - w / 2, c.box.centerY + t.dy - h / 2, w, h))
        },
    )
}

/** `controls/<orientation>.json` in the game's folder. Only a layout that differs from the default is stored. */
class PadOverridesStore(private val dir: File) {
    private fun file(landscape: Boolean) = File(dir, if (landscape) "landscape.json" else "portrait.json")

    fun load(landscape: Boolean): PadOverrides = try {
        val o = Json.parseToJsonElement(file(landscape).readText(Charsets.UTF_8)) as? JsonObject
        val tweaks = (o?.get("controls") as? JsonObject)?.mapNotNull { (k, v) ->
            val t = v as? JsonObject ?: return@mapNotNull null
            fun f(n: String, d: Float) = (t[n] as? JsonPrimitive)?.floatOrNull ?: d
            k to ControlTweak(f("dx", 0f), f("dy", 0f), f("scale", 1f).coerceIn(PadOverrides.MIN_SCALE, PadOverrides.MAX_SCALE))
        }?.toMap().orEmpty()
        PadOverrides(tweaks)
    } catch (e: java.io.IOException) {
        PadOverrides()
    } catch (e: SerializationException) {
        PadOverrides()
    }

    fun save(landscape: Boolean, o: PadOverrides) {
        if (o.isEmpty) {
            file(landscape).delete()
            return
        }
        dir.mkdirs()
        val json = buildJsonObject {
            put("schemaVersion", 1)
            put("controls", buildJsonObject {
                o.tweaks.filterValues { it != ControlTweak() }.forEach { (k, t) ->
                    put(k, buildJsonObject { put("dx", t.dx); put("dy", t.dy); put("scale", t.scale) })
                }
            })
        }
        AtomicFiles.write(file(landscape), (Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), json) + "\n").toByteArray(Charsets.UTF_8))
    }

    fun reset(landscape: Boolean) {
        file(landscape).delete()
    }
}
