// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.core.storage.api

import com.pocketverse.core.model.api.ContentHash
import com.pocketverse.core.model.api.EngineRef
import com.pocketverse.core.model.api.GameRecord
import com.pocketverse.core.model.api.HashMethod
import com.pocketverse.core.model.api.ImportInfo
import com.pocketverse.core.model.api.LaunchSpec
import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.RomInfo
import com.pocketverse.core.model.api.SourceKind
import java.io.File
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class SaveMigrationTest {
    @TempDir
    lateinit var tmp: File

    private fun record(platform: Platform, launch: String) = GameRecord(
        id = "ab12cd34", title = "G", platform = platform, engine = EngineRef("e"), launch = LaunchSpec(launch),
        hash = ContentHash("ab12cd34" + "0".repeat(56), HashMethod.ROM),
        import = ImportInfo(Instant.EPOCH, "g", SourceKind.FILE, "0"),
        rom = if (platform.isCartridge) RomInfo("AAAA", "T", 1) else null,
    )

    private fun src(name: String, size: Int = 8, byte: Int = 7): SourceFile =
        SourceFile(name, File(tmp, "src-$name").apply { writeBytes(ByteArray(size) { byte.toByte() }) })

    private fun game(): GameFolder = Library(File(tmp, "lib")).let { lib ->
        val p = lib.beginImport(record(Platform.GBA, "Mythic.gba"))
        p.commit()
    }

    @Test
    fun `a GBA battery save is named after the ROM and John's states are left behind with a reason`() {
        val plan = SaveMigration.plan(listOf(src("Old name.sav", 131_072), src("Old name.jg0", 100), src("Old name.jsa", 10)), record(Platform.GBA, "Mythic.gba"))
        assertEquals(listOf("save/Mythic.sav"), plan.items.map { it.dest })
        assertEquals(2, plan.skipped.size)
        assertTrue(plan.skipped.all { it.reason.contains("John GBA Lite") })
    }

    @Test
    fun `a GBA save of an impossible size is refused`() {
        val plan = SaveMigration.plan(listOf(src("a.sav", 1000)), record(Platform.GBA, "m.gba"))
        assertTrue(plan.items.isEmpty())
        assertTrue(plan.skipped.single().reason.contains("1000"))
    }

    @Test
    fun `a DS battery save moves and MelonDS states and dsv files do not`() {
        val plan = SaveMigration.plan(listOf(src("HG.sav", 524_288), src("HG.ml0", 50), src("HG.dsv", 100)), record(Platform.NDS, "HG.nds"))
        assertEquals(listOf("save/HG.sav"), plan.items.map { it.dest })
        assertEquals(listOf("HG.ml0", "HG.dsv"), plan.skipped.map { it.name })
    }

    @Test
    fun `only the first of several battery saves is used`() {
        val plan = SaveMigration.plan(listOf(src("a.sav", 512), src("b.sav", 512)), record(Platform.GBA, "m.gba"))
        assertEquals(1, plan.items.size)
        assertEquals("b.sav", plan.skipped.single().name)
    }

    @Test
    fun `Ren'Py saves go to save and RPG Maker saves next to the game`() {
        val renpy = SaveMigration.plan(listOf(src("1-1-LT1.save"), src("persistent"), src("notes.txt")), record(Platform.RENPY, "game"))
        assertEquals(listOf("save/1-1-LT1.save", "save/persistent"), renpy.items.map { it.dest })
        assertEquals(listOf("notes.txt"), renpy.skipped.map { it.name })
        val rpg = SaveMigration.plan(listOf(src("Save1.rxdata"), src("Game.ini")), record(Platform.RPGMAKER, "Game.ini"))
        assertEquals(listOf("game/Save1.rxdata"), rpg.items.map { it.dest })
    }

    @Test
    fun `applying copies the file, leaves the original alone and keeps what it replaces`() {
        val g = game()
        File(g.save, "Mythic.sav").writeBytes(ByteArray(4) { 1 })
        val s = src("Mythic old.sav", 512, 9)
        val plan = SaveMigration.plan(listOf(s), record(Platform.GBA, "Mythic.gba"))
        val r = SaveMigration.apply(plan, g, "20261203-120000")
        assertEquals(1, r.copied)
        assertEquals(1, r.replacedKept)
        assertEquals(512, File(g.save, "Mythic.sav").length())
        assertEquals(4, File(g.root, "engine/pre-migration/20261203-120000/save/Mythic.sav").length())
        assertEquals(512, s.file.length()) // the source is untouched
        assertTrue(s.file.readBytes().all { it == 9.toByte() })
    }
}
