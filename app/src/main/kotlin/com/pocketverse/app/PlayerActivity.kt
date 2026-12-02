// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.app

import com.pocketverse.core.model.api.Platform
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pocketverse.core.model.api.PlayStats
import com.pocketverse.core.storage.api.GameFolder
import com.pocketverse.engine.api.api.EngineLaunchRequest
import com.pocketverse.engine.api.api.EngineResult
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.libretro.api.LibretroEngineProvider
import com.pocketverse.engine.mkxp.api.MkxpLauncher
import com.pocketverse.engine.renpy.api.RenpyLauncher
import com.pocketverse.cheats.core.api.CheatStore
import com.pocketverse.feature.cheats.api.CheatsController
import com.pocketverse.feature.cheats.api.CheatsScreen
import com.pocketverse.feature.player.api.PlayerController
import com.pocketverse.feature.player.api.PlayerScreen
import java.io.File
import java.time.Instant

/**
 * Plays one game from the library. Runs in the main process for now; the one-process-per-engine split in
 * `docs/architecture/MODULE_MAP.md` (change 5) is validated in Phase 5, when script engines arrive.
 */
class PlayerActivity : ComponentActivity() {
    private var controller: PlayerController? = null
    private var folder: GameFolder? = null
    private var recorded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val library = (application as PocketverseApp).library.getOrNull()
        val gameFolder = intent.getStringExtra(EXTRA_FOLDER)?.let { name -> runCatching { library?.folder(name) }.getOrNull() }
        if (gameFolder == null) {
            finish()
            return
        }
        folder = gameFolder
        val record = try {
            gameFolder.readMeta()
        } catch (e: Exception) {
            Log.w(TAG, "cannot read ${gameFolder.name}", e)
            finish()
            return
        }

        if (record.platform == Platform.RPGMAKER_MV) {
            // Deferred (docs/architecture/MV_DECISION.md): say so plainly instead of an emulator error.
            android.widget.Toast.makeText(this, R.string.unsupported_rpgmaker_mv, android.widget.Toast.LENGTH_LONG).show()
            finish()
            return
        }

        if (record.engine.id == "mkxp-z") {
            // RPG Maker games run in their own activity and process, not inside this screen.
            val paths = GamePaths(gameFolder.game, gameFolder.save, gameFolder.state, gameFolder.autostate, gameFolder.cheats, gameFolder.engine)
            startActivity(MkxpLauncher.intent(this, record, paths, cheatsScreen = ScriptCheatsActivity.intent(this, gameFolder.name)))
            finish()
            return
        }

        if (record.engine.id == "renpy") {
            val paths = GamePaths(gameFolder.game, gameFolder.save, gameFolder.state, gameFolder.autostate, gameFolder.cheats, gameFolder.engine)
            startActivity(RenpyLauncher.intent(this, paths, cheatsScreen = ScriptCheatsActivity.intent(this, gameFolder.name)))
            finish()
            return
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        val paths = GamePaths(gameFolder.game, gameFolder.save, gameFolder.state, gameFolder.autostate, gameFolder.cheats, gameFolder.engine, system = File(gameFolder.root.parentFile, ".system"))
        val player = PlayerController(LibretroEngineProvider(this), EngineLaunchRequest(record, paths))
        // The saved cheats are handed to the player before it starts, so they run from the first frame.
        val backend = cheatBackendFor(record.platform)
        val cheats = backend?.let { CheatsController(CheatStore(gameFolder.cheats), it, player::setCheatCodes).also { c -> c.load() } }
        // Load before the screen exists: the engine's view has to be created before Compose attaches it.
        player.start()
        controller = player

        // The game plays in its platform's mode, with the pad opacity from the settings (global, or this game's own).
        val appSettings = com.pocketverse.feature.settings.api.SettingsStore(File(filesDir, "settings.json")).load()
        val effective = com.pocketverse.feature.settings.api.GameOverridesStore(File(gameFolder.root, "settings.json")).load().applyTo(appSettings)
        val mode = ThemeSelection.forPlatform(this, record.platform, appSettings).withPadOpacity(effective.padOpacityPercent)
        setContent {
            com.pocketverse.ui.theme_api.api.PocketverseTheme(mode, accessibility = appSettings.accessibility) {
                PlayerScreen(
                    player,
                    onClose = ::endSession,
                    cheats = if (cheats != null && backend != null) { onClose -> CheatsScreen(cheats, backend, onClose) } else null,
                    dsScreens = when (appSettings.dsLayout) { "stacked" -> com.pocketverse.feature.player.api.DsScreens.STACKED; "auto" -> com.pocketverse.feature.player.api.DsScreens.AUTO; else -> com.pocketverse.feature.player.api.DsScreens.SIDE_BY_SIDE },
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        controller?.onHostPause()
    }

    override fun onResume() {
        super.onResume()
        controller?.onHostResume()
    }

    override fun onDestroy() {
        // Covers the system closing the screen (not only the Exit menu item): the game is saved and released.
        controller?.let { record(it.finish()) }
        controller = null
        super.onDestroy()
    }

    private fun endSession() {
        controller?.let { record(it.finish()) }
        finish()
    }

    /** Adds this session to the game's play time and launch count in `meta.json`. */
    private fun record(result: EngineResult?) {
        val gameFolder = folder
        if (recorded || result == null || gameFolder == null) return
        recorded = true
        try {
            val meta = gameFolder.readMeta()
            val old = meta.stats ?: PlayStats()
            gameFolder.writeMeta(
                meta.copy(stats = PlayStats(old.playTimeSeconds + result.playTimeMillis / 1000, Instant.now(), old.launchCount + 1)),
            )
        } catch (e: Exception) {
            Log.w(TAG, "could not record play time for ${gameFolder.name}", e)
        }
    }

    companion object {
        private const val TAG = "PlayerActivity"
        private const val EXTRA_FOLDER = "folder"

        fun intent(context: Context, folderName: String): Intent =
            Intent(context, PlayerActivity::class.java).putExtra(EXTRA_FOLDER, folderName)
    }
}
