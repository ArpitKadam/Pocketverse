// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.script.api

import com.pocketverse.core.common.api.AtomicFiles
import java.io.File

/** What the game said about one cheat: [state] is `ok`, `wait` (game data not there yet) or `error`. */
data class ScriptCheatResult(val cheatId: String, val state: String, val message: String)

/** The game's answer: the command revision it last read, and a result per cheat. */
data class ScriptCheatStatus(val revision: Int, val results: List<ScriptCheatResult>)

/**
 * The flag and trigger protocol between the app and a script game's pack (`docs/architecture/SCRIPT_CHEATS.md`).
 * Two plain-text files in `<game>/engine/cheats/`, tab-separated, LF lines, so Ruby and Python read them with no
 * library:
 *
 * `commands.txt` (app writes):  `pvcheats<TAB>1`, `revision<TAB>N`, then one `cheat<TAB>id<TAB>kind<TAB>mode<TAB>a<TAB>b` per enabled cheat.
 * `status.txt` (game writes):   `revision<TAB>N`, then one `result<TAB>id<TAB>ok|wait|error<TAB>message` per cheat.
 *
 * Fields are percent-escaped for `%`, tab, LF and CR. The pack re-reads the commands about twice a second; a
 * higher revision replaces the list, and a cheat that disappears from it is forgotten, so switching it off and on
 * again applies a "once" cheat again.
 */
class ScriptCheatProtocol(engineDir: File) {
    val dir = File(engineDir, DIR)
    val commands = File(dir, "commands.txt")
    val status = File(dir, "status.txt")

    /** The revision now in the command file, or 0 when there is none. */
    fun revision(): Int = readRevision(commands)

    /**
     * Writes the enabled, valid cheats of [engine] with the next revision and returns it. Cheats of the other engine,
     * disabled ones and ones that fail [ScriptCheatCheck] are left out.
     */
    fun publish(cheats: List<ScriptCheat>, engine: ScriptEngine): Int {
        val revision = revision() + 1
        val live = cheats.filter { it.enabled && it.engine == engine && ScriptCheatCheck.problem(it) == null }
        dir.mkdirs()
        AtomicFiles.write(commands, encode(revision, live).toByteArray(Charsets.UTF_8))
        return revision
    }

    /**
     * Publishes the list saved in [cheatsDir] (the game's `cheats/` folder), for a game about to start. A list that
     * cannot be read counts as empty here; the cheats screen tells the player about it.
     */
    fun publishSaved(cheatsDir: File, engine: ScriptEngine): Int {
        val cheats = try { ScriptCheatStore(cheatsDir).load().cheats } catch (e: ScriptCheatFileException) { emptyList() }
        return publish(cheats, engine)
    }

    /** What the game last reported, or null when it has not written anything (not started yet). */
    fun readStatus(): ScriptCheatStatus? = if (status.isFile) decodeStatus(status.readText(Charsets.UTF_8)) else null

    companion object {
        const val DIR = "cheats"

        fun encode(revision: Int, cheats: List<ScriptCheat>): String = buildString {
            append("pvcheats\t1\n")
            append("revision\t").append(revision).append('\n')
            for (c in cheats) {
                append("cheat\t").append(escape(c.id)).append('\t').append(c.kind.wire).append('\t').append(c.mode.wire)
                append('\t').append(escape(c.a)).append('\t').append(escape(c.b)).append('\n')
            }
        }

        fun decodeStatus(text: String): ScriptCheatStatus {
            var revision = 0
            val results = ArrayList<ScriptCheatResult>()
            for (line in text.lineSequence()) {
                val f = line.split('\t')
                when (f.firstOrNull()) {
                    "revision" -> revision = f.getOrNull(1)?.toIntOrNull() ?: 0
                    "result" -> if (f.size >= 3) results += ScriptCheatResult(unescape(f[1]), f[2], unescape(f.getOrElse(3) { "" }))
                }
            }
            return ScriptCheatStatus(revision, results)
        }

        private fun readRevision(file: File): Int {
            if (!file.isFile) return 0
            return file.useLines { lines -> lines.firstOrNull { it.startsWith("revision\t") }?.substringAfter('\t')?.toIntOrNull() } ?: 0
        }

        internal fun escape(s: String): String =
            s.replace("%", "%25").replace("\t", "%09").replace("\n", "%0A").replace("\r", "%0D")

        internal fun unescape(s: String): String =
            s.replace("%09", "\t").replace("%0A", "\n").replace("%0D", "\r").replace("%25", "%")
    }
}
