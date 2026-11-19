// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds

import com.pocketverse.cheats.nds.api.NdsCorePlanner
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.Platform
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NdsCorePlannerTest {
    private fun cheat(id: String, vararg lines: String, enabled: Boolean = true) =
        CheatEntry(id, id, Platform.NDS, CodeFormat.NDS_ACTION_REPLAY, lines.toList(), enabled)

    @Test
    fun `enabled cheats become space separated word pairs`() {
        val plan = NdsCorePlanner.plan(listOf(cheat("a", "02001234 000003e7", "12001236 0000FFFF"), cheat("b", "02001234 00000001", enabled = false)))
        assertEquals(listOf("a"), plan.codes.map { it.cheatId })
        assertEquals("02001234 000003E7 12001236 0000FFFF", plan.codes.single().text)
        assertEquals(emptyList<String>(), plan.skipped.map { it.cheatId })
    }

    @Test
    fun `a code longer than the core buffer is skipped`() {
        val long = cheat("long", *Array(65) { "02001234 00000001" })
        val plan = NdsCorePlanner.plan(listOf(long, cheat("ok", "02001234 00000001")))
        assertEquals(listOf("ok"), plan.codes.map { it.cheatId })
        assertEquals(listOf("long"), plan.skipped.map { it.cheatId })
    }
}
