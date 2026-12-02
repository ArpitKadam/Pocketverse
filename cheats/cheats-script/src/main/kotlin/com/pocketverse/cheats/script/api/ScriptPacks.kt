// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.script.api

import java.io.File

/**
 * The engine-side code of the cheat protocol: a Ruby file for RPG Maker games and an `.rpy` file for Ren'Py games. The
 * engine hosts write them next to their other generated files and tell the engine to load them
 * (`docs/architecture/SCRIPT_CHEATS.md`). The sources are resources of this module; the paths are filled in here.
 */
object ScriptPacks {
    /** Ruby for mkxp-z. [rgssVersion] is 1 for RPG Maker XP, otherwise 2 or 3 (VX and VX Ace share the party API used). */
    fun rgss(protocol: ScriptCheatProtocol, rgssVersion: Int): String =
        resource("rgss_pack.rb")
            .replace("@COMMANDS@", rubyQuote(protocol.commands))
            .replace("@STATUS@", rubyQuote(protocol.status))
            .replace("@RGSS@", (if (rgssVersion == 1) 1 else 3).toString())

    /** An `init python` file for Ren'Py. */
    fun renpy(protocol: ScriptCheatProtocol): String =
        resource("renpy_pack.rpy")
            .replace("@COMMANDS@", pythonQuote(protocol.commands))
            .replace("@STATUS@", pythonQuote(protocol.status))

    internal fun resource(name: String): String =
        (ScriptPacks::class.java.getResourceAsStream("/com/pocketverse/cheats/script/$name")
            ?: error("missing resource $name")).use { it.readBytes().toString(Charsets.UTF_8) }

    /** The text of a path inside a single-quoted Ruby string. */
    private fun rubyQuote(f: File): String = f.path.replace('\\', '/').replace("\\", "\\\\").replace("'", "\\'")

    /** The text of a path inside a single-quoted Python string (the placeholder sits between quotes). */
    private fun pythonQuote(f: File): String = f.path.replace('\\', '/').replace("\\", "\\\\").replace("'", "\\'")
}
