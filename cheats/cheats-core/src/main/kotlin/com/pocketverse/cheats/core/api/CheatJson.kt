// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.core.api

import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CheatOrigin
import com.pocketverse.core.model.api.CheatOriginKind
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.GameKey
import com.pocketverse.core.model.api.Platform
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** The cheat file cannot be used (not JSON, or written by a newer version). Nothing is overwritten in that case. */
class CheatFileException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Cheats read from `cheats.json`; [skipped] describes entries that were damaged and left out. */
data class LoadedCheats(val cheats: List<CheatEntry>, val skipped: List<String>)

/** Reads and writes `cheats.json` v1: `{ "schemaVersion": 1, "cheats": [ ... ] }`. */
object CheatJson {
    const val SCHEMA_VERSION = 1

    private val json = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    fun encode(cheats: List<CheatEntry>): String {
        val root = buildJsonObject {
            put("schemaVersion", SCHEMA_VERSION)
            putJsonArray("cheats") { cheats.forEach { add(entry(it)) } }
        }
        return json.encodeToString(JsonObject.serializer(), root) + "\n"
    }

    fun decode(text: String): LoadedCheats {
        val root = try {
            json.parseToJsonElement(text) as? JsonObject ?: throw CheatFileException("cheats.json is not a JSON object")
        } catch (e: SerializationException) {
            throw CheatFileException("cheats.json is not valid JSON: ${e.message}", e)
        }
        val version = (root["schemaVersion"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            ?: throw CheatFileException("schemaVersion is missing")
        if (version > SCHEMA_VERSION) throw CheatFileException("cheats.json was written by a newer version (schema $version)")
        if (version < 1) throw CheatFileException("schemaVersion must be 1 or more")
        val list = root["cheats"] as? JsonArray ?: throw CheatFileException("cheats is missing")
        val cheats = ArrayList<CheatEntry>()
        val skipped = ArrayList<String>()
        list.forEachIndexed { index, element ->
            try {
                cheats += parse(element)
            } catch (e: IllegalArgumentException) {
                skipped += "entry ${index + 1}: ${e.message}"
            }
        }
        return LoadedCheats(cheats, skipped)
    }

    private fun entry(c: CheatEntry): JsonObject = buildJsonObject {
        put("id", c.id)
        put("name", c.name)
        put("platform", c.platform.id)
        put("format", c.format.id)
        put("enabled", c.enabled)
        putJsonArray("rawLines") { c.rawLines.forEach { add(JsonPrimitive(it)) } }
        if (c.notes.isNotEmpty()) put("notes", c.notes)
        put("origin", buildJsonObject {
            put("kind", c.origin.kind.id)
            c.origin.file?.let { put("file", it) }
            c.origin.importer?.let { put("importer", it) }
        })
        c.folder?.let { put("folder", it) }
        c.gameKey?.let { key ->
            put("gameKey", buildJsonObject {
                put("gameCode", key.gameCode)
                key.checksum?.let { put("checksum", it) }
            })
        }
    }

    private fun parse(element: JsonElement): CheatEntry {
        val o = element as? JsonObject ?: throw IllegalArgumentException("not an object")
        fun str(key: String) = (o[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull
        val platform = Platform.fromId(str("platform") ?: "") ?: throw IllegalArgumentException("unknown platform")
        val lines = (o["rawLines"] as? JsonArray)?.map { (it as? JsonPrimitive)?.contentOrNull ?: throw IllegalArgumentException("bad line") }
            ?: throw IllegalArgumentException("rawLines is missing")
        val origin = (o["origin"] as? JsonObject)?.let {
            CheatOrigin(
                CheatOriginKind.fromId((it["kind"] as? JsonPrimitive)?.contentOrNull ?: "") ?: CheatOriginKind.USER,
                (it["file"] as? JsonPrimitive)?.contentOrNull,
                (it["importer"] as? JsonPrimitive)?.contentOrNull,
            )
        } ?: CheatOrigin.USER_ENTERED
        val key = (o["gameKey"] as? JsonObject)?.let {
            GameKey((it["gameCode"] as? JsonPrimitive)?.contentOrNull ?: throw IllegalArgumentException("gameKey without gameCode"), (it["checksum"] as? JsonPrimitive)?.contentOrNull)
        }
        return CheatEntry(
            id = str("id") ?: throw IllegalArgumentException("id is missing"),
            name = str("name") ?: "",
            platform = platform,
            format = CodeFormat.fromId(str("format") ?: "") ?: CodeFormat.AUTO,
            rawLines = lines,
            enabled = (o["enabled"] as? JsonPrimitive)?.booleanOrNull ?: false,
            notes = str("notes") ?: "",
            origin = origin,
            folder = str("folder"),
            gameKey = key,
        )
    }
}
