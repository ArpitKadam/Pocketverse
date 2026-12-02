// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.core.storage.api

import com.pocketverse.core.model.api.GameRecord
import com.pocketverse.core.model.api.Platform
import java.io.File

/** A file the player picked from an old app: its original [name] and a readable copy at [file]. */
data class SourceFile(val name: String, val file: File)

/** [dest] is relative to the game folder, `/` separated. */
data class MigrationItem(val source: SourceFile, val dest: String, val note: String)

data class MigrationSkip(val name: String, val reason: String)

data class MigrationPlan(val items: List<MigrationItem>, val skipped: List<MigrationSkip>)

data class MigrationResult(val copied: Int, val replacedKept: Int)

/**
 * Brings saves from the apps Pocketverse replaces (John GBA Lite, MelonDS, JoiPlay) into one game's folder
 * (`CLAUDE.md` 7.4). **Copy only**: the old files are never modified or moved, and a file already in the game's folder is
 * saved aside under `engine/pre-migration/<stamp>/` before it is replaced.
 *
 * What moves: a cartridge's battery save (a raw file, the same in every app), Ren'Py saves, RPG Maker save files. What
 * does not, and why: save states. John GBA Lite's `.jg0` is a VBA-style state that mGBA is not known to read, and MelonDS
 * states of another core version are rejected by the core (`docs/research/re/melonds.md`, `john-gba-lite.md`), so only the
 * battery save of those games is brought over.
 */
object SaveMigration {
    private const val MAX_CARTRIDGE_SAVE = 16L * 1024 * 1024
    private val gbaSizes = setOf(512L, 8_192L, 32_768L, 65_536L, 131_072L)
    private val johnStates = setOf("jg0", "jg1", "jg2", "jg3", "jg4", "jg5", "jg6", "jg7", "jga", "js0", "js1", "js2", "js3", "js4", "js5", "js6", "js7", "jsa")
    private val melonStates = (0..8).map { "ml$it" }.toSet()
    private val rpgSaves = Regex("(?i)save[^/\\\\]*\\.(rxdata|rvdata2?|rmmzsave|rpgsave)")

    fun plan(files: List<SourceFile>, record: GameRecord): MigrationPlan {
        val items = mutableListOf<MigrationItem>()
        val skipped = mutableListOf<MigrationSkip>()
        var batteryTaken = false
        for (f in files) {
            val ext = f.name.substringAfterLast('.', "").lowercase()
            val size = f.file.length()
            when {
                record.platform.isCartridge && ext in setOf("sav", "srm") -> when {
                    batteryTaken -> skipped += MigrationSkip(f.name, "More than one battery save was picked; the first one was used.")
                    size <= 0L || size > MAX_CARTRIDGE_SAVE -> skipped += MigrationSkip(f.name, "This does not look like a cartridge save (${size} bytes).")
                    record.platform == Platform.GBA && size !in gbaSizes -> skipped += MigrationSkip(f.name, "A GBA save is 512 bytes, 8, 32, 64 or 128 KiB; this one is $size bytes.")
                    else -> {
                        batteryTaken = true
                        items += MigrationItem(f, "save/${File(record.launch.file).nameWithoutExtension}.sav", "Battery save, copied unchanged.")
                    }
                }
                record.platform.isCartridge && ext == "dsv" -> skipped += MigrationSkip(f.name, "A .dsv file carries a DeSmuME footer; use the plain .sav of the game.")
                record.platform == Platform.GBA && ext in johnStates -> skipped += MigrationSkip(f.name, "States from John GBA Lite are in a format mGBA is not known to read; only the battery save is moved.")
                record.platform == Platform.NDS && ext in melonStates -> skipped += MigrationSkip(f.name, "MelonDS states from another core version are rejected by the core; only the battery save is moved.")
                record.platform == Platform.RENPY && (ext == "save" || f.name == "persistent") -> items += MigrationItem(f, "save/${f.name}", "Ren'Py save, copied unchanged.")
                record.platform == Platform.RENPY && ext == "png" && f.name.contains("LT") -> items += MigrationItem(f, "save/${f.name}", "Ren'Py save picture.")
                record.platform == Platform.RPGMAKER && rpgSaves.matches(f.name) -> items += MigrationItem(f, "game/${f.name}", "RPG Maker save, put where mkxp-z reads it (next to the game's files).")
                else -> skipped += MigrationSkip(f.name, "Not a save file ${record.platform.id} games use.")
            }
        }
        return MigrationPlan(items, skipped)
    }

    /** Copies each item into [game]. A file that is already there is first copied to `engine/pre-migration/<[stamp]>/`. */
    fun apply(plan: MigrationPlan, game: GameFolder, stamp: String): MigrationResult {
        var copied = 0
        var kept = 0
        for (item in plan.items) {
            val target = File(game.root, item.dest)
            require(target.canonicalPath.startsWith(game.root.canonicalPath + File.separator)) { "destination outside the game folder: ${item.dest}" }
            if (target.isFile) {
                val aside = File(game.root, "engine/pre-migration/$stamp/${item.dest}")
                aside.parentFile?.mkdirs()
                target.copyTo(aside, overwrite = true)
                kept++
            }
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, target.name + ".tmp")
            item.source.file.copyTo(tmp, overwrite = true)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            copied++
        }
        return MigrationResult(copied, kept)
    }
}
