// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import com.pocketverse.cheats.script.api.ScriptCheatProtocol
import com.pocketverse.cheats.script.api.ScriptCheatStore
import com.pocketverse.cheats.script.api.ScriptEngine
import com.pocketverse.feature.cheats.api.ScriptCheatsController
import com.pocketverse.feature.cheats.api.ScriptCheatsScreen

/**
 * The cheat screen of a script game (RPG Maker, Ren'Py). It runs in the main process, opened from the library or from
 * the pause menu of the running game (which lives in another process); either way it edits the game's own
 * `cheats/script-cheats.json` and publishes the list, which a running game reads within about a second.
 */
class ScriptCheatsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val library = (application as PocketverseApp).library.getOrNull()
        val folder = intent.getStringExtra(EXTRA_FOLDER)?.let { name -> runCatching { library?.folder(name) }.getOrNull() }
        val engine = folder?.let {
            try {
                when (it.readMeta().engine.id) {
                    "mkxp-z" -> ScriptEngine.RGSS
                    "renpy" -> ScriptEngine.RENPY
                    else -> null
                }
            } catch (e: Exception) {
                Log.w(TAG, "cannot read ${it.name}", e)
                null
            }
        }
        if (folder == null || engine == null) {
            finish()
            return
        }
        val controller = ScriptCheatsController(ScriptCheatStore(folder.cheats), ScriptCheatProtocol(folder.engine), engine).also { it.load() }
        setContent { MaterialTheme { ScriptCheatsScreen(controller, onClose = { finish() }) } }
    }

    companion object {
        private const val TAG = "ScriptCheats"
        private const val EXTRA_FOLDER = "folder"

        fun intent(context: Context, folderName: String): Intent =
            Intent(context, ScriptCheatsActivity::class.java).putExtra(EXTRA_FOLDER, folderName)
    }
}
