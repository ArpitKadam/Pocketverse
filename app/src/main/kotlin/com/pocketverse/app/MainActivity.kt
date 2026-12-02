// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.app

import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pocketverse.core.model.api.UiOrientation
import com.pocketverse.feature.library.api.HomeEntry
import com.pocketverse.feature.library.api.HomeScreen
import com.pocketverse.feature.library.api.LibraryActions
import com.pocketverse.feature.library.api.LibraryKind
import com.pocketverse.feature.library.api.LibraryUiState
import com.pocketverse.feature.library.api.LibraryViewModel
import com.pocketverse.feature.library.api.ModeLibraryScreen
import com.pocketverse.feature.library.api.of
import com.pocketverse.feature.library.importing.AndroidImportRunner
import com.pocketverse.feature.library.importing.ImportDialogs
import com.pocketverse.feature.library.importing.ImportRequest
import com.pocketverse.feature.library.importing.ImportViewModel
import com.pocketverse.feature.settings.api.GameOverridesStore
import com.pocketverse.feature.settings.api.SettingsController
import com.pocketverse.feature.settings.api.SettingsScreen
import com.pocketverse.feature.settings.api.SettingsStore
import com.pocketverse.ui.theme_api.api.PocketverseTheme
import com.pocketverse.ui.theme_pc.api.PcTheme
import java.io.File

/** Where the library screens are. The home screen picks the kind, and the kind picks the mode (`PHASE6_ANSWERS.md`). */
private sealed interface Screen {
    data object Home : Screen
    data class Library(val kind: LibraryKind) : Screen
    data class Settings(val from: Screen) : Screen
    data class GameSettings(val folderName: String, val title: String, val from: Screen) : Screen
}

class MainActivity : ComponentActivity() {
    private var importViewModel: ImportViewModel? = null
    private var libraryViewModel: LibraryViewModel? = null

