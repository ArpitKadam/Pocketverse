// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.settings.api

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BootFilesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a dump is told apart by its size, whatever it was called`() {
        assertEquals(BootFile.BIOS7, BootFile.identify(16_384))
        assertEquals(BootFile.BIOS9, BootFile.identify(4_096))
        assertEquals(BootFile.FIRMWARE, BootFile.identify(262_144))
        assertNull(BootFile.identify(1234))
    }

    @Test
    fun `importing copies the file under its proper name and a wrong file is refused`() {
        val dir = File(tmp.root, ".system")
        val boot = BootFiles(dir)
        assertTrue(boot.status().none { it.present })
        val ok = boot.import("my arm7 dump.rom", ByteArray(16_384) { 1 })
        assertEquals(BootFile.BIOS7, ok.file)
        assertTrue(File(dir, "bios7.bin").isFile)
        val bad = boot.import("notes.txt", ByteArray(10))
        assertNull(bad.file)
        assertTrue(bad.message.contains("notes.txt"))
        assertEquals(listOf(true, false, false), boot.status().map { it.present })
    }

    @Test
    fun `a file of the wrong size under the right name does not count as present`() {
        val dir = File(tmp.root, ".system").apply { mkdirs() }
        File(dir, "bios9.bin").writeBytes(ByteArray(7))
        assertFalse(BootFiles(dir).status().first { it.file == BootFile.BIOS9 }.present)
    }

    @Test
    fun `the DS screen setting is stored and a bad value falls back to side by side`() {
        assertEquals("side", AppSettings().dsLayout)
        assertEquals("stacked", SettingsStore.decode(SettingsStore.encode(AppSettings(dsLayout = "stacked"))).dsLayout)
        assertEquals("side", SettingsStore.decode("{\"dsLayout\": \"diagonal\"}").dsLayout)
    }
}
