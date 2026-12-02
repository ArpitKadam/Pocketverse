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
import androidx.compose.animation.togetherWith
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
private fun depth(s: Screen): Int = when (s) { Screen.Home -> 0; is Screen.Library -> 1; is Screen.Settings -> 2; is Screen.GameSettings -> 2 }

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
    // PC extras: export a game as a package, import a package, apply a patch archive.
    private var exporting: String? = null
    private var patching: String? = null
    private val createPackage = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        val name = exporting ?: return@registerForActivityResult
        exporting = null
        val folder = (application as PocketverseApp).library.getOrNull()?.folder(name)
        if (uri == null || folder == null) return@registerForActivityResult
        background("Exported") { contentResolver.openOutputStream(uri)!!.use { com.pocketverse.core.storage.api.GamePackages.export(folder, it) } }
    }
    private val pickPackage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val lib = (application as PocketverseApp).library.getOrNull() ?: return@registerForActivityResult
        if (uri == null) return@registerForActivityResult
        background("Package imported") {
            contentResolver.openInputStream(uri)!!.use { com.pocketverse.core.storage.api.GamePackages.import(lib, it) }
            runOnUiThread { libraryViewModel?.refresh() }
        }
    }
    private val pickPatch = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val name = patching ?: return@registerForActivityResult
        patching = null
        val folder = (application as PocketverseApp).library.getOrNull()?.folder(name)
        if (uri == null || folder == null) return@registerForActivityResult
        val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        background(null) {
            val r = contentResolver.openInputStream(uri)!!.use { com.pocketverse.core.storage.api.GamePackages.applyPatch(folder, it, stamp) }
            toast("Patch applied: ${r.replaced} replaced, ${r.added} added" + (if (r.backup != null) " (originals saved in the game's engine folder)" else ""))
        }
    }

    // A cover: the player picks a picture; it is shrunk and kept as the game's own art/cover.png.
    private var coverFor: String? = null
    /** Bumped when a cover is saved; the cover lookup reads it, so the cards that show covers redraw. */
    private var coverTick by androidx.compose.runtime.mutableIntStateOf(0)
    private val pickCover = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val name = coverFor ?: return@registerForActivityResult
        coverFor = null
        val folder = (application as PocketverseApp).library.getOrNull()?.folder(name)
        if (uri == null || folder == null) return@registerForActivityResult
        background(null) {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (bytes != null) android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bytes == null || bounds.outWidth <= 0) { toast("That file is not a picture."); return@background }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 512) sample *= 2
            val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
            if (bitmap == null) { toast("That picture could not be read."); return@background }
            val target = File(folder.root, "art/cover.png").apply { parentFile?.mkdirs() }
            target.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            runOnUiThread { coverTick++ }
        }
    }

    // Old saves: the player picks files from John GBA Lite, MelonDS or JoiPlay; they are copied in, never moved.
    private var migrating: String? = null
    private val pickOldSaves = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        val name = migrating ?: return@registerForActivityResult
        migrating = null
        val folder = (application as PocketverseApp).library.getOrNull()?.folder(name)
        if (uris.isEmpty() || folder == null) return@registerForActivityResult
        val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        background(null) {
            val staging = File(cacheDir, "migration-$stamp").apply { mkdirs() }
            try {
                val files = uris.mapIndexed { i, uri ->
                    val display = contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                        ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file$i"
                    val copy = File(staging, "$i-" + display.replace(Regex("[^A-Za-z0-9._ -]"), "_"))
                    contentResolver.openInputStream(uri)?.use { input -> copy.outputStream().use { input.copyTo(it) } }
                    com.pocketverse.core.storage.api.SourceFile(display, copy)
                }
                val plan = com.pocketverse.core.storage.api.SaveMigration.plan(files, folder.readMeta())
                val done = com.pocketverse.core.storage.api.SaveMigration.apply(plan, folder, stamp)
                val skipped = plan.skipped.joinToString(" ") { "${it.name}: ${it.reason}" }
                toast(if (done.copied == 0) "Nothing was imported. $skipped" else "Imported ${done.copied} file(s)." + (if (done.replacedKept > 0) " The ones they replaced are kept in the game's engine folder." else "") + (if (skipped.isNotEmpty()) " Left out: $skipped" else ""))
            } finally {
                staging.deleteRecursively()
            }
        }
    }

    /** Runs [work] off the main thread and tells the player how it went; a package error is shown in its own words. */
    private fun background(done: String?, work: () -> Unit) {
        kotlin.concurrent.thread {
            try {
                work()
                if (done != null) toast(done)
            } catch (e: com.pocketverse.core.storage.api.PackageException) {
                toast(e.message ?: "That did not work.")
            } catch (e: com.pocketverse.core.storage.api.GameAlreadyInLibrary) {
                toast("That game is already in the library.")
            } catch (e: java.io.IOException) {
                toast("That did not work: ${e.message}")
            }
        }
    }

    private fun toast(text: String) = runOnUiThread { android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show() }

    private fun pinShortcut(folderName: String, title: String) {
        val sm = getSystemService(android.content.pm.ShortcutManager::class.java)
        if (sm == null || !sm.isRequestPinShortcutSupported) {
            toast("This launcher cannot pin shortcuts.")
            return
        }
        val intent = PlayerActivity.intent(this, folderName).setAction(android.content.Intent.ACTION_VIEW)
        val info = android.content.pm.ShortcutInfo.Builder(this, "game-$folderName")
            .setShortLabel(title.take(24)).setIntent(intent)
            .setIcon(android.graphics.drawable.Icon.createWithResource(this, applicationInfo.icon)).build()
        sm.requestPinShortcut(info, null)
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
            var pathDialog by remember { mutableStateOf<String?>(null) }
            var renaming by remember { mutableStateOf<com.pocketverse.core.database.api.GameEntry?>(null) }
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
                    // Screens fade and slide in about 250 ms (measured on the reference apps: 200 to 400 ms, see ANIMATIONS_MEASURED.md).
                    androidx.compose.animation.AnimatedContent(
                        targetState = here,
                        transitionSpec = {
                            val deeper = depth(targetState) > depth(initialState)
                            val slide = { w: Int -> if (deeper) w / 12 else -w / 12 }
                            (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(250)) + androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(250), slide))
                                .let { enter -> enter togetherWith (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150))) }
                        },
                        label = "screens",
                    ) { shown ->
                    when (shown) {
                        Screen.Home -> HomeScreen(
                            entries = LibraryKind.entries.map { HomeEntry(it, ThemeSelection.accent(this@MainActivity, it, settings), state.games.of(it).size) },
                            onOpen = { screen = Screen.Library(it) },
                            onSettings = { screen = Screen.Settings(Screen.Home) },
                        )
                        is Screen.Library -> ModeLibraryScreen(
                            state = state,
                            kind = shown.kind,
                            actions = LibraryActions(
                                onPlay = { startActivity(PlayerActivity.intent(this@MainActivity, it.folderName)) },
                                onDelete = libraryVm::deleteGame,
                                onCheats = { startActivity(ScriptCheatsActivity.intent(this@MainActivity, it.folderName)) },
                                onGameSettings = { screen = Screen.GameSettings(it.folderName, it.title, shown) },
                                onImportFile = { pickFile.launch(arrayOf("*/*")) },
                                onImportFolder = { pickFolder.launch(null) },
                                onSettings = { screen = Screen.Settings(shown) },
                                onRefresh = libraryVm::refresh,
                                onRename = { renaming = it },
                                onSetCover = { coverFor = it.folderName; pickCover.launch(arrayOf("image/*")) },
                                appVersion = appVersion,
                                coverOf = { g -> coverTick; library.getOrNull()?.folder(g.folderName)?.root?.let { r -> listOf("art/cover.png", "autostate/auto.png", "engine/last-frame.png").map { File(r, it) }.firstOrNull { it.isFile } } },
                                onHome = { screen = Screen.Home },
                                onOpenFolder = { pathDialog = library.getOrNull()?.folder(it.folderName)?.root?.path },
                                onExport = { exporting = it.folderName; createPackage.launch(it.title.replace(Regex("[^A-Za-z0-9 ._-]"), "_") + ".pocketverse.zip") },
                                onShortcut = { pinShortcut(it.folderName, it.title) },
                                onPatch = { patching = it.folderName; pickPatch.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                                onMigrate = { migrating = it.folderName; pickOldSaves.launch(arrayOf("*/*")) },
                                onImportPackage = { pickPackage.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                            ),
                        )
                        is Screen.Settings -> {
                            val controller = remember(shown) { SettingsController(settingsStore) { settings = it } }
                            val libRoot = library.getOrNull()?.root
                            val boot = libRoot?.let { root ->
                                // Re-read after each import (bootVersion changes).
                                val statuses = remember(bootVersion) { com.pocketverse.feature.settings.api.BootFiles(File(root, ".system")).status() }
                                com.pocketverse.feature.settings.api.BootFilesSection(statuses, bootMessage) { pickBootFiles.launch(arrayOf("*/*")) }
                            }
                            SettingsScreen(controller, ThemeSelection.gbaOptions, ThemeSelection.pcOptions, onClose = { screen = shown.from }, versionText = appVersion, bootFiles = boot)
                        }
                        is Screen.GameSettings -> {
                            val folder = library.getOrNull()?.folder(shown.folderName)
                            if (folder == null) screen = shown.from else {
                                val controller = remember(shown) { SettingsController(settingsStore, GameOverridesStore(File(folder.root, "settings.json"))) }
                                SettingsScreen(controller, ThemeSelection.gbaOptions, ThemeSelection.pcOptions, onClose = { screen = shown.from }, title = shown.title)
                            }
                        }
                    }
                    }
                    renaming?.let { game ->
                        var text by remember(game.folderName) { mutableStateOf(game.title) }
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { renaming = null },
                            title = { androidx.compose.material3.Text("Rename") },
                            text = { androidx.compose.material3.OutlinedTextField(text, { text = it }, singleLine = true) },
                            confirmButton = {
                                androidx.compose.material3.TextButton(
                                    enabled = text.isNotBlank(),
                                    onClick = {
                                        val folder = library.getOrNull()?.folder(game.folderName)
                                        val title = text.trim()
                                        renaming = null
                                        if (folder != null) background(null) { folder.writeMeta(folder.readMeta().copy(title = title)); runOnUiThread { libraryVm.refresh() } }
                                    },
                                ) { androidx.compose.material3.Text("Rename") }
                            },
                            dismissButton = { androidx.compose.material3.TextButton(onClick = { renaming = null }) { androidx.compose.material3.Text("Cancel") } },
                        )
                    }
                    pathDialog?.let { p ->
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { pathDialog = null },
                            title = { androidx.compose.material3.Text("Game folder") },
                            text = { androidx.compose.material3.Text(p) },
                            confirmButton = {
                                androidx.compose.material3.TextButton(onClick = {
                                    (getSystemService(android.content.ClipboardManager::class.java)).setPrimaryClip(android.content.ClipData.newPlainText("path", p))
                                    pathDialog = null
                                }) { androidx.compose.material3.Text("Copy path") }
                            },
                            dismissButton = { androidx.compose.material3.TextButton(onClick = { pathDialog = null }) { androidx.compose.material3.Text("Close") } },
                        )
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
