// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds.api

import com.pocketverse.cheats.core.api.CoreCode
import com.pocketverse.cheats.core.api.CorePlan
import com.pocketverse.cheats.core.api.CoreSkip
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.Platform

/**
 * Picks the enabled DS cheats the libretro melonDS core can take and writes each as `AAAAAAAA BBBBBBBB AAAAAAAA ...`.
 * A code the decoder refuses (bad line, more than [ArDecoder.MAX_LINES] lines, which the core would overrun) is
 * skipped with the decoder's reason. Warnings do not skip: the core runs everything before an opcode it stops at.
 */
object NdsCorePlanner {
    /** Why [cheat] cannot be decoded, in plain language; null when it decodes cleanly. */
    fun check(cheat: CheatEntry): String? =
        ArDecoder.decode(cheat.rawLines).issues.firstOrNull()?.let { "Line ${it.line + 1}: ${it.message}" }

    fun plan(cheats: List<CheatEntry>): CorePlan {
        val codes = ArrayList<CoreCode>()
        val skipped = ArrayList<CoreSkip>()
        for (c in cheats) {
            if (!c.enabled || c.platform != Platform.NDS) continue
            val decoded = ArDecoder.decode(c.rawLines)
            if (!decoded.ok) {
                skipped += CoreSkip(c.id, check(c)!!)
                continue
            }
            codes += CoreCode(c.id, c.rawLines.joinToString(" ") { line ->
                val s = line.filterNot { it.isWhitespace() }.uppercase()
                s.substring(0, 8) + " " + s.substring(8)
            })
        }
        return CorePlan(codes, skipped)
    }
}
