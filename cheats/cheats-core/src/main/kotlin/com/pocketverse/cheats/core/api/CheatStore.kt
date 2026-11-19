// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.core.api

import com.pocketverse.core.common.api.AtomicFiles
import com.pocketverse.core.model.api.CheatEntry
import java.io.File

/**
 * A game's `cheats/` folder: `cheats.json` (the canonical list) and `originals/` (files exactly as the user imported
 * them, never edited). [dir] is `GameFolder.cheats`. Saves are atomic, so a crash never leaves a half-written list.
 */
class CheatStore(private val dir: File) {
    private val file get() = File(dir, FILE_NAME)
    private val originals get() = File(dir, ORIGINALS)

    /** The saved cheats, or none when nothing was saved yet. Throws [CheatFileException] for a file it cannot use. */
    fun load(): LoadedCheats {
        if (!file.isFile) return LoadedCheats(emptyList(), emptyList())
        return CheatJson.decode(file.readText(Charsets.UTF_8))
    }

    fun save(cheats: List<CheatEntry>) {
        dir.mkdirs()
        AtomicFiles.write(file, CheatJson.encode(cheats).toByteArray(Charsets.UTF_8))
    }

    /**
     * Keeps an imported file untouched under `originals/`. Only the last part of [fileName] is used and a number is
     * added if the name is taken, so nothing is overwritten and nothing lands outside the folder.
     */
    fun keepOriginal(fileName: String, bytes: ByteArray): File {
        originals.mkdirs()
        val base = fileName.substringAfterLast('/').substringAfterLast('\\').filter { it.code >= 0x20 && it != ':' }
            .trim().trim('.').take(100).ifEmpty { "imported" }
        val dot = base.lastIndexOf('.').takeIf { it > 0 } ?: base.length
        var target = File(originals, base)
        var n = 2
        while (target.exists()) target = File(originals, base.substring(0, dot) + "-" + n++ + base.substring(dot))
        AtomicFiles.write(target, bytes)
        return target
    }

    companion object {
        const val FILE_NAME = "cheats.json"
        const val ORIGINALS = "originals"
    }
}
