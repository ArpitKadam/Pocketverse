// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.settings.api

import com.pocketverse.core.common.api.AtomicFiles
import java.io.File

/**
 * The console files a DS game can use for a closer boot: the player's own dumps of the two BIOS files and the firmware,
 * kept in `<library>/.system` (`docs/architecture/STORAGE.md`). Optional: without them the core uses its built-in open
 * BIOS. Pocketverse ships none of them. [sizes] are the byte counts a good dump has, used to tell the files apart
 * whatever the player named them.
 */
enum class BootFile(val fileName: String, val label: String, val sizes: Set<Long>) {
    BIOS7("bios7.bin", "ARM7 BIOS", setOf(16_384L)),
    BIOS9("bios9.bin", "ARM9 BIOS", setOf(4_096L)),
    FIRMWARE("firmware.bin", "Firmware", setOf(131_072L, 262_144L, 524_288L));

    companion object {
        /** Which file a dump of [size] bytes is, or null when it is none of them. */
        fun identify(size: Long): BootFile? = entries.firstOrNull { size in it.sizes }
    }
}

data class BootFileStatus(val file: BootFile, val present: Boolean, val sizeBytes: Long)

/** What importing one picked file did, in plain words. */
data class BootImportResult(val file: BootFile?, val message: String)

class BootFiles(private val dir: File) {
    fun status(): List<BootFileStatus> = BootFile.entries.map { f ->
        val file = File(dir, f.fileName)
        BootFileStatus(f, file.isFile && file.length() in f.sizes, if (file.isFile) file.length() else 0L)
    }

    /** Copies [bytes] in as the file its size says it is. A file of any other size is refused, so a wrong pick cannot break a boot. */
    fun import(name: String, bytes: ByteArray): BootImportResult {
        val kind = BootFile.identify(bytes.size.toLong())
            ?: return BootImportResult(null, "$name is not a DS BIOS or firmware dump (${bytes.size} bytes).")
        dir.mkdirs()
        AtomicFiles.write(File(dir, kind.fileName), bytes)
        return BootImportResult(kind, "$name added as the ${kind.label}.")
    }
}
