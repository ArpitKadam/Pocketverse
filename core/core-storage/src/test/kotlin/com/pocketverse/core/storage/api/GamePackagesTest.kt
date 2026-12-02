// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.core.storage.api

import com.pocketverse.core.model.api.ContentHash
import com.pocketverse.core.model.api.EngineRef
import com.pocketverse.core.model.api.GameRecord
import com.pocketverse.core.model.api.HashMethod
import com.pocketverse.core.model.api.ImportInfo
import com.pocketverse.core.model.api.LaunchSpec
import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.SourceKind
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class GamePackagesTest {
    @TempDir
    lateinit var tmp: File

    private fun record() = GameRecord(
        id = "ab12cd34", title = "Fan Game", platform = Platform.RENPY, engine = EngineRef("renpy"), launch = LaunchSpec("game"),
        hash = ContentHash("ab12cd34" + "0".repeat(56), HashMethod.MANIFEST),
        import = ImportInfo(Instant.parse("2026-11-12T10:00:00Z"), "fan", SourceKind.FOLDER, "0.1.0"),
    )

    private fun makeGame(lib: Library): GameFolder {
        val p = lib.beginImport(record())
        File(p.folder.game, "game").mkdirs()
        File(p.folder.game, "game/script.rpy").writeText("label start:")
        File(p.folder.save, "1-1.save").writeText("save")
        File(p.folder.cheats, "script-cheats.json").writeText("{}")
        File(p.folder.engine, "cache.bin").writeText("generated")
        return p.commit()
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArrayInputStream {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> entries.forEach { (n, c) -> z.putNextEntry(ZipEntry(n)); z.write(c.toByteArray()); z.closeEntry() } }
        return ByteArrayInputStream(out.toByteArray())
    }

    @Test
    fun `a package restores the game with its saves and cheats and leaves out generated files`() {
        val source = makeGame(Library(File(tmp, "a")))
        val out = ByteArrayOutputStream()
        GamePackages.export(source, out)

        val other = Library(File(tmp, "b"))
        val restored = GamePackages.import(other, ByteArrayInputStream(out.toByteArray()))
        assertEquals("Fan Game [ab12cd34]", restored.name)
        assertEquals("label start:", File(restored.game, "game/script.rpy").readText())
        assertEquals("save", File(restored.save, "1-1.save").readText())
        assertEquals("{}", File(restored.cheats, "script-cheats.json").readText())
        assertFalse(File(restored.engine, "cache.bin").exists())
        assertEquals("Fan Game", restored.readMeta().title)
    }

    @Test
    fun `importing the same package twice is refused`() {
        val out = ByteArrayOutputStream()
        GamePackages.export(makeGame(Library(File(tmp, "a"))), out)
        val lib = Library(File(tmp, "b"))
        GamePackages.import(lib, ByteArrayInputStream(out.toByteArray()))
        assertThrows<GameAlreadyInLibrary> { GamePackages.import(lib, ByteArrayInputStream(out.toByteArray())) }
    }

    @Test
    fun `a zip without meta json is refused and leaves nothing in the library`() {
        val lib = Library(File(tmp, "b"))
        val e = assertThrows<PackageException> { GamePackages.import(lib, zip("game/a.txt" to "x")) }
        assertTrue(e.message!!.contains("meta.json"))
        assertEquals(emptyList<String>(), lib.scan().games.map { it.name })
        assertEquals(emptyList<String>(), lib.root.list { _, n -> n.startsWith(".importing") }!!.toList())
    }

    @Test
    fun `an entry that points outside the folder is refused`() {
        val lib = Library(File(tmp, "b"))
        assertThrows<PackageException> { GamePackages.import(lib, zip("../evil.txt" to "x", "meta.json" to "{}")) }
        assertFalse(File(tmp, "evil.txt").exists())
    }

    @Test
    fun `a file that is not a zip is refused in plain words`() {
        val e = assertThrows<PackageException> { GamePackages.import(Library(File(tmp, "b")), ByteArrayInputStream("not a zip".toByteArray())) }
        assertTrue(e.message!!.isNotBlank())
    }

    @Test
    fun `a patch overwrites files after saving the originals aside and adds new ones`() {
        val game = makeGame(Library(File(tmp, "a")))
        val r = GamePackages.applyPatch(game, zip("patch/game/script.rpy" to "label start: pass", "patch/game/new.rpy" to "new"), "20261203-100000")
        assertEquals(1, r.replaced)
        assertEquals(1, r.added)
        assertEquals("label start: pass", File(game.game, "game/script.rpy").readText())
        assertEquals("new", File(game.game, "game/new.rpy").readText())
        assertEquals("label start:", File(r.backup, "game/script.rpy").readText())
        assertFalse(File(game.root, "engine/patch-staging").exists())
    }

    @Test
    fun `a patch with only new files makes no backup, and one that escapes the game folder is refused`() {
        val game = makeGame(Library(File(tmp, "a")))
        assertNull(GamePackages.applyPatch(game, zip("extra.txt" to "x"), "s").backup)
        assertThrows<PackageException> { GamePackages.applyPatch(game, zip("../../escape.txt" to "x"), "s2") }
        assertFalse(File(tmp, "escape.txt").exists())
    }
}
