// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StateSlotsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val slots by lazy { StateSlots(testRequest(tmp.root).paths) }

    @Test
    fun `file names follow the storage layout`() {
        assertEquals(File(tmp.root, "state/quick.state"), slots.file(StateSlot.Quick))
        assertEquals(File(tmp.root, "state/slot5.state"), slots.file(StateSlot.Numbered(5)))
        assertEquals(File(tmp.root, "autostate/auto.state"), slots.file(StateSlot.Auto))
    }

    @Test
    fun `the list is quick then one to eight, all empty in a new game`() {
        val list = slots.list()
        assertEquals(listOf("quick") + (1..8).map { "slot$it" }, list.map { it.slot.id })
        assertTrue(list.all { it.isEmpty && it.thumbnail == null })
    }

    @Test
    fun `a filled slot reports its time and thumbnail, and delete removes both`() {
        val f = slots.file(StateSlot.Numbered(2)).also { it.parentFile!!.mkdirs(); it.writeBytes(byteArrayOf(1)); it.setLastModified(1_700_000_000_000) }
        File(f.parentFile, "slot2.png").writeBytes(byteArrayOf(2))
        val info = slots.info(StateSlot.Numbered(2))
        assertFalse(info.isEmpty)
        assertEquals(1_700_000_000_000, info.savedAtMillis)
        assertNotNull(info.thumbnail)
        slots.delete(StateSlot.Numbered(2))
        assertTrue(slots.info(StateSlot.Numbered(2)).isEmpty)
        assertFalse(File(f.parentFile, "slot2.png").exists())
    }

    @Test
    fun `an empty file is an empty slot, and a thumbnail without a state is ignored`() {
        slots.file(StateSlot.Quick).also { it.parentFile!!.mkdirs(); it.writeBytes(ByteArray(0)) }
        File(tmp.root, "state/quick.png").writeBytes(byteArrayOf(2))
        val info = slots.info(StateSlot.Quick)
        assertTrue(info.isEmpty)
        assertNull(info.thumbnail)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `slot numbers outside one to eight are refused`() {
        StateSlot.Numbered(9)
    }
}
