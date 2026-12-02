// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.mkxp.api

import android.content.Context
import android.content.Intent
import com.pocketverse.core.model.api.GameRecord
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.compat.api.PatchList
import com.pocketverse.engine.scripthost.api.ScriptHost
import java.io.File

/**
 * Prepares an RPG Maker game for mkxp-z and builds the intent that starts [MkxpActivity]. [cheatsScreen] opens the game's
 * cheat screen from the pause menu; without it the menu has no Cheats entry.
 */
object MkxpLauncher {
    private const val ASSET_SCRIPTS = "mkxp/scripts/preload"

    /** Writes the generated files for [record] and returns the intent for the engine's own process. */
    fun intent(context: Context, record: GameRecord, paths: GamePaths, patches: PatchList = PatchList(emptyList()), cheatsScreen: Intent? = null): Intent {
        paths.save.mkdirs()
        val launch = MkxpLaunchFiles.prepare(record.id, record.engine.variant, paths, patches, copyScripts(context))
        return Intent(context, MkxpActivity::class.java).putExtra(MkxpActivity.EXTRA_WORK_DIR, launch.workDir.path)
            .apply { if (cheatsScreen != null) putExtra(ScriptHost.EXTRA_CHEATS, cheatsScreen) }
    }

    /** mkxp-z reads its preload scripts by path, so they are copied out of the APK. They are small and rewritten each time. */
    private fun copyScripts(context: Context): File {
        val dir = File(context.filesDir, "mkxp/scripts").apply { mkdirs() }
        for (name in context.assets.list(ASSET_SCRIPTS).orEmpty()) {
            context.assets.open("$ASSET_SCRIPTS/$name").use { input -> File(dir, name).outputStream().use { input.copyTo(it) } }
        }
        return dir
    }
}
