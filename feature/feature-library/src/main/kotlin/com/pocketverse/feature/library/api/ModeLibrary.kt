// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.library.api

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pocketverse.core.database.api.GameEntry
import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.UiMode
import com.pocketverse.ui.theme_api.api.GameMenuStyle
import com.pocketverse.ui.theme_api.api.LibraryChrome
import com.pocketverse.ui.theme_api.api.LibraryLayout
import com.pocketverse.ui.theme_api.api.PocketTheme
import kotlinx.coroutines.launch

/** The three kinds of game the home screen offers. Each opens its own library in its own mode (`PHASE6_ANSWERS.md`). */
enum class LibraryKind(val label: String, val mode: UiMode, val platforms: Set<Platform>) {
    GBA("GBA", UiMode.GBA, setOf(Platform.GBA)),
    NDS("NDS", UiMode.NDS, setOf(Platform.NDS)),
    PC(".exe / PC", UiMode.PC, setOf(Platform.RPGMAKER, Platform.RENPY, Platform.RPGMAKER_MV));

    fun contains(game: GameEntry): Boolean = game.platform in platforms

    companion object {
        fun of(platform: Platform): LibraryKind = entries.first { platform in it.platforms }
    }
}

fun List<GameEntry>.of(kind: LibraryKind): List<GameEntry> = filter(kind::contains)

/** What the library can do with a game. A null action hides its menu entry. */
data class LibraryActions(
    val onPlay: (GameEntry) -> Unit,
    val onDelete: ((GameEntry) -> Unit)? = null,
    val onCheats: ((GameEntry) -> Unit)? = null,
    val onGameSettings: ((GameEntry) -> Unit)? = null,
    val onOpenFolder: ((GameEntry) -> Unit)? = null,
    val onExport: ((GameEntry) -> Unit)? = null,
    val onShortcut: ((GameEntry) -> Unit)? = null,
    val onPatch: ((GameEntry) -> Unit)? = null,
    val onMigrate: ((GameEntry) -> Unit)? = null,
    val onImportPackage: (() -> Unit)? = null,
    val onImportFile: (() -> Unit)? = null,
    val onImportFolder: (() -> Unit)? = null,
    val onSettings: (() -> Unit)? = null,
    val onRefresh: (() -> Unit)? = null,
    val onHome: (() -> Unit)? = null,
)

/** One entry of a game's menu or details screen. */
data class GameAction(val label: String, val tag: String, val run: () -> Unit, val destructive: Boolean = false)

/** The actions a game offers, in the order the reference apps show them. Pure, so it is unit tested. */
fun gameActions(game: GameEntry, a: LibraryActions, askDelete: () -> Unit): List<GameAction> = buildList {
    val script = LibraryKind.of(game.platform) == LibraryKind.PC
    if (script && a.onCheats != null) add(GameAction("Cheats…", LibraryTags.CHEATS, { a.onCheats.invoke(game) }))
    if (a.onGameSettings != null) add(GameAction("Settings…", LibraryTags.GAME_SETTINGS, { a.onGameSettings.invoke(game) }))
    if (script && a.onPatch != null) add(GameAction("Apply patch…", LibraryTags.PATCH, { a.onPatch.invoke(game) }))
    if (script && a.onOpenFolder != null) add(GameAction("Open folder", LibraryTags.OPEN_FOLDER, { a.onOpenFolder.invoke(game) }))
    if (script && a.onExport != null) add(GameAction("Export…", LibraryTags.EXPORT, { a.onExport.invoke(game) }))
    if (script && a.onShortcut != null) add(GameAction("Create shortcut", LibraryTags.SHORTCUT, { a.onShortcut.invoke(game) }))
    if (a.onMigrate != null) add(GameAction("Import old saves…", LibraryTags.MIGRATE, { a.onMigrate.invoke(game) }))
    if (a.onDelete != null) add(GameAction("Delete…", LibraryTags.DELETE, askDelete, destructive = true))
}

/**
 * One kind's library, wearing the active mode: the chrome (a drawer, a toolbar), the layout (a list or a grid of cards),
 * and the game menu (a tap-and-hold menu, a details screen, or a card menu) all come from [PocketTheme.mode].
 */
