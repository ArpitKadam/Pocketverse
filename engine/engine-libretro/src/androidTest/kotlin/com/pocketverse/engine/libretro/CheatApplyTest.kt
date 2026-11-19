// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.libretro

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketverse.cheats.core.api.CorePlan
import com.pocketverse.cheats.gba.api.GbaCorePlanner
import com.pocketverse.cheats.nds.api.NdsCorePlanner
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CodeFormat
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
import com.pocketverse.engine.api.api.EngineRuntime
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.api.api.LoadResult
import com.pocketverse.engine.api.api.StateResult
import com.pocketverse.engine.libretro.api.LibretroEngineProvider
import java.io.File
import java.time.Instant
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Cheats on the real cores, on a device (P4-7 device check). The ROMs are synthetic programs that only loop, so
 * nothing but the cheat writes the marker into memory; the state saved by the core shows whether it is there.
 * A state saved before the cheat is loaded afterwards to wipe the marker, which shows that the cheat is re-applied
 * by itself (mGBA) or by the per-frame calls (melonDS).
 */
class CheatApplyTest {
    private lateinit var context: Context
    private lateinit var root: File
    private lateinit var paths: GamePaths

    // 0xDEADBEEF then 0xCAFEBABE, little endian, next to each other.
    private val marker = byteArrayOf(0xEF.toByte(), 0xBE.toByte(), 0xAD.toByte(), 0xDE.toByte(), 0xBE.toByte(), 0xBA.toByte(), 0xFE.toByte(), 0xCA.toByte())

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        root = File(context.cacheDir, "cheat-test").apply { deleteRecursively(); mkdirs() }
        paths = GamePaths(File(root, "game"), File(root, "save"), File(root, "state"), File(root, "autostate"), File(root, "cheats"), File(root, "engine"))
        paths.game.mkdirs()
    }

    private fun <T> onMain(block: () -> T): T {
        val task = FutureTask(Callable { block() })
        Handler(Looper.getMainLooper()).post(task)
        return task.get()
    }

    private fun contains(file: File): Boolean {
        val bytes = file.readBytes()
        outer@ for (i in 0..bytes.size - marker.size) {
            for (k in marker.indices) if (bytes[i + k] != marker[k]) continue@outer
            return true
        }
        return false
    }

    private fun record(platform: Platform, engine: String, file: String) = GameRecord(
        id = "00000002", title = "Loop", platform = platform, engine = EngineRef(engine), launch = LaunchSpec(file),
        hash = ContentHash("00000002" + "0".repeat(56), HashMethod.ROM), import = ImportInfo(Instant.EPOCH, file, SourceKind.FILE, "0"),
        rom = RomInfo("AAAA", "LOOP", 1),
    )

    /** Runs [engineId] on [file], applies [plan] and checks the marker appears, is wiped by a state load, and returns. */
    private fun run(platform: Platform, engineId: String, file: String, plan: CorePlan) {
        assertTrue("planner skipped: ${plan.skipped}", plan.skipped.isEmpty() && plan.codes.isNotEmpty())
        val engine: EngineRuntime = onMain { LibretroEngineProvider(context).create(EngineRef(engineId)) }
        var failure: String? = null
        engine.failureListener = { failure = it }
        assertEquals(LoadResult.Loaded, onMain { engine.load(EngineLaunchRequest(record(platform, engineId, file), paths)) })
        onMain { engine.start() }
        HostActivity.pending = engine.view as View
        val scenario = ActivityScenario.launch(HostActivity::class.java)
        try {
            val before = File(paths.state, "before.state")
            val deadline = System.currentTimeMillis() + 20_000
            var saved: StateResult = StateResult.Failed("never tried")
            while (saved !is StateResult.Done && System.currentTimeMillis() < deadline) {
                Thread.sleep(250)
                saved = onMain { engine.saveState(before) }
            }
            assertEquals(StateResult.Done, saved)
            assertFalse("marker present before any cheat", contains(before))

            onMain { engine.setCheatCodes(plan.codes.map { it.text }) }
            Thread.sleep(1000)
            val on = File(paths.state, "on.state")
            assertEquals(StateResult.Done, onMain { engine.saveState(on) })
            assertTrue("cheat did not reach memory", contains(on))

            // Wipe the marker by going back to the state taken before the cheat; the cheat must put it back by itself.
            assertEquals(StateResult.Done, onMain { engine.loadState(before) })
            Thread.sleep(1000)
            val again = File(paths.state, "again.state")
            assertEquals(StateResult.Done, onMain { engine.saveState(again) })
            assertTrue("cheat was not applied again after the state load", contains(again))
        } finally {
            HostActivity.pending = null
        }
        onMain { engine.stop() }
        scenario.close()
        onMain { engine.close() }
        assertEquals(null, failure)
    }

    @Test
    fun gba_raw_cheat_reaches_memory_and_stays() {
        File(paths.game, "loop.gba").writeBytes(gbaRom())
        val cheat = CheatEntry("a", "marker", Platform.GBA, CodeFormat.GBA_RAW_VBA, listOf("02000100:DEADBEEF", "02000104:CAFEBABE"), enabled = true)
        run(Platform.GBA, "libretro-mgba", "loop.gba", GbaCorePlanner.plan(listOf(cheat)))
    }

    @Test
    fun ds_action_replay_cheat_reaches_memory_and_stays() {
        File(paths.game, "loop.nds").writeBytes(ndsRom())
        val cheat = CheatEntry("a", "marker", Platform.NDS, CodeFormat.NDS_ACTION_REPLAY, listOf("02300100 DEADBEEF", "02300104 CAFEBABE"), enabled = true)
        run(Platform.NDS, "libretro-melonds", "loop.nds", NdsCorePlanner.plan(listOf(cheat)))
    }

    private fun gbaRom(): ByteArray {
        val rom = ByteArray(0x200)
        byteArrayOf(0x2E, 0x00, 0x00, 0xEA.toByte()).copyInto(rom, 0)
        byteArrayOf(0xFE.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xEA.toByte()).copyInto(rom, 0xC0)
        "LOOP".toByteArray().copyInto(rom, 0xA0)
        "ALPE".toByteArray().copyInto(rom, 0xAC)
        "01".toByteArray().copyInto(rom, 0xB0)
        rom[0xB2] = 0x96.toByte()
        var sum = 0
        for (i in 0xA0..0xBC) sum += rom[i].toInt() and 0xFF
        rom[0xBD] = (-(sum + 0x19)).toByte()
        return rom
    }

    /** A DS cartridge with an ARM9 and an ARM7 program that are both `b .`, booted straight into RAM. */
    private fun ndsRom(): ByteArray {
        val rom = ByteArray(0x10000)
        fun word(at: Int, v: Int) { for (k in 0 until 4) rom[at + k] = (v shr (8 * k)).toByte() }
        "LOOP".toByteArray().copyInto(rom, 0)
        "ALPE".toByteArray().copyInto(rom, 0x0C)
        "01".toByteArray().copyInto(rom, 0x10)
        word(0x20, 0x4000); word(0x24, 0x02000000); word(0x28, 0x02000000); word(0x2C, 0x200)
        word(0x30, 0x8000); word(0x34, 0x02380000); word(0x38, 0x02380000); word(0x3C, 0x200)
        word(0x80, 0x10000); word(0x84, 0x4000)
        rom[0x14] = 0 // 128 KiB capacity
        val loop = byteArrayOf(0xFE.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xEA.toByte())
        loop.copyInto(rom, 0x4000)
        loop.copyInto(rom, 0x8000)
        return rom
    }
}
