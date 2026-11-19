// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.libretro

import android.view.KeyEvent
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.api.api.PadButton
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SupportTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun paths(root: File = tmp.root) = GamePaths(File(root, "game"), File(root, "save"), File(root, "state"), File(root, "autostate"), File(root, "cheats"), File(root, "engine"))

    @Test
    fun `melonds cheat strings are padded to the 128 bytes the core copies, mgba strings are not`() {
        val ds = LibretroCore.forEngine("libretro-melonds")!!
        val gba = LibretroCore.forEngine("libretro-mgba")!!
        assertEquals(128, ds.cheatString("02001234 000003E7").length)
        assertEquals("02001234 000003E7", ds.cheatString("02001234 000003E7").trim())
        assertEquals(300, ds.cheatString("A".repeat(300)).length)
        assertEquals("03001234 000000FF", gba.cheatString("03001234 000000FF"))
        assertTrue(ds.cheatsEveryFrame)
        assertFalse(gba.cheatsEveryFrame)
    }

    @Test
    fun `every pad button maps to a distinct android key`() {
        val codes = PadButton.entries.map { PadKeys.keyCode(it) }
        assertEquals(PadButton.entries.size, codes.toSet().size)
        assertEquals(KeyEvent.KEYCODE_BUTTON_A, PadKeys.keyCode(PadButton.A))
        assertEquals(KeyEvent.KEYCODE_DPAD_LEFT, PadKeys.keyCode(PadButton.LEFT))
        assertEquals(KeyEvent.KEYCODE_BUTTON_L1, PadKeys.keyCode(PadButton.L))
    }

    @Test
    fun `the battery save is named after the rom and lives in save`() {
        val f = BatteryFile.of(paths(), "Pokemon Emerald.gba")
        assertEquals(File(tmp.root, "save/Pokemon Emerald.sav"), f)
    }

    @Test
    fun `a battery save round trips, and empty data writes nothing`() {
        val f = BatteryFile.of(paths(), "a.gba")
        assertNull(BatteryFile.read(f))
        BatteryFile.write(f, ByteArray(0))
        assertFalse(f.exists())
        BatteryFile.write(f, byteArrayOf(1, 2, 3))
        assertArrayEquals(byteArrayOf(1, 2, 3), BatteryFile.read(f))
        BatteryFile.write(f, byteArrayOf(9))
        assertArrayEquals(byteArrayOf(9), BatteryFile.read(f))
        assertFalse(File(f.path + ".tmp").exists())
    }

    @Test
    fun `an empty existing save file reads as no save`() {
        val f = BatteryFile.of(paths(), "a.gba").also { it.parentFile!!.mkdirs(); it.writeBytes(ByteArray(0)) }
        assertNull(BatteryFile.read(f))
    }

    @Test
    fun `play clock counts only running time`() {
        var now = 0L
        val c = PlayClock { now }
        c.start(); now = 1_000; c.pause()
        now = 5_000 // paused: not counted
        c.start(); now = 5_500
        assertEquals(1_500, c.totalMillis())
        c.pause(); now = 9_999
        assertEquals(1_500, c.totalMillis())
    }

    @Test
    fun `starting twice does not reset the clock`() {
        var now = 0L
        val c = PlayClock { now }
        c.start(); now = 100; c.start(); now = 300
        assertEquals(300, c.totalMillis())
    }

    @Test
    fun `engine ids resolve to cores`() {
        assertEquals("libmgba_libretro.so", LibretroCore.forEngine("libretro-mgba")!!.fileName)
        assertNull(LibretroCore.forEngine("mkxp"))
        assertNotNull(failureMessage(1))
        assertFalse(failureMessage(1) == failureMessage(-1))
    }

    @Test
    fun `melonds is a dual screen core that takes absolute touch`() {
        val core = LibretroCore.forEngine("libretro-melonds")!!
        assertEquals("libmelonds_libretro.so", core.fileName)
        assertTrue(core.dualScreen)
        assertEquals("Touch", core.options["melonds_touch_mode"])
        assertEquals(MELONDS_STACKED, core.options[MELONDS_LAYOUT_KEY])
        assertFalse(LibretroCore.forEngine("libretro-mgba")!!.dualScreen)
        // melonDS keeps its own save file; mGBA hands its save RAM to the host
        assertTrue(core.ownsSaveFile)
        assertFalse(LibretroCore.forEngine("libretro-mgba")!!.ownsSaveFile)
    }

    @Test
    fun `every core has its own state tag so states never cross cores`() {
        val tags = LibretroCore.ALL.map { it.stateTag }
        assertEquals(tags.size, tags.toSet().size)
    }
}
