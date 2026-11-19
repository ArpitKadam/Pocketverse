// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.cheats.api

import com.pocketverse.cheats.core.api.CheatStore
import com.pocketverse.cheats.core.api.CoreCode
import com.pocketverse.cheats.core.api.CorePlan
import com.pocketverse.cheats.core.api.CoreSkip
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.Platform
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CheatsControllerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    /** Enabled cheats named "skip" cannot run; "bad" does not decode. Otherwise the code is the lines joined. */
    private val backend = object : CheatBackend {
        override val platform = Platform.GBA
        override val formats = listOf(CodeFormat.GBA_RAW_VBA, CodeFormat.GBA_GAMESHARK_V1)
        override fun detect(lines: List<String>) = CodeFormat.GBA_RAW_VBA.takeIf { lines.all { ":" in it } }
        override fun check(cheat: CheatEntry) = "Line 1: nope".takeIf { cheat.name == "bad" }
        override fun plan(cheats: List<CheatEntry>): CorePlan {
            val on = cheats.filter { it.enabled }
            return CorePlan(
                on.filter { it.name != "skip" }.map { CoreCode(it.id, it.rawLines.joinToString("+")) },
                on.filter { it.name == "skip" }.map { CoreSkip(it.id, "one at a time") },
            )
        }
    }

    private var ids = 0
    private val applied = ArrayList<List<String>>()
    private fun dir() = File(tmp.root, "cheats")
    private fun controller() = CheatsController(CheatStore(dir()), backend, { applied += it }) { "id${ids++}" }

    @Test
    fun `adding pasted text saves the cheats off, detects their type and applies nothing yet`() {
        val c = controller().apply { load() }
        val r = c.add("HP\n02001234:63\n\nGold\n02001238:FF")
        assertEquals(2, r.added)
        assertTrue(r.issues.isEmpty())
        val rows = c.state.value.rows
        assertEquals(listOf("HP", "Gold"), rows.map { it.cheat.name })
        assertEquals(listOf(CodeFormat.GBA_RAW_VBA, CodeFormat.GBA_RAW_VBA), rows.map { it.cheat.format })
        assertEquals(listOf(false, false), rows.map { it.cheat.enabled })
        assertEquals(emptyList<String>(), applied.last())
    }

    @Test
    fun `a toggle is saved, applied, and survives loading again`() {
        val c = controller().apply { load() }
        c.add("HP\n02001234:63")
        val id = c.state.value.rows.single().cheat.id
        c.setEnabled(id, true)
        assertEquals(listOf("02001234:63"), applied.last())

        val again = controller().apply { load() }
        assertEquals(true, again.state.value.rows.single().cheat.enabled)
        assertEquals(listOf("02001234:63"), applied.last()) // a saved, enabled cheat starts applying on load
    }

    @Test
    fun `problems and skips are shown on the row`() {
        val c = controller().apply { load() }
        c.add("bad\n02001234:63\n\nskip\n02001238:FF")
        val rows = c.state.value.rows
        c.setEnabled(rows[1].cheat.id, true)
        val after = c.state.value.rows
        assertEquals("Line 1: nope", after[0].problem)
        assertNull(after[0].skipped)
        assertEquals("one at a time", after[1].skipped)
        assertEquals(emptyList<String>(), applied.last())
    }

    @Test
    fun `text that is not a code is reported and nothing is added`() {
        val c = controller().apply { load() }
        val r = c.add("hello there")
        assertEquals(0, r.added)
        assertTrue(r.issues.isNotEmpty())
        assertTrue(c.state.value.rows.isEmpty())
    }

    @Test
    fun `delete, rename and type change are saved`() {
        val c = controller().apply { load() }
        c.add("A\n02001234:63\n\nB\n02001238:FF")
        val (a, b) = c.state.value.rows.map { it.cheat.id }
        c.remove(a)
        c.rename(b, "  Gold  ")
        c.setFormat(b, CodeFormat.GBA_GAMESHARK_V1)
        val again = controller().apply { load() }.state.value.rows.single().cheat
        assertEquals("Gold", again.name)
        assertEquals(CodeFormat.GBA_GAMESHARK_V1, again.format)
    }

    @Test
    fun `a list from a newer build is never overwritten`() {
        dir().mkdirs()
        val file = File(dir(), CheatStore.FILE_NAME).apply { writeText("{\"schemaVersion\":99,\"cheats\":[]}") }
        val c = controller().apply { load() }
        assertTrue(c.state.value.notes.single().startsWith("The cheat list could not be read"))
        assertEquals(0, c.add("HP\n02001234:63").added)
        assertEquals("{\"schemaVersion\":99,\"cheats\":[]}", file.readText())
    }
}
