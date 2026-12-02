// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.mkxp.api

import com.pocketverse.cheats.script.api.ScriptCheatProtocol
import com.pocketverse.cheats.script.api.ScriptEngine
import com.pocketverse.cheats.script.api.ScriptPacks
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.compat.api.PatchEngine
import com.pocketverse.engine.compat.api.PatchList
import com.pocketverse.engine.compat.api.WindowsShim
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The folder the engine process starts in, and the config file mkxp-z reads from it. */
data class MkxpLaunch(val workDir: File, val configFile: File)

/**
 * Writes the files mkxp-z needs for one RPG Maker game into the game's generated folder (`paths.engine/mkxp`), never
 * into `game/` (`MODULE_MAP.md` change 4): `mkxp.json`, a Ruby prelude, the per-game patch list and the `UserData`
 * folders. The engine process starts with that folder as its working directory, where mkxp-z looks for `mkxp.json`
 * (`src/config.cpp`: `CONF_FILE`).
 *
 * What is **not** done here, and not yet known: where an RPG Maker XP game's own `Save1.rxdata` goes (mkxp-z changes
 * into `gameFolder`, so a relative write lands in `game/`), and the engine-side hook that applies the patch list.
 * Both need a running mkxp-z (`docs/architecture/MKXP_HOST.md`).
 */
object MkxpLaunchFiles {
    const val WORK_DIR = "mkxp"
    const val CHEAT_PACK = "pocketverse_cheats.rb"

    /** `rgss1`, `rgss2`, `rgss3` as the importer names them, to mkxp-z's `rgssVersion`; anything else lets mkxp-z decide (0). */
    fun rgssVersion(variant: String?): Int = when (variant) {
        "rgss1" -> 1
        "rgss2" -> 2
        "rgss3" -> 3
        else -> 0
    }

    /**
     * @param scriptsDir where the app keeps mkxp-z's preload scripts (the files named in [WindowsShim.preloadScripts]).
     */
    fun prepare(gameId: String, variant: String?, paths: GamePaths, patches: PatchList, scriptsDir: File): MkxpLaunch {
        val work = File(paths.engine, WORK_DIR).apply { mkdirs() }
        val userData = File(work, "UserData")
        File(userData, "AppData").mkdirs()
        File(userData, "Temp").mkdirs()

        val prelude = File(work, "prelude.rb")
        prelude.writeText(WindowsShim.rubyPrelude(WindowsShim.env(userData.path)))
        File(work, "patches.json").writeText(patches.engineJson(PatchEngine.RGSS, gameId))

        // The cheat pack (cheats-script): the saved cheats are published now, so they apply from the first frames.
        val protocol = ScriptCheatProtocol(paths.engine)
        protocol.publishSaved(paths.cheats, ScriptEngine.RGSS)
        val cheatPack = File(work, CHEAT_PACK)
        cheatPack.writeText(ScriptPacks.rgss(protocol, rgssVersion(variant)))

        val scripts = WindowsShim.preloadScripts.map { File(scriptsDir, it.substringAfterLast('/')).path } + prelude.path + cheatPack.path
        val config = File(work, "mkxp.json")
        config.writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), configJson(paths.game.path, variant, scripts)) + "\n")
        return MkxpLaunch(work, config)
    }

    internal fun configJson(gameFolder: String, variant: String?, preloadScripts: List<String>): JsonObject = buildJsonObject {
        put("gameFolder", gameFolder)
        put("rgssVersion", rgssVersion(variant))
        put("preloadScript", buildJsonArray { preloadScripts.forEach { add(JsonPrimitive(it)) } })
        put("pathCache", true)
        // Reset and the settings screen are mkxp-z's own menus; the host's pause menu takes their place.
        put("enableReset", false)
        put("enableSettings", false)
        put("fullscreen", true)
        put("fixedAspectRatio", true)
    }
}
