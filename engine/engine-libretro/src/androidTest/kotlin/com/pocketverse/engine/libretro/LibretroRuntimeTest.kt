// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.libretro

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketverse.core.model.api.ContentHash
import com.pocketverse.core.model.api.EngineRef
import com.pocketverse.core.model.api.GameRecord
import com.pocketverse.core.model.api.HashMethod
import com.pocketverse.core.model.api.ImportInfo
import com.pocketverse.core.model.api.LaunchSpec
import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.RomInfo
import com.pocketverse.core.model.api.SourceKind
import com.pocketverse.engine.api.api.EngineLaunchRequest
import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.ExitReason
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.api.api.LoadResult
import com.pocketverse.engine.api.api.PadButton
import com.pocketverse.engine.api.api.StateContainer
import com.pocketverse.engine.api.api.StateHeader
import com.pocketverse.engine.api.api.StateResult
import com.pocketverse.engine.libretro.api.LibretroEngineProvider
import java.io.File
import java.time.Instant
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Runs the real mGBA core on a device with a synthetic ROM (header plus an endless loop; it draws nothing).
 * Needs the core in `src/main/jniLibs/arm64-v8a/libmgba_libretro.so` (tools/build-cores.sh).
 */
class LibretroRuntimeTest {
    private lateinit var context: Context
    private lateinit var root: File
    private lateinit var paths: GamePaths
    private lateinit var record: GameRecord

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        root = File(context.cacheDir, "engine-test").apply { deleteRecursively(); mkdirs() }
        paths = GamePaths(File(root, "game"), File(root, "save"), File(root, "state"), File(root, "autostate"), File(root, "cheats"), File(root, "engine"))
        paths.game.mkdirs()
        File(paths.game, "loop.gba").writeBytes(syntheticRom())
        record = GameRecord(
            id = "00000001", title = "Loop", platform = Platform.GBA, engine = EngineRef("libretro-mgba"), launch = LaunchSpec("loop.gba"),
            hash = ContentHash("00000001" + "0".repeat(56), HashMethod.ROM), import = ImportInfo(Instant.EPOCH, "loop.gba", SourceKind.FILE, "0"),
            rom = RomInfo("AAAA", "LOOP", 1),
        )
    }

    /** The engine contract is main-thread; instrumentation tests run on another thread. */
    private fun <T> onMain(block: () -> T): T {
        val task = FutureTask(Callable { block() })
        Handler(Looper.getMainLooper()).post(task)
        return task.get()
    }

    @Test
    fun loads_runs_saves_state_and_stops_cleanly() {
        val provider = LibretroEngineProvider(context)
        val engine = onMain { provider.create(EngineRef("libretro-mgba")) }
        var failure: String? = null
        engine.failureListener = { failure = it }
        var ready = false
        engine.readyListener = { ready = true }

        val battery = File(paths.save, "loop.sav").also { it.parentFile!!.mkdirs(); it.writeBytes(savePattern) }
        assertEquals(LoadResult.Loaded, onMain { engine.load(EngineLaunchRequest(record, paths)) })
        // Before the view is on screen the core does not exist; these must be refused, not crash.
        val state = File(paths.state, "slot1.state")
        assertTrue(onMain { engine.saveState(state) } is StateResult.Failed)
        onMain { engine.setButton(PadButton.A, true); engine.setButton(PadButton.A, false) }

        onMain { engine.start() }
        HostActivity.pending = engine.view as View
        val scenario = ActivityScenario.launch(HostActivity::class.java)
        try {
            val deadline = System.currentTimeMillis() + 15_000
            var saved: StateResult = StateResult.Failed("never tried")
            while (saved !is StateResult.Done && System.currentTimeMillis() < deadline) {
                Thread.sleep(250)
                saved = onMain { engine.saveState(state) }
            }
            assertEquals(StateResult.Done, saved)
            // The save we put in save/ went into the core; flushing writes the core's copy back out unchanged.
            battery.delete()
            onMain { engine.flushSave() }
            // (mGBA pads a cartridge of unknown save type up to 128 KiB, so compare what we put in.)
            assertArrayEquals(savePattern, battery.readBytes().copyOf(savePattern.size))
            assertTrue(state.length() > 1000)
            // The state carries the Pocketverse header, and a thumbnail sits next to it.
            assertEquals("PVST", String(state.readBytes().copyOf(4)))
            // The picture is copied in the background: give it a moment.
            val thumb = File(paths.state, "slot1.png")
            val thumbDeadline = System.currentTimeMillis() + 3000
            while (!thumb.exists() && System.currentTimeMillis() < thumbDeadline) Thread.sleep(50)
            assertTrue("thumbnail", thumb.length() > 0)
            assertTrue("ready listener", ready)
            onMain { engine.setButton(PadButton.A, true); engine.setButton(PadButton.A, false) }
            assertEquals(StateResult.Done, onMain { engine.loadState(state) })
            assertTrue(onMain { engine.loadState(File(root, "missing.state")) } is StateResult.Failed)
            // A state written for another game is refused by name, not fed to the core.
            val foreign = File(paths.state, "foreign.state")
            StateContainer.write(foreign, StateHeader("libretro-mgba", "mgba-662dada", "ff".repeat(32)), ByteArray(100))
            val refused = onMain { engine.loadState(foreign) } as StateResult.Failed
            assertTrue(refused.message, refused.message.contains("different game"))
            // Garbage is not a state either.
            val junk = File(paths.state, "junk.state").also { it.writeBytes(ByteArray(500) { 7 }) }
            assertTrue(onMain { engine.loadState(junk) } is StateResult.Failed)

            onMain { engine.pause() }
            onMain { engine.resume() }
            Thread.sleep(500)
        } finally {
            HostActivity.pending = null
        }
        val result = onMain { engine.stop() }
        scenario.close()
        onMain { engine.close() }

        assertEquals(ExitReason.USER_QUIT, result.reason)
        assertTrue("play time ${result.playTimeMillis}", result.playTimeMillis in 500..30_000)
        assertEquals(null, failure)
        assertEquals(EngineState.CLOSED, engine.lifecycle.state)
    }

    @Test
    fun a_missing_rom_is_refused_without_starting_anything() {
        File(paths.game, "loop.gba").delete()
        val engine = onMain { LibretroEngineProvider(context).create(EngineRef("libretro-mgba")) }
        val r = onMain { engine.load(EngineLaunchRequest(record, paths)) }
        assertTrue(r is LoadResult.Failed)
        onMain { engine.close() }
    }

    private val savePattern = ByteArray(32768) { (it * 7).toByte() }

    private fun syntheticRom(): ByteArray {
        val rom = ByteArray(0x200)
        // 0x00: ARM `b 0xC0`; 0xC0: ARM `b .` (an endless loop)
        byteArrayOf(0x2E, 0x00, 0x00, 0xEA.toByte()).copyInto(rom, 0)
        byteArrayOf(0xFE.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xEA.toByte()).copyInto(rom, 0xC0)
        "LOOP".toByteArray().copyInto(rom, 0xA0)
        "ALPE".toByteArray().copyInto(rom, 0xAC)
        "01".toByteArray().copyInto(rom, 0xB0)
        "SRAM_V113".toByteArray().copyInto(rom, 0x1E0) // tells the core this cartridge has 32 KiB of battery RAM
        rom[0xB2] = 0x96.toByte()
        var sum = 0
        for (i in 0xA0..0xBC) sum += rom[i].toInt() and 0xFF
        rom[0xBD] = (-(sum + 0x19)).toByte()
        return rom
    }
}
