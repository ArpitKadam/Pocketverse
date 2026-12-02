// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.library.api

import com.pocketverse.core.database.api.GameEntry
import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.UiMode
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeLibraryTest {
    private fun game(platform: Platform, name: String = platform.id) =
        GameEntry(name, "id-$name", name, platform, "e", Instant.EPOCH, null, 0, 0, null)

    private val all = LibraryActions(
        onPlay = {}, onDelete = {}, onCheats = {}, onGameSettings = {}, onOpenFolder = {}, onExport = {}, onShortcut = {}, onPatch = {}, onMigrate = {},
    )

    @Test
    fun `each platform belongs to exactly one kind and the kind names its mode`() {
        Platform.entries.forEach { p -> assertEquals(1, LibraryKind.entries.count { p in it.platforms }) }
        assertEquals(LibraryKind.GBA, LibraryKind.of(Platform.GBA))
        assertEquals(LibraryKind.NDS, LibraryKind.of(Platform.NDS))
        listOf(Platform.RPGMAKER, Platform.RENPY, Platform.RPGMAKER_MV).forEach { assertEquals(LibraryKind.PC, LibraryKind.of(it)) }
        assertEquals(UiMode.GBA, LibraryKind.GBA.mode)
        assertEquals(UiMode.NDS, LibraryKind.NDS.mode)
        assertEquals(UiMode.PC, LibraryKind.PC.mode)
    }

    @Test
    fun `a library shows only its kind's games`() {
        val games = listOf(game(Platform.GBA, "a"), game(Platform.NDS, "b"), game(Platform.RENPY, "c"), game(Platform.RPGMAKER, "d"))
        assertEquals(listOf("a"), games.of(LibraryKind.GBA).map { it.title })
        assertEquals(listOf("b"), games.of(LibraryKind.NDS).map { it.title })
        assertEquals(listOf("c", "d"), games.of(LibraryKind.PC).map { it.title })
    }

    @Test
    fun `script games get the card menu items and cartridge games only settings and delete`() {
        val script = gameActions(game(Platform.RENPY), all) {}.map { it.label }
        assertEquals(listOf("Cheats…", "Settings…", "Apply patch…", "Open folder", "Export…", "Create shortcut", "Import old saves…", "Delete…"), script)
        val gba = gameActions(game(Platform.GBA), all) {}.map { it.label }
        assertEquals(listOf("Settings…", "Import old saves…", "Delete…"), gba)
    }

    @Test
    fun `an action that is not wired is not offered, and delete asks first`() {
        var asked = 0
        val items = gameActions(game(Platform.NDS), LibraryActions(onPlay = {}, onDelete = {}), askDelete = { asked++ })
        assertEquals(listOf("Delete…"), items.map { it.label })
        assertTrue(items.single().destructive)
        items.single().run()
        assertEquals(1, asked)
        assertTrue(gameActions(game(Platform.GBA), LibraryActions(onPlay = {})) {}.isEmpty())
    }

    @Test
    fun `the subtitle names the kind and the play time`() {
        assertEquals("Ren'Py", subtitle(game(Platform.RENPY)))
        assertEquals("GBA · 7 min played", subtitle(game(Platform.GBA).copy(launchCount = 2, playTimeSeconds = 420)))
    }
}
