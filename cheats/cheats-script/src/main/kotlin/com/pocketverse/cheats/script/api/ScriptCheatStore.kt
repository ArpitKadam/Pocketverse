// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.script.api

import com.pocketverse.core.common.api.AtomicFiles
import java.io.File
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** The file cannot be used (not JSON, or from a newer version). It is left alone on disk. */
class ScriptCheatFileException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Cheats read from the file; [skipped] describes entries that were damaged and left out. */
data class LoadedScriptCheats(val cheats: List<ScriptCheat>, val skipped: List<String>)

/**
 * A script game's cheat list: `script-cheats.json` in the game's `cheats/` folder (`{ "schemaVersion": 1,
 * "cheats": [...] }`). Saves are atomic. Cartridge cheats (`cheats.json`) are a different file and format.
 */
class ScriptCheatStore(private val dir: File) {
    private val file get() = File(dir, FILE_NAME)

    fun load(): LoadedScriptCheats = if (file.isFile) decode(file.readText(Charsets.UTF_8)) else LoadedScriptCheats(emptyList(), emptyList())

    fun save(cheats: List<ScriptCheat>) {
        dir.mkdirs()
        AtomicFiles.write(file, encode(cheats).toByteArray(Charsets.UTF_8))
    }

    companion object {
        const val FILE_NAME = "script-cheats.json"
        const val SCHEMA_VERSION = 1
        private val json = Json { prettyPrint = true; prettyPrintIndent = "  " }

        fun encode(cheats: List<ScriptCheat>): String {
            val root = buildJsonObject {
                put("schemaVersion", SCHEMA_VERSION)
                putJsonArray("cheats") {
                    cheats.forEach { c ->
                        add(buildJsonObject {
                            put("id", c.id)
                            put("name", c.name)
                            put("kind", c.kind.wire)
                            put("mode", c.mode.wire)
                            put("a", c.a)
                            put("b", c.b)
                            put("enabled", c.enabled)
                        })
                    }
                }
            }
            return json.encodeToString(JsonObject.serializer(), root) + "\n"
        }

        fun decode(text: String): LoadedScriptCheats {
            val root = try {
                json.parseToJsonElement(text) as? JsonObject ?: throw ScriptCheatFileException("script-cheats.json is not a JSON object")
            } catch (e: SerializationException) {
                throw ScriptCheatFileException("script-cheats.json is not valid JSON: ${e.message}", e)
            }
            val version = (root["schemaVersion"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
                ?: throw ScriptCheatFileException("schemaVersion is missing")
            if (version > SCHEMA_VERSION) throw ScriptCheatFileException("script-cheats.json was written by a newer version (schema $version)")
            val list = root["cheats"] as? JsonArray ?: throw ScriptCheatFileException("cheats is missing")
            val cheats = ArrayList<ScriptCheat>()
            val skipped = ArrayList<String>()
            list.forEachIndexed { index, element ->
                val o = element as? JsonObject
                fun str(key: String) = (o?.get(key) as? JsonPrimitive)?.contentOrNull
                val kind = ScriptCheatKind.entries.firstOrNull { it.wire == str("kind") }
                val mode = ScriptCheatMode.entries.firstOrNull { it.wire == str("mode") }
                val id = str("id")
                if (o == null || id.isNullOrBlank() || kind == null || mode == null) {
                    skipped += "entry ${index + 1} is not a cheat this version knows"
                } else {
                    cheats += ScriptCheat(
                        id = id, name = str("name").orEmpty().ifBlank { kind.wire }, kind = kind, mode = mode,
                        a = str("a").orEmpty(), b = str("b").orEmpty(),
                        enabled = (o["enabled"] as? JsonPrimitive)?.booleanOrNull ?: false,
                    )
                }
            }
            return LoadedScriptCheats(cheats, skipped)
        }
    }
}
