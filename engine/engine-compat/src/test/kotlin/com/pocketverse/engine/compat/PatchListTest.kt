// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.compat

import com.pocketverse.engine.compat.api.Patch
import com.pocketverse.engine.compat.api.PatchEngine
import com.pocketverse.engine.compat.api.PatchFileException
import com.pocketverse.engine.compat.api.PatchList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PatchListTest {
    private fun rgss(id: String, find: String, replace: String, games: Set<String> = emptySet(), file: String? = null) =
        Patch(id, PatchEngine.RGSS, find, replace, games, file)

    @Test
    fun replacesEveryOccurrenceAndReportsTheId() {
        val list = PatchList(listOf(rgss("a", "foo", "bar")))
        val r = list.apply(PatchEngine.RGSS, "g1", "Main", "foo foo baz")
        assertEquals("bar bar baz", r.text)
        assertEquals(listOf("a"), r.applied)
    }

    @Test
    fun aPatchWhoseTextIsNotFoundIsNotReported() {
        val list = PatchList(listOf(rgss("a", "zzz", "y")))
        val r = list.apply(PatchEngine.RGSS, "g1", "Main", "foo")
        assertEquals("foo", r.text)
        assertTrue(r.applied.isEmpty())
    }

    @Test
    fun matchingIsLiteralNotRegex() {
        val list = PatchList(listOf(rgss("a", "a.c", "X")))
        assertEquals("abc X", list.apply(PatchEngine.RGSS, "g", "S", "abc a.c").text)
    }

    @Test
    fun patchesApplyInOrderSoALaterOneSeesTheEarlierResult() {
        val list = PatchList(listOf(rgss("1", "a", "b"), rgss("2", "b", "c")))
        val r = list.apply(PatchEngine.RGSS, "g", "S", "a")
        assertEquals("c", r.text)
        assertEquals(listOf("1", "2"), r.applied)
    }

    @Test
    fun gameAndEngineAndFileFiltersAreHonoured() {
        val list = PatchList(
            listOf(
                rgss("only-g1", "x", "1", games = setOf("g1")),
                rgss("only-main", "x", "2", file = "Main"),
                Patch("renpy-one", PatchEngine.RENPY, "x", "3"),
            ),
        )
        assertEquals("1", list.apply(PatchEngine.RGSS, "g1", "Other", "x").text)
        assertEquals("x", list.apply(PatchEngine.RGSS, "g2", "Other", "x").text)
        assertEquals("1", list.apply(PatchEngine.RGSS, "g1", "Main", "x").text)
        assertEquals("3", list.apply(PatchEngine.RENPY, "g9", "script.rpy", "x").text)
    }

    @Test
    fun fileNamesCompareWithoutCaseAndReadBackslashesAsSlashes() {
        val p = Patch("a", PatchEngine.RENPY, "x", "y", file = "Game\\Script.rpy")
        assertTrue(p.appliesToFile("game/script.RPY"))
        assertTrue(!p.appliesToFile("game/other.rpy"))
    }

    @Test
    fun replacementMayBeEmptyAndFindMayNot() {
        assertEquals("ac", PatchList(listOf(rgss("a", "b", ""))).apply(PatchEngine.RGSS, "g", "S", "abc").text)
        assertThrows(IllegalArgumentException::class.java) { rgss("a", "", "x") }
    }

    @Test
    fun duplicateIdsAreRefused() {
        assertThrows(IllegalArgumentException::class.java) { PatchList(listOf(rgss("a", "x", "y"), rgss("a", "p", "q"))) }
    }

    @Test
    fun roundTripsThroughJson() {
        val list = PatchList(
            listOf(
                Patch("a", PatchEngine.RGSS, "x\n\"q\"", "y", games = setOf("g2", "g1"), file = "Main", note = "why"),
                Patch("b", PatchEngine.RENPY, "p", ""),
            ),
        )
        val loaded = PatchList.decode(list.encode())
        assertTrue(loaded.skipped.isEmpty())
        assertEquals(list.patches, loaded.list.patches)
    }

    @Test
    fun damagedEntriesAreSkippedWithAReasonAndGoodOnesKept() {
        val text = """
            {"schemaVersion":1,"patches":[
              {"id":"ok","engine":"rgss","find":"a","replace":"b"},
              {"id":"bad-engine","engine":"nope","find":"a","replace":"b"},
              {"id":"empty-find","engine":"rgss","find":"","replace":"b"},
              {"engine":"rgss","find":"a","replace":"b"},
              {"id":"ok","engine":"rgss","find":"c","replace":"d"},
              "text"
            ]}
        """.trimIndent()
        val loaded = PatchList.decode(text)
        assertEquals(listOf("ok"), loaded.list.patches.map { it.id })
        assertEquals(5, loaded.skipped.size)
        assertTrue(loaded.skipped[0].startsWith("entry 2"))
    }

    @Test
    fun aNewerOrBrokenFileIsRefused() {
        assertThrows(PatchFileException::class.java) { PatchList.decode("""{"schemaVersion":2,"patches":[]}""") }
        assertThrows(PatchFileException::class.java) { PatchList.decode("not json") }
        assertThrows(PatchFileException::class.java) { PatchList.decode("""{"patches":[]}""") }
        assertThrows(PatchFileException::class.java) { PatchList.decode("""{"schemaVersion":1}""") }
    }

    @Test
    fun engineJsonHoldsOnlyThePatchesForThatGame() {
        val list = PatchList(
            listOf(
                rgss("a", "x", "y", games = setOf("g1"), file = "Main"),
                rgss("b", "p", "q", games = setOf("g2")),
                Patch("c", PatchEngine.RENPY, "r", "s"),
            ),
        )
        assertEquals("""[{"id":"a","file":"Main","find":"x","replace":"y"}]""", list.engineJson(PatchEngine.RGSS, "g1"))
        assertEquals("[]", list.engineJson(PatchEngine.RGSS, "g3"))
    }
}
