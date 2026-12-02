// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import android.content.Context
import android.view.View
import com.pocketverse.core.model.api.ContentHash
import com.pocketverse.core.model.api.EngineRef
import com.pocketverse.core.model.api.GameRecord
import com.pocketverse.core.model.api.HashMethod
import com.pocketverse.core.model.api.ImportInfo
import com.pocketverse.core.model.api.LaunchSpec
import com.pocketverse.core.model.api.Platform
import com.pocketverse.core.model.api.RomInfo
import com.pocketverse.core.model.api.SourceKind
import com.pocketverse.engine.api.api.EngineCapabilities
import com.pocketverse.engine.api.api.EngineLaunchRequest
import com.pocketverse.engine.api.api.EngineLifecycle
import com.pocketverse.engine.api.api.EngineProvider
import com.pocketverse.engine.api.api.EngineResult
import com.pocketverse.engine.api.api.EngineRuntime
import com.pocketverse.engine.api.api.EngineState
import com.pocketverse.engine.api.api.ExitReason
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.api.api.LoadResult
import com.pocketverse.engine.api.api.PadButton
import com.pocketverse.engine.api.api.StateResult
import java.io.File
import java.time.Instant

class FakeEngine(override val view: Any, private val loadResult: LoadResult = LoadResult.Loaded) : EngineRuntime {
    override val capabilities = EngineCapabilities(saveStates = true, memoryCheats = true, dualScreen = false)
    override val lifecycle = EngineLifecycle()
    override var failureListener: ((String) -> Unit)? = null
    override var readyListener: (() -> Unit)? = null
    var loadStateResult: StateResult = StateResult.Done
    val calls = mutableListOf<String>()
    val buttons = mutableListOf<Pair<PadButton, Boolean>>()
    val cheatCodes = mutableListOf<List<String>>()
    override fun setCheatCodes(codes: List<String>) { cheatCodes += codes }

    override fun load(request: EngineLaunchRequest): LoadResult {
        calls += "load"
        if (loadResult == LoadResult.Loaded) lifecycle.move(EngineState.LOADED)
        return loadResult
    }
    override fun start() { calls += "start"; lifecycle.move(EngineState.RUNNING) }
    override fun pause() { calls += "pause"; lifecycle.move(EngineState.PAUSED) }
    override fun resume() { calls += "resume"; lifecycle.move(EngineState.RUNNING) }
    override fun flushSave() { calls += "flush" }
    override fun saveState(target: File): StateResult {
        calls += "save:${target.name}"
        target.parentFile?.mkdirs()
        target.writeBytes(byteArrayOf(1, 2, 3))
        return StateResult.Done
    }
    override fun loadState(source: File): StateResult { calls += "load:${source.name}"; return loadStateResult }
    override fun setButton(button: PadButton, pressed: Boolean) { buttons += button to pressed }
    override fun setTouch(x: Float, y: Float, pressed: Boolean) = Unit
    override fun setSpeed(multiplier: Int) { calls += "speed:$multiplier" }
    override fun captureScreenshot(target: File): StateResult { calls += "shot:${target.parentFile?.name}/${target.name}"; return StateResult.Done }
    override fun stop(reason: ExitReason): EngineResult { calls += "stop"; lifecycle.move(EngineState.STOPPED); return EngineResult(reason, 1234) }
    override fun close() { calls += "close"; if (lifecycle.state != EngineState.CLOSED) lifecycle.move(EngineState.CLOSED) }
}

class FakeProvider(val engines: MutableList<FakeEngine>, private val supported: Boolean = true) : EngineProvider {
    constructor(engine: FakeEngine?, supported: Boolean = true) : this(listOfNotNull(engine).toMutableList(), supported)

    val engine: FakeEngine? get() = engines.firstOrNull()

    override fun supports(engine: EngineRef) = supported
    override fun capabilities(engine: EngineRef) = EngineCapabilities(saveStates = true, memoryCheats = true, dualScreen = false)
    override fun create(engine: EngineRef): EngineRuntime = engines.removeAt(0)
}

fun testRequest(root: File): EngineLaunchRequest {
    val record = GameRecord(
        id = "00000001", title = "Test", platform = Platform.GBA, engine = EngineRef("libretro-mgba"), launch = LaunchSpec("t.gba"),
        hash = ContentHash("00000001" + "0".repeat(56), HashMethod.ROM), import = ImportInfo(Instant.EPOCH, "t.gba", SourceKind.FILE, "0"),
        rom = RomInfo("AAAA", "T", 1),
    )
    return EngineLaunchRequest(record, GamePaths(File(root, "game"), File(root, "save"), File(root, "state"), File(root, "autostate"), File(root, "cheats"), File(root, "engine")))
}

fun fakeView(context: Context): View = View(context)
