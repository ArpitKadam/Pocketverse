// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.core

import com.pocketverse.cheats.core.api.CheatText
import com.pocketverse.cheats.core.api.ParsedCheat
import com.pocketverse.core.model.api.Platform
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CheatTextTest {
    private fun gba(text: String) = CheatText.parse(text, Platform.GBA)
    private fun nds(text: String) = CheatText.parse(text, Platform.NDS)

    @Test
    fun `16 digit line is canonical with or without separator and in any case`() {
        val expected = listOf(ParsedCheat(null, listOf("0300ABCD 0000FFFF")))
        assertEquals(expected, gba("0300abcd 0000ffff").cheats)
        assertEquals(expected, gba("0300ABCD0000FFFF").cheats)
        assertEquals(expected, gba("0300ABCD\t0000FFFF").cheats)
    }

    @Test
    fun `title starts a cheat and following codes belong to it`() {
        val r = gba("Infinite HP\n0300ABCD 0000FFFF\n0300ABCF 00000001\n\nMax Money\n0300AAAA 12345678")
        assertEquals(
            listOf(
                ParsedCheat("Infinite HP", listOf("0300ABCD 0000FFFF", "0300ABCF 00000001")),
                ParsedCheat("Max Money", listOf("0300AAAA 12345678")),
            ),
            r.cheats,
        )
        assertTrue(r.issues.isEmpty())
    }

    @Test
    fun `codes before any title form an unnamed cheat`() {
        assertEquals(listOf(ParsedCheat(null, listOf("0300ABCD 0000FFFF"))), gba("0300ABCD 0000FFFF").cheats)
    }

    @Test
    fun `hash prefix is dropped from titles and CRLF and BOM are accepted`() {
        val r = gba("﻿# Walk through walls\r\n0300ABCD 0000FFFF\r\n")
        assertEquals(listOf(ParsedCheat("Walk through walls", listOf("0300ABCD 0000FFFF"))), r.cheats)
    }

    @Test
    fun `plus joins code lines but a title with a plus stays a title`() {
        assertEquals(listOf("0300ABCD 0000FFFF", "0300ABCF 00000001"), gba("0300ABCD 0000FFFF+0300ABCF 00000001").cheats.single().lines)
        val r = gba("Walk+Run\n0300ABCD 0000FFFF")
        assertEquals("Walk+Run", r.cheats.single().name)
    }

    @Test
    fun `trailing description is dropped from code lines but kept in titles`() {
        assertEquals(listOf("0300ABCD 0000FFFF"), gba("0300ABCD 0000FFFF ; infinite hp").cheats.single().lines)
        assertEquals("Rare candy; all items", gba("Rare candy; all items\n0300ABCD 0000FFFF").cheats.single().name)
    }

    @Test
    fun `gba raw address value forms are recognised in three widths`() {
        val r = gba("03001234:FF\n03001236:ABCD\n03001238:DEADBEEF")
        assertEquals(listOf("03001234:FF", "03001236:ABCD", "03001238:DEADBEEF"), r.cheats.single().lines)
    }

    @Test
    fun `raw address value is rejected on a DS game`() {
        val r = nds("02001234:FF")
        assertTrue(r.cheats.isEmpty())
        assertTrue(r.issues.single().isError)
    }

    @Test
    fun `12 digit code breaker lines work on GBA and are rejected on DS`() {
        assertEquals(listOf("0300ABCD FFFF"), gba("0300ABCDFFFF").cheats.single().lines)
        assertEquals(listOf("0300ABCD FFFF"), gba("0300ABCD FFFF").cheats.single().lines)
        val r = nds("0300ABCD FFFF")
        assertTrue(r.cheats.isEmpty())
        assertTrue(r.issues.single().isError)
    }

    @Test
    fun `a DS code pasted on one line is split into pairs but GBA wants one per line`() {
        assertEquals(
            listOf("0A001234 000000FF", "1A001236 0000ABCD"),
            nds("0A001234 000000FF 1A001236 0000ABCD").cheats.single().lines,
        )
        assertEquals(listOf("0A001234 000000FF", "1A001236 0000ABCD"), nds("0A001234000000FF,1A0012360000ABCD").cheats.single().lines)
        val r = gba("0A001234 000000FF 1A001236 0000ABCD")
        assertTrue(r.cheats.isEmpty())
        assertTrue(r.issues.single().isError)
    }

    @Test
    fun `letter O is read as zero with a warning`() {
        val r = nds("O2001234 0000OOFF")
        assertEquals(listOf("02001234 000000FF"), r.cheats.single().lines)
        val issue = r.issues.single()
        assertFalse(issue.isError)
        assertEquals(1, issue.line)
    }

    @Test
    fun `hex looking line of the wrong length is an error but short words are titles`() {
        val bad = gba("0300ABCD 0000FF")
        assertTrue(bad.cheats.isEmpty())
        assertTrue(bad.issues.single().isError)
        // "Facade" is all hex letters but has no digit and is short: a title.
        assertEquals("Facade", gba("Facade\n0300ABCD 0000FFFF").cheats.single().name)
    }

    @Test
    fun `error lines are skipped and reported with their line number`() {
        val r = gba("Boost\n0300ABCD 0000FFFF\n0300ABCD 0000FF\n0300ABCF 00000001")
        assertEquals(listOf("0300ABCD 0000FFFF", "0300ABCF 00000001"), r.cheats.single().lines)
        assertEquals(listOf(3), r.issues.filter { it.isError }.map { it.line })
    }

    @Test
    fun `a title with no codes is reported`() {
        val r = gba("Lonely\nSecond\n0300ABCD 0000FFFF")
        assertEquals(listOf(ParsedCheat("Second", listOf("0300ABCD 0000FFFF"))), r.cheats)
        assertEquals(1, r.issues.size)
        assertFalse(r.issues.single().isError)
    }
}