@Composable
fun ModeLibraryScreen(
    state: LibraryUiState,
    kind: LibraryKind,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
) {
    val mode = PocketTheme.mode
    var details by remember { mutableStateOf<GameEntry?>(null) }
    var confirmDelete by remember { mutableStateOf<GameEntry?>(null) }
    var query by rememberSaveable(stateSaver = QUERY_SAVER) { mutableStateOf(LibraryQuery()) }
    var layoutName by rememberSaveable { mutableStateOf(mode.libraryLayout.name) }
    val layout = LibraryLayout.valueOf(layoutName)
    val tools = Tools(query, { query = it }, layout, { layoutName = it.name })
    val games = state.games.of(kind).query(query)
    val open = details?.let { d -> games.firstOrNull { it.folderName == d.folderName } }

    val body: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            when {
                open != null -> GameDetails(open, actions, onBack = { details = null }, askDelete = { confirmDelete = open })
                else -> Column(Modifier.fillMaxSize()) {
                    Content(state, games, kind, actions, layout, query, onDetails = { details = it }, askDelete = { confirmDelete = it })
                }
            }
            if (open == null && actions.onImportFile != null && actions.onImportFolder != null) {
                ImportFab(actions.onImportFile, actions.onImportFolder, actions.onImportPackage, Modifier.align(Alignment.BottomEnd).padding(16.dp))
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        if (open == null) {
            if (mode.libraryChrome == LibraryChrome.DRAWER) DrawerChrome(kind, actions, tools, body) else {
                TopBar(kind.label, actions, drawer = null, tools)
                body()
            }
        } else {
            body()
        }
    }
    confirmDelete?.let { g ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this game?") },
            text = { Text("“${g.title}” will be removed from this device, together with its saves, save states and cheats. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = null; details = null; actions.onDelete?.invoke(g) }, modifier = Modifier.testTag(LibraryTags.DELETE_CONFIRM)) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }, modifier = Modifier.testTag(LibraryTags.DELETE_CANCEL)) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DrawerChrome(kind: LibraryKind, actions: LibraryActions, tools: Tools, content: @Composable () -> Unit) {
    val colors = PocketTheme.mode.colors
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = Color(colors.drawer.toInt())) {
                Spacer(Modifier.height(24.dp))
                Text(kind.label, Modifier.padding(horizontal = 28.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge, color = Color(colors.onDrawer.toInt()))
                val item = NavigationDrawerItemDefaults.colors(
                    unselectedTextColor = Color(colors.onDrawer.toInt()),
                    selectedTextColor = Color(colors.onDrawer.toInt()),
                    selectedContainerColor = Color(0xFFDCDCDC),
                    unselectedContainerColor = Color.Transparent,
                )
                NavigationDrawerItem(label = { Text("Games") }, selected = true, onClick = { scope.launch { drawer.close() } }, colors = item, modifier = Modifier.padding(horizontal = 12.dp))
                actions.onSettings?.let { NavigationDrawerItem(label = { Text("Settings") }, selected = false, onClick = { scope.launch { drawer.close() }; it() }, colors = item, modifier = Modifier.padding(horizontal = 12.dp).testTag(LibraryTags.DRAWER_SETTINGS)) }
                actions.onHome?.let { NavigationDrawerItem(label = { Text("Back to start") }, selected = false, onClick = { scope.launch { drawer.close() }; it() }, colors = item, modifier = Modifier.padding(horizontal = 12.dp).testTag(LibraryTags.DRAWER_HOME)) }
            }
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(kind.label, actions, drawer = { scope.launch { drawer.open() } }, tools)
            content()
        }
    }
}

/** What the toolbar needs to edit: the search and sort, and the layout. */
private class Tools(val query: LibraryQuery, val onQuery: (LibraryQuery) -> Unit, val layout: LibraryLayout, val onLayout: (LibraryLayout) -> Unit)

private val QUERY_SAVER = listSaver<LibraryQuery, String>(
    save = { listOf(it.search, it.sort.name) },
    restore = { LibraryQuery(it[0], LibrarySort.valueOf(it[1])) },
)

private enum class Glyph { SEARCH, SORT }

/** The toolbar icons are drawn, so no icon font or artwork is needed. */
@Composable
private fun GlyphIcon(glyph: Glyph, tint: Color) {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val line = w * 0.1f
        when (glyph) {
            Glyph.SEARCH -> {
                drawCircle(tint, radius = w * 0.3f, center = Offset(w * 0.42f, w * 0.42f), style = Stroke(line))
                drawLine(tint, Offset(w * 0.65f, w * 0.65f), Offset(w * 0.92f, w * 0.92f), line, StrokeCap.Round)
            }
            Glyph.SORT -> listOf(0.28f to (0.1f to 0.9f), 0.5f to (0.25f to 0.75f), 0.72f to (0.4f to 0.6f)).forEach { (y, x) ->
                drawLine(tint, Offset(w * x.first, w * y), Offset(w * x.second, w * y), line, StrokeCap.Round)
            }
        }
    }
}

