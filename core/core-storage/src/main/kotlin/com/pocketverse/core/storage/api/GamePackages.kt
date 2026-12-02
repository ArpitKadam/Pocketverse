// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.core.storage.api

import com.pocketverse.core.storage.MetaJson
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** A package or patch could not be used; [message] is plain language for the player. */
class PackageException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** What applying a patch archive did. [backup] is where the replaced files were copied first, or null when nothing was replaced. */
data class PatchResult(val replaced: Int, val added: Int, val backup: File?)

/**
 * Pocketverse's own game package: a zip of one game's whole folder (`meta.json`, `game/`, `save/`, `state/`,
 * `autostate/`, `cheats/`, `art/` and the player's own pad layouts and settings), so copying the package to another
 * phone restores the game with its saves, states and cheats (`CLAUDE.md` 7.1). `engine/` (generated caches and logs) is
 * left out. Also applies patch archives: a zip whose files are copied over the game's `game/` folder after the files
 * they replace have been saved aside.
 *
 * JoiPlay's own `.jgp` and `.rga` formats are not read here: they are undocumented and no sample was available
 * (`docs/architecture/PC_EXTRAS.md`).
 */
object GamePackages {
    private val skipDirs = setOf(GameFolder.ENGINE)

    /** Writes the package. Entries use `/` and are relative to the game folder. */
    fun export(game: GameFolder, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            game.root.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = f.relativeTo(game.root).path.replace('\\', '/')
                if (rel.substringBefore('/') in skipDirs || rel.endsWith(".tmp")) return@forEach
                zip.putNextEntry(ZipEntry(rel).apply { time = f.lastModified() })
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /**
     * Adds the game in [input] to [library]. The package is checked before anything is visible: it needs a valid
     * `meta.json` at its top and no entry may point outside the game's folder. A game with the same content hash is
     * refused ([GameAlreadyInLibrary]).
     */
    fun import(library: Library, input: InputStream): GameFolder {
        val staging = library.createStagingDir()
        try {
            val unpacked = File(staging, "unpacked")
            unzip(input, unpacked)
            val metaFile = File(unpacked, GameFolder.META)
            if (!metaFile.isFile) throw PackageException("This file is not a Pocketverse game package: it has no meta.json.")
            val record = try {
                MetaJson.decode(metaFile.readText(Charsets.UTF_8))
            } catch (e: MetaException) {
                throw PackageException("The package's meta.json cannot be used: ${e.message}", e)
            }
            val pending = library.beginImport(record)
            try {
                unpacked.listFiles().orEmpty().filter { it.name != GameFolder.META }.forEach { child ->
                    val target = File(pending.folder.root, child.name)
                    if (target.exists()) target.deleteRecursively()
                    if (!child.renameTo(target)) child.copyRecursively(target, overwrite = true)
                }
                return pending.commit()
            } catch (e: Exception) {
                pending.abort()
                throw e
            }
        } finally {
            staging.deleteRecursively()
        }
    }

    /**
     * Copies the archive's files over `<game>/game/`, saving each file it replaces under
     * `<game>/engine/patch-backups/<[stamp]>/` first so the patch can be undone by hand. An archive with a single
     * top-level folder is applied from inside that folder, as patches are often packed that way.
     */
    fun applyPatch(game: GameFolder, input: InputStream, stamp: String): PatchResult {
        val staging = File(game.root, "engine/patch-staging").apply { deleteRecursively(); mkdirs() }
        try {
            unzip(input, staging)
            val top = staging.listFiles().orEmpty()
            val base = if (top.size == 1 && top[0].isDirectory) top[0] else staging
            val files = base.walkTopDown().filter { it.isFile }.toList()
            if (files.isEmpty()) throw PackageException("The patch archive has no files.")
            val backup = File(game.root, "engine/patch-backups/$stamp")
            var replaced = 0
            var added = 0
            for (f in files) {
                val rel = f.relativeTo(base).path
                val target = File(game.game, rel)
                if (!target.canonicalPath.startsWith(game.game.canonicalPath + File.separator)) throw PackageException("The patch tries to write outside the game's folder.")
                if (target.isFile) {
                    File(backup, rel).apply { parentFile?.mkdirs() }.let { target.copyTo(it, overwrite = true) }
                    replaced++
                } else {
                    added++
                }
                target.parentFile?.mkdirs()
                f.copyTo(target, overwrite = true)
            }
            return PatchResult(replaced, added, backup.takeIf { replaced > 0 })
        } finally {
            staging.deleteRecursively()
        }
    }

    /** Unpacks into [dest], refusing any entry that would land outside it (zip-slip). */
    internal fun unzip(input: InputStream, dest: File) {
        dest.mkdirs()
        val root = dest.canonicalPath + File.separator
        try {
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val target = File(dest, entry.name)
                    if (!target.canonicalPath.startsWith(root)) throw PackageException("The archive has a file outside its folder (${entry.name}) and was refused.")
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        target.outputStream().use { zip.copyTo(it) }
                    }
                }
            }
        } catch (e: IOException) {
            throw PackageException("The file could not be read as a zip archive: ${e.message}", e)
        }
    }
}