    // The system pickers. Android returns a content URI we may read once; the import copies from it right away.
    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { importViewModel?.controller?.start(ImportRequest.File(it)) }
    }
    // DS boot files: the player's own dumps, copied into <library>/.system (never bundled).
    private var bootMessage by mutableStateOf<String?>(null)
    private var bootVersion by mutableStateOf(0)
    private val pickBootFiles = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        val lib = (application as PocketverseApp).library.getOrNull() ?: return@registerForActivityResult
        val files = com.pocketverse.feature.settings.api.BootFiles(File(lib.root, ".system"))
        bootMessage = uris.joinToString(" ") { uri ->
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
            try {
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                files.import(name, bytes).message
            } catch (e: java.io.IOException) {
                "$name could not be read."
            }
        }.ifEmpty { null }
        bootVersion++
    }
    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        uri?.let { importViewModel?.controller?.start(ImportRequest.Folder(it)) }
    }

    override fun onStart() {
        super.onStart()
        // Back from a game: play time and last played have changed.
        libraryViewModel?.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as PocketverseApp
        val library = app.library
        val isDebuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        val appVersion = packageManager.getPackageInfo(packageName, 0).versionName ?: "0"
        val settingsStore = SettingsStore(File(filesDir, "settings.json"))

        val libraryVm = library.getOrNull()?.let { lib ->
            val factory = viewModelFactory {
                initializer {
                    val stub: (suspend () -> Unit)? = if (isDebuggable) ({ DebugImportStub.add(lib) }) else null
                    LibraryViewModel(app.index, lib, stub)
                }
            }
            ViewModelProvider(this, factory)[LibraryViewModel::class.java]
        }
        libraryViewModel = libraryVm
        val importVm = library.getOrNull()?.let { lib ->
            val factory = viewModelFactory {
                initializer { ImportViewModel(AndroidImportRunner(app, lib, appVersion)) { libraryVm?.refresh() } }
            }
            ViewModelProvider(this, factory)[ImportViewModel::class.java]
        }
        importViewModel = importVm

        setContent {
            var settings by remember { mutableStateOf(settingsStore.load()) }
            var screen by remember { mutableStateOf<Screen>(Screen.Home) }
            // The library keeps its own orientation, whatever a game did (it only ever follows this setting).
            LaunchedEffect(settings.libraryOrientation) {
                requestedOrientation = when (settings.libraryOrientation) {
                    UiOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    UiOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    UiOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
            val here = screen
            BackHandler(enabled = here !is Screen.Home) {
                screen = when (here) {
                    is Screen.Library -> Screen.Home
                    is Screen.Settings -> here.from
                    is Screen.GameSettings -> here.from
                    Screen.Home -> Screen.Home
                }
            }
            // Home and settings wear the neutral dark look; a library wears its kind's mode.
            val neutral = PcTheme.Night
            val kindOfScreen = (here as? Screen.Library)?.kind
            val mode = if (kindOfScreen != null) ThemeSelection.forKind(this, kindOfScreen, settings) else neutral
            PocketverseTheme(mode, accessibility = settings.accessibility) {
                if (libraryVm == null || importVm == null) {
                    ModeLibraryScreen(
                        state = LibraryUiState(loading = false, error = library.exceptionOrNull()?.message),
                        kind = LibraryKind.GBA,
                        actions = LibraryActions(onPlay = {}),
                    )
                } else {
                    val state by libraryVm.uiState.collectAsStateWithLifecycle()
                    val importState by importVm.controller.state.collectAsStateWithLifecycle()
                    when (here) {
                        Screen.Home -> HomeScreen(
                            entries = LibraryKind.entries.map { HomeEntry(it, ThemeSelection.accent(this, it, settings), state.games.of(it).size) },
                            onOpen = { screen = Screen.Library(it) },
                            onSettings = { screen = Screen.Settings(Screen.Home) },
                        )
                        is Screen.Library -> ModeLibraryScreen(
                            state = state,
                            kind = here.kind,
                            actions = LibraryActions(
                                onPlay = { startActivity(PlayerActivity.intent(this@MainActivity, it.folderName)) },
                                onDelete = libraryVm::deleteGame,
                                onCheats = { startActivity(ScriptCheatsActivity.intent(this@MainActivity, it.folderName)) },
                                onGameSettings = { screen = Screen.GameSettings(it.folderName, it.title, here) },
                                onImportFile = { pickFile.launch(arrayOf("*/*")) },
                                onImportFolder = { pickFolder.launch(null) },
                                onSettings = { screen = Screen.Settings(here) },
                                onHome = { screen = Screen.Home },
                            ),
                        )
                        is Screen.Settings -> {
                            val controller = remember(here) { SettingsController(settingsStore) { settings = it } }
                            val libRoot = library.getOrNull()?.root
                            val boot = libRoot?.let { root ->
                                // Re-read after each import (bootVersion changes).
                                val statuses = remember(bootVersion) { com.pocketverse.feature.settings.api.BootFiles(File(root, ".system")).status() }
                                com.pocketverse.feature.settings.api.BootFilesSection(statuses, bootMessage) { pickBootFiles.launch(arrayOf("*/*")) }
                            }
                            SettingsScreen(controller, ThemeSelection.gbaOptions, ThemeSelection.pcOptions, onClose = { screen = here.from }, versionText = appVersion, bootFiles = boot)
                        }
                        is Screen.GameSettings -> {
                            val folder = library.getOrNull()?.folder(here.folderName)
                            if (folder == null) screen = here.from else {
                                val controller = remember(here) { SettingsController(settingsStore, GameOverridesStore(File(folder.root, "settings.json"))) }
                                SettingsScreen(controller, ThemeSelection.gbaOptions, ThemeSelection.pcOptions, onClose = { screen = here.from }, title = here.title)
                            }
                        }
                    }
                    ImportDialogs(
                        state = importState,
                        onCancel = importVm.controller::cancel,
                        onChoose = importVm.controller::choose,
                        onPassword = importVm.controller::submitPassword,
                        onDismiss = importVm.controller::dismiss,
                    )
                }
            }
        }
    }
}