/** The three toolbars the reference apps have: GBA (search, overflow), NDS (search, sort, overflow), PC (filter, overflow). */
@Composable
private fun TopBar(title: String, actions: LibraryActions, drawer: (() -> Unit)?, tools: Tools) {
    val mode = PocketTheme.mode
    val bar = Color(mode.colors.toolbar.toInt())
    val on = Color(mode.colors.onToolbar.toInt())
    val pc = mode.gameMenu == GameMenuStyle.CARD_MENU
    val nds = mode.gameMenu == GameMenuStyle.DETAILS_SCREEN
    var searching by remember { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().background(bar).statusBarsPadding().height(mode.spacing.toolbarDp.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (drawer != null) TextButton(onClick = drawer, modifier = Modifier.testTag(LibraryTags.MENU)) { Text("☰", color = on, style = MaterialTheme.typography.titleLarge) }
        else actions.onHome?.let { TextButton(onClick = it, modifier = Modifier.testTag(LibraryTags.HOME)) { Text("‹", color = on, style = MaterialTheme.typography.titleLarge) } }
        if (searching) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            BasicTextField(
                value = tools.query.search,
                onValueChange = { tools.onQuery(tools.query.copy(search = it)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = on),
                cursorBrush = SolidColor(on),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp).focusRequester(focus).testTag(LibraryTags.SEARCH_FIELD),
            )
            TextButton(onClick = { searching = false; tools.onQuery(tools.query.copy(search = "")) }, modifier = Modifier.testTag(LibraryTags.SEARCH_CLOSE)) { Text("×", color = on, style = MaterialTheme.typography.titleLarge) }
        } else {
            Text(title, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.titleLarge, color = on, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (pc) {
                IconButton(onClick = { filter = true }, modifier = Modifier.testTag(LibraryTags.FILTER)) { GlyphIcon(Glyph.SORT, on) }
            } else {
                IconButton(onClick = { searching = true }, modifier = Modifier.testTag(LibraryTags.SEARCH)) { GlyphIcon(Glyph.SEARCH, on) }
            }
            if (nds) Box {
                IconButton(onClick = { sortMenu = true }, modifier = Modifier.testTag(LibraryTags.SORT)) { GlyphIcon(Glyph.SORT, on) }
                DropdownMenu(sortMenu, { sortMenu = false }) { SortChoices(tools) { sortMenu = false } }
            }
            Box {
                TextButton(onClick = { overflow = true }, modifier = Modifier.testTag(LibraryTags.OVERFLOW)) { Text("⋯", color = on, style = MaterialTheme.typography.titleLarge) }
                DropdownMenu(overflow, { overflow = false }) {
                    val close = { overflow = false }
                    if (pc) {
                        listOf(LibraryLayout.GRID_SMALL to "Grid (small)", LibraryLayout.GRID_LARGE to "Grid (large)", LibraryLayout.LIST to "List").forEach { (l, label) ->
                            DropdownMenuItem(text = { Text(label) }, trailingIcon = { if (tools.layout == l) Text("✓") }, onClick = { close(); tools.onLayout(l) }, modifier = Modifier.testTag(LibraryTags.LAYOUT_PREFIX + l.name))
                        }
                        HorizontalDivider()
                    }
                    if (!pc && !nds) {
                        SortChoices(tools, close)
                        HorizontalDivider()
                    }
                    actions.onRefresh?.let { r -> DropdownMenuItem(text = { Text(if (nds) "Refresh ROM list" else "Rescan storage") }, onClick = { close(); r() }, modifier = Modifier.testTag(LibraryTags.REFRESH)) }
                    if (drawer == null) actions.onSettings?.let { s -> DropdownMenuItem(text = { Text("Settings") }, onClick = { close(); s() }, modifier = Modifier.testTag(LibraryTags.SETTINGS)) }
                }
            }
        }
    }
    if (filter) FilterDialog(tools, onClose = { filter = false })
}

@Composable
private fun SortChoices(tools: Tools, close: () -> Unit) {
    LibrarySort.entries.forEach { s ->
        DropdownMenuItem(
            text = { Text(s.label) },
            trailingIcon = { if (tools.query.sort == s) Text("✓") },
            onClick = { close(); tools.onQuery(tools.query.copy(sort = s)) },
            modifier = Modifier.testTag(LibraryTags.SORT_PREFIX + s.name),
        )
    }
}

/** The PC mode's filter: a search box and the sort choice, with Clear and Filter. */
@Composable
private fun FilterDialog(tools: Tools, onClose: () -> Unit) {
    var search by remember { mutableStateOf(tools.query.search) }
    var sort by remember { mutableStateOf(tools.query.sort) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Filter") },
        text = {
            Column {
                OutlinedTextField(search, { search = it }, label = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag(LibraryTags.SEARCH_FIELD))
                Text("Sort", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.labelLarge)
                LibrarySort.entries.forEach { s ->
                    Row(Modifier.fillMaxWidth().combinedClickable(onClick = { sort = s }), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = sort == s, onClick = { sort = s })
                        Text(s.label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { tools.onQuery(LibraryQuery(search, sort)); onClose() }, modifier = Modifier.testTag(LibraryTags.FILTER_APPLY)) { Text("Filter") } },
        dismissButton = { TextButton(onClick = { tools.onQuery(LibraryQuery()); onClose() }, modifier = Modifier.testTag(LibraryTags.FILTER_CLEAR)) { Text("Clear") } },
    )
}

@Composable
private fun Content(state: LibraryUiState, games: List<GameEntry>, kind: LibraryKind, actions: LibraryActions, layout: LibraryLayout, query: LibraryQuery, onDetails: (GameEntry) -> Unit, askDelete: (GameEntry) -> Unit) {
    when {
        state.error != null -> Message("The library could not be opened", state.error, LibraryTags.ERROR)
        state.loading && games.isEmpty() -> Message("Loading…", "", LibraryTags.LOADING)
        games.isEmpty() && !query.isDefault -> Message("Nothing matches", "Clear the search to see every game.", LibraryTags.EMPTY)
        games.isEmpty() -> Message("No ${kind.label} games yet", "Tap Import to add one.", LibraryTags.EMPTY)
        else -> {
            if (layout == LibraryLayout.LIST) {
                LazyColumn(Modifier.fillMaxSize().testTag(LibraryTags.LIST), contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)) {
                    items(games, key = { it.folderName }) { g -> ListRow(g, actions, onDetails, askDelete) }
                }
            } else {
                LazyVerticalGrid(
                    GridCells.Fixed(if (layout == LibraryLayout.GRID_SMALL) 3 else 2), Modifier.fillMaxSize().testTag(LibraryTags.LIST),
                    contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 12.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { gridItems(games, key = { it.folderName }) { g -> Card(g, actions, askDelete, compact = layout == LibraryLayout.GRID_SMALL) } }
            }
        }
    }
    if (state.unreadableFolders > 0) {
        Text("${state.unreadableFolders} folder(s) in the library could not be read.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListRow(game: GameEntry, a: LibraryActions, onDetails: (GameEntry) -> Unit, askDelete: (GameEntry) -> Unit) {
    val mode = PocketTheme.mode
    var menu by remember { mutableStateOf(false) }
    val items = gameActions(game, a) { askDelete(game) }
    val detailsFirst = mode.gameMenu == GameMenuStyle.DETAILS_SCREEN
    Box {
        Row(
            Modifier.fillMaxWidth().height(mode.spacing.libraryRowDp.dp)
                .combinedClickable(
                    onClick = { if (detailsFirst) onDetails(game) else a.onPlay(game) },
                    onLongClick = { if (!detailsFirst && items.isNotEmpty()) menu = true },
                )
                .padding(horizontal = mode.spacing.gutterDp.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(game, Modifier.size(if (detailsFirst) 48.dp else 64.dp), mode.spacing.libraryRowDp.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(game.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle(game), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            if (detailsFirst) {
                TextButton(onClick = { onDetails(game) }, modifier = Modifier.testTag(LibraryTags.DETAILS)) { Text("⚙", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge) }
            } else if (mode.gameMenu == GameMenuStyle.CARD_MENU && items.isNotEmpty()) {
                TextButton(onClick = { menu = true }, modifier = Modifier.testTag(LibraryTags.CARD_MENU)) { Text("⋯", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge) }
            }
        }
        ActionMenu(menu, { menu = false }, items)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Card(game: GameEntry, a: LibraryActions, askDelete: (GameEntry) -> Unit, compact: Boolean = false) {
    var menu by remember { mutableStateOf(false) }
    val items = gameActions(game, a) { askDelete(game) }
    Box {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                .combinedClickable(onClick = { a.onPlay(game) }, onLongClick = { if (items.isNotEmpty()) menu = true }),
        ) {
            Cover(game, Modifier.fillMaxWidth().aspectRatio(3f / 2.2f), 0.dp)
            Column(Modifier.padding(if (compact) 6.dp else 10.dp)) {
                Text(game.title, style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle(game), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            if (items.isNotEmpty()) {
                TextButton(onClick = { menu = true }, modifier = Modifier.align(Alignment.End).testTag(LibraryTags.CARD_MENU)) { Text("⋯", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge) }
            }
        }
        ActionMenu(menu, { menu = false }, items)
    }
}

/** A drawn stand-in for a cover: the platform's colour and the title's first letter (no artwork is shipped or copied). */
@Composable
private fun Cover(game: GameEntry, modifier: Modifier, @Suppress("UNUSED_PARAMETER") rowHeight: androidx.compose.ui.unit.Dp) {
    val base = when (LibraryKind.of(game.platform)) {
        LibraryKind.GBA -> Color(0xFF3949AB)
        LibraryKind.NDS -> Color(0xFFC62828)
        LibraryKind.PC -> Color(0xFF455A64)
    }
    Box(
        modifier.clip(RoundedCornerShape(6.dp)).background(Brush.linearGradient(listOf(base, base.copy(alpha = 0.55f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(game.title.firstOrNull()?.uppercase() ?: "?", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun ActionMenu(open: Boolean, dismiss: () -> Unit, items: List<GameAction>) {
    DropdownMenu(expanded = open, onDismissRequest = dismiss) {
        items.forEach { i ->
            DropdownMenuItem(
                text = { Text(i.label, color = if (i.destructive) MaterialTheme.colorScheme.error else Color.Unspecified) },
                onClick = { dismiss(); i.run() },
                modifier = Modifier.testTag(i.tag),
            )
        }
    }
}

@Composable
private fun ImportFab(onFile: () -> Unit, onFolder: () -> Unit, onPackage: (() -> Unit)?, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        ExtendedFloatingActionButton(onClick = { open = true }, modifier = Modifier.testTag(LibraryTags.IMPORT), containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.background) { Text("Import") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Import a file") }, onClick = { open = false; onFile() }, modifier = Modifier.testTag(LibraryTags.IMPORT_FILE))
            DropdownMenuItem(text = { Text("Import a folder") }, onClick = { open = false; onFolder() }, modifier = Modifier.testTag(LibraryTags.IMPORT_FOLDER))
            if (onPackage != null) DropdownMenuItem(text = { Text("Import a Pocketverse package") }, onClick = { open = false; onPackage() }, modifier = Modifier.testTag(LibraryTags.IMPORT_PACKAGE))
        }
    }
}

@Composable
private fun Message(title: String, hint: String, tag: String) {
    Column(Modifier.fillMaxSize().padding(32.dp).testTag(tag), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        if (hint.isNotEmpty()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}

/** A game's details: its facts and actions, with PLAY. NDS mode opens this first (answers, Q2). */
@Composable
private fun GameDetails(game: GameEntry, a: LibraryActions, onBack: () -> Unit, askDelete: () -> Unit) {
    val mode = PocketTheme.mode
    val items = gameActions(game, a, askDelete)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(Color(mode.colors.toolbar.toInt())).statusBarsPadding().height(mode.spacing.toolbarDp.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.testTag(LibraryTags.DETAILS_BACK)) { Text("‹", color = Color(mode.colors.onToolbar.toInt()), style = MaterialTheme.typography.titleLarge) }
            Text(game.title, style = MaterialTheme.typography.titleLarge, color = Color(mode.colors.onToolbar.toInt()), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(game, Modifier.size(96.dp), 0.dp)
                Column {
                    Text(game.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text(subtitle(game), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            androidx.compose.material3.Button(
                onClick = { a.onPlay(game) },
                shape = RoundedCornerShape(mode.shapes.buttonRadiusDp.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag(LibraryTags.PLAY),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.background),
            ) { Text("PLAY") }
            items.forEach { i ->
                TextButton(onClick = i.run, modifier = Modifier.fillMaxWidth().testTag(i.tag)) {
                    Text(i.label, color = if (i.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

internal fun subtitle(game: GameEntry): String {
    val kind = when (game.platform) {
        Platform.GBA -> "GBA"
        Platform.NDS -> "NDS"
        Platform.RPGMAKER -> "RPG Maker"
        Platform.RENPY -> "Ren'Py"
        Platform.RPGMAKER_MV -> "RPG Maker MV/MZ"
    }
    if (game.launchCount == 0) return kind
    val minutes = (game.playTimeSeconds / 60).toInt()
    return "$kind · $minutes min played"
}
