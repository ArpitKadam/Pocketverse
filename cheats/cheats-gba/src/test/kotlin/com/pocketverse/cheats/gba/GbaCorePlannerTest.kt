// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.gba

import com.pocketverse.cheats.gba.api.CodeBreakerDecoder
import com.pocketverse.cheats.gba.api.GbaCorePlanner
import com.pocketverse.cheats.gba.api.GbaExecutor
import com.pocketverse.cheats.gba.api.GbaMemory
import com.pocketverse.cheats.gba.api.RawDecoder
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.Platform
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GbaCorePlannerTest {
    private class Ram : GbaMemory {
        val bytes = HashMap<UInt, Int>()
        override fun read(address: UInt, width: Int): UInt {
            if (address == 0x04000130u) return 0x3FFu
            var v = 0u
            for (k in 0 until width) v = v or ((bytes[address + k.toUInt()] ?: 0).toUInt() shl (8 * k))
            return v
        }

        override fun write(address: UInt, width: Int, value: UInt) {
            for (k in 0 until width) bytes[address + k.toUInt()] = ((value shr (8 * k)) and 0xFFu).toInt()
        }
    }

    private fun cheat(id: String, format: CodeFormat, vararg lines: String, enabled: Boolean = true) =
        CheatEntry(id, id, Platform.GBA, format, lines.toList(), enabled)

    @Test
    fun `raw lines become Code Breaker writes that leave the same memory`() {
        val raw = listOf("02001234:63", "03000050:BEEF", "03000060:DEADBEEF", "0400000C:00FF")
        val plan = GbaCorePlanner.plan(listOf(cheat("a", CodeFormat.GBA_RAW_VBA, *raw.toTypedArray())))
        assertTrue(plan.skipped.isEmpty())
        val sent = plan.codes.single().text.split('+')
        assertEquals(5, sent.size) // the 32 bit write is two half word writes

        val expected = Ram().also { GbaExecutor.run(RawDecoder.decode(raw), it, false) }
        val actual = Ram().also { GbaExecutor.run(CodeBreakerDecoder.decode(sent, encrypted = false), it, false) }
        assertEquals(expected.bytes, actual.bytes)
    }

    @Test
    fun `a raw write into the ROM is skipped with a reason`() {
        val plan = GbaCorePlanner.plan(listOf(cheat("a", CodeFormat.GBA_RAW_VBA, "08000100:12")))
        assertTrue(plan.codes.isEmpty())
        assertEquals("a", plan.skipped.single().cheatId)
    }

    @Test
    fun `disabled cheats and other platforms are left out silently`() {
        val off = cheat("a", CodeFormat.GBA_RAW_VBA, "02001234:63", enabled = false)
        val ds = CheatEntry("b", "b", Platform.NDS, CodeFormat.NDS_ACTION_REPLAY, listOf("02001234 00000063"), true)
        val plan = GbaCorePlanner.plan(listOf(off, ds))
        assertTrue(plan.codes.isEmpty() && plan.skipped.isEmpty())
    }

    @Test
    fun `one 16 digit family runs at a time and the rest are skipped`() {
        // The same lines as the detector tests: plain GameShark and plain PAR v3, both detected as such by mGBA's rule.
        val gs = cheat("gs", CodeFormat.GBA_GAMESHARK_V1_RAW, "03001234 000000FF", "13001236 0000ABCD")
        val par = cheat("par", CodeFormat.GBA_PAR_V3_RAW, "00300000 00000078", "02300002 00005678")
        val plan = GbaCorePlanner.plan(listOf(gs, par))
        assertEquals(listOf("gs"), plan.codes.map { it.cheatId })
        assertEquals(listOf("par"), plan.skipped.map { it.cheatId })
        assertEquals("03001234 000000FF+13001236 0000ABCD", plan.codes.single().text)
    }

    @Test
    fun `a format the emulator would read differently is skipped`() {
        // These lines are plain GameShark to mGBA; forcing PAR would make the core run them as GameShark.
        val plan = GbaCorePlanner.plan(listOf(cheat("x", CodeFormat.GBA_PAR_V3_RAW, "03001234 000000FF", "13001236 0000ABCD")))
        assertTrue(plan.codes.isEmpty())
        assertEquals("x", plan.skipped.single().cheatId)
    }

    @Test
    fun `a bad line skips only its cheat, with the line number`() {
        val plan = GbaCorePlanner.plan(listOf(cheat("bad", CodeFormat.GBA_RAW_VBA, "02001234:6"), cheat("ok", CodeFormat.GBA_RAW_VBA, "02001234:63")))
        assertEquals(listOf("ok"), plan.codes.map { it.cheatId })
        assertTrue(plan.skipped.single().reason.startsWith("Line 1"))
    }

    @Test
    fun `plain Code Breaker lines go first and a second master code is refused`() {
        val seed1 = cheat("m1", CodeFormat.GBA_CODEBREAKER, "9A1B2C3D 4E5F")
        val seed2 = cheat("m2", CodeFormat.GBA_CODEBREAKER, "9A1B2C3D 4E5F")
        val raw = cheat("raw", CodeFormat.GBA_RAW_VBA, "02001234:63")
        val plan = GbaCorePlanner.plan(listOf(seed1, seed2, raw))
        assertEquals(listOf("raw", "m1"), plan.codes.map { it.cheatId })
        assertEquals(listOf("m2"), plan.skipped.map { it.cheatId })
    }
}
