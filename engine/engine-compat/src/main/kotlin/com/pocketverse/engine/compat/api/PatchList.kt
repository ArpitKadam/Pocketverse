// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.compat.api

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** The script engine a patch is written for. The id is what `patches.json` stores. */
enum class PatchEngine(val id: String) {
    /** RPG Maker XP, VX and VX Ace scripts run by mkxp-z (the patch matches a script's title). */
    RGSS("rgss"),

    /** Ren'Py scripts (the patch matches a file path relative to `game/`). */
    RENPY("renpy");

    companion object {
        fun fromId(id: String): PatchEngine? = entries.firstOrNull { it.id == id }
    }
}

/**
 * One text replacement applied to script source before the engine evaluates it.
 *
 * @param id name shown in logs, unique inside a list.
 * @param games game ids ([com.pocketverse.core.model.api.GameRecord.id]) the patch is for; empty means every game of the engine.
 * @param file script title (RGSS) or path under `game/` (Ren'Py), compared without regard to case and with `\` read as `/`; null means every script.
 * @param find literal text to look for; never empty. Every occurrence is replaced.
 */
data class Patch(
    val id: String,
    val engine: PatchEngine,
    val find: String,
    val replace: String,
    val games: Set<String> = emptySet(),
    val file: String? = null,
    val note: String = "",
) {
    init {
        require(id.isNotBlank()) { "id is empty" }
        require(find.isNotEmpty()) { "find is empty" }
    }

    fun appliesTo(gameId: String) = games.isEmpty() || gameId in games

    fun appliesToFile(name: String) = file == null || normalise(file) == normalise(name)

    private fun normalise(s: String) = s.replace('\\', '/').lowercase()
}

/** The result of patching one script: the new [text] and the ids of the patches that changed it. */
data class PatchResult(val text: String, val applied: List<String>)

/** The patch file cannot be used (not JSON, or written by a newer version). */
class PatchFileException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Patches read from a file; [skipped] describes entries that were damaged and left out. */
data class LoadedPatches(val list: PatchList, val skipped: List<String>)

/**
 * A list of script patches (`patches.json` v1: `{ "schemaVersion": 1, "patches": [ ... ] }`).
 *
 * Patches apply in list order; a patch whose text is not found does nothing. Matching is literal on purpose: the
 * engines that run the patches are Ruby and Python, whose regular-expression dialects differ from each other and
 * from Kotlin's, and a literal match behaves the same everywhere. [apply] is the reference for what the engine-side
 * hook must do; the shared vectors in `PatchListTest` are the check.
 */
class PatchList(val patches: List<Patch>) {
    init {
        val dup = patches.groupBy { it.id }.filterValues { it.size > 1 }.keys
        require(dup.isEmpty()) { "duplicate patch ids: ${dup.joinToString()}" }
    }

    /** The patches that apply to [gameId] on [engine], in order. */
    fun forGame(engine: PatchEngine, gameId: String): List<Patch> = patches.filter { it.engine == engine && it.appliesTo(gameId) }

    /** Applies the matching patches to the script called [file] in game [gameId]. */
    fun apply(engine: PatchEngine, gameId: String, file: String, source: String): PatchResult {
        var text = source
        val applied = ArrayList<String>()
        for (p in forGame(engine, gameId)) {
            if (!p.appliesToFile(file) || !text.contains(p.find)) continue
            text = text.replace(p.find, p.replace)
            applied += p.id
        }
        return PatchResult(text, applied)
    }

    /**
     * The patches for one game as the JSON array the engine-side hook reads: `[{"id", "file"?, "find", "replace"}]`.
     * The engine writes it into its own generated folder, never into `game/`.
     */
    fun engineJson(engine: PatchEngine, gameId: String): String {
        val array = buildJsonArray {
            for (p in forGame(engine, gameId)) add(buildJsonObject {
                put("id", p.id)
                p.file?.let { put("file", it) }
                put("find", p.find)
                put("replace", p.replace)
            })
        }
        return Json.encodeToString(JsonArray.serializer(), array)
    }

    fun encode(): String {
        val root = buildJsonObject {
            put("schemaVersion", SCHEMA_VERSION)
            putJsonArray("patches") {
                patches.forEach { p ->
                    add(buildJsonObject {
                        put("id", p.id)
                        put("engine", p.engine.id)
                        if (p.games.isNotEmpty()) putJsonArray("games") { p.games.sorted().forEach { add(JsonPrimitive(it)) } }
                        p.file?.let { put("file", it) }
                        put("find", p.find)
                        put("replace", p.replace)
                        if (p.note.isNotEmpty()) put("note", p.note)
                    })
                }
            }
        }
        return pretty.encodeToString(JsonObject.serializer(), root) + "\n"
    }

    companion object {
        const val SCHEMA_VERSION = 1

        private val pretty = Json {
            prettyPrint = true
            prettyPrintIndent = "  "
        }

        fun decode(text: String): LoadedPatches {
            val root = try {
                Json.parseToJsonElement(text) as? JsonObject ?: throw PatchFileException("patches.json is not a JSON object")
            } catch (e: SerializationException) {
                throw PatchFileException("patches.json is not valid JSON: ${e.message}", e)
            }
            val version = (root["schemaVersion"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
                ?: throw PatchFileException("schemaVersion is missing")
            if (version > SCHEMA_VERSION) throw PatchFileException("patches.json was written by a newer version (schema $version)")
            if (version < 1) throw PatchFileException("schemaVersion must be 1 or more")
            val array = root["patches"] as? JsonArray ?: throw PatchFileException("patches is missing")
            val good = ArrayList<Patch>()
            val skipped = ArrayList<String>()
            array.forEachIndexed { index, element ->
                try {
                    val p = parse(element)
                    if (good.any { it.id == p.id }) throw IllegalArgumentException("duplicate id ${p.id}")
                    good += p
                } catch (e: IllegalArgumentException) {
                    skipped += "entry ${index + 1}: ${e.message}"
                }
            }
            return LoadedPatches(PatchList(good), skipped)
        }

        private fun parse(element: JsonElement): Patch {
            val o = element as? JsonObject ?: throw IllegalArgumentException("not an object")
            fun str(key: String) = (o[key] as? JsonPrimitive)?.contentOrNull
            val engine = PatchEngine.fromId(str("engine") ?: "") ?: throw IllegalArgumentException("unknown engine")
            val games = (o["games"] as? JsonArray)?.map { (it as? JsonPrimitive)?.contentOrNull ?: throw IllegalArgumentException("bad game id") }?.toSet() ?: emptySet()
            return Patch(
                id = str("id") ?: throw IllegalArgumentException("id is missing"),
                engine = engine,
                find = str("find") ?: throw IllegalArgumentException("find is missing"),
                replace = str("replace") ?: throw IllegalArgumentException("replace is missing"),
                games = games,
                file = str("file"),
                note = str("note") ?: "",
            )
        }
    }
}
