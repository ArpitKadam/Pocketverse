// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.api.api

import com.pocketverse.core.model.api.EngineRef
import com.pocketverse.core.model.api.GameRecord
import java.io.File

/**
 * What an engine can do. Features read this and hide or disable what is missing; they never assume.
 * (`docs/architecture/ENGINE_API.md`.)
 */
data class EngineCapabilities(
    /** Manual state slots and the automatic resume state. */
    val saveStates: Boolean,
    /** Cheats can be applied by writing game memory every frame (GBA, NDS). Script engines say false. */
    val memoryCheats: Boolean,
    /** The engine draws two screens that the host may lay out (NDS). */
    val dualScreen: Boolean,
    /** The engine needs real file paths, not content URIs (all of ours do). */
    val requiresRealPaths: Boolean = true,
)

/** The game's folders as plain paths. The engine reads `game`, and only ever writes the others. */
data class GamePaths(
    val game: File,
    val save: File,
    val state: File,
    val autostate: File,
    val cheats: File,
    /** Generated files (caches, compiled scripts, logs). Never written into [game]. */
    val engine: File,
    /**
     * Where the user's console BIOS and firmware files live (`bios7.bin`, `bios9.bin`, `firmware.bin`), shared by all
     * games: `<library>/.system`. Engines only read it. Without the files the DS core falls back to its built-in
     * open BIOS.
     */
    val system: File = File(engine, "system"),
    /** Pictures the player took, `<game>/screenshots`. Written by the app, never by the engine's own code. */
    val screenshots: File = File(save.parentFile ?: save, "screenshots"),
)

data class EngineLaunchRequest(
    val game: GameRecord,
    val paths: GamePaths,
)

/** A button on the virtual or physical pad. Both GBA and DS pads are covered; the GBA has no X or Y. */
enum class PadButton { A, B, X, Y, L, R, START, SELECT, UP, DOWN, LEFT, RIGHT }

/** How a dual-screen game's two screens are arranged in the engine's picture. Single-screen engines ignore it. */
enum class ScreenLayout {
    /** One above the other; for a phone held upright. */
    STACKED,

    /** Next to each other; for a phone held sideways. */
    SIDE_BY_SIDE,
}

enum class ExitReason {
    /** The player left. */
    USER_QUIT,

    /** The game itself ended (a script engine reached its exit). */
    GAME_ENDED,

    /** The engine failed while running. */
    CRASHED,
}

/** How a session ended. Handed to the library so it can update play time and decide on crash recovery. */
data class EngineResult(
    val reason: ExitReason,
    val playTimeMillis: Long,
    val message: String? = null,
)

sealed interface LoadResult {
    data object Loaded : LoadResult

    /** [message] is plain language for the user ("This ROM needs a BIOS file", not a stack trace). */
    data class Failed(val message: String) : LoadResult
}

sealed interface StateResult {
    data object Done : StateResult

    data class Failed(val message: String) : StateResult
}

/**
 * One running game. Created by an [EngineProvider], used by `feature-player`, never shared between games.
 *
 * Threading: all methods may be called from the main thread and return quickly. The engine runs its own
 * emulation thread. [close] must always be called, also after a crash.
 *
 * Order: [load], then [start]; [pause] and [resume] any number of times; [stop] once, then [close]. There is no reset:
 * starting over is a new engine (`PlayerController.reset`), because a core's own reset is not reliable under a host.
 */
interface EngineRuntime : AutoCloseable {
    val capabilities: EngineCapabilities
    val lifecycle: EngineLifecycle

    /**
     * Called when the engine fails after [load] returned (a bad ROM is only noticed once the core starts
     * running). The message is plain language. May be called from any thread; set it before [load].
     */
    var failureListener: ((String) -> Unit)?

    /**
     * Called once when the game is actually running (the first frame). Until then [saveState], [loadState],
     * [setButton] and [flushSave] are refused or ignored. May be called from any thread; set it before [load].
     */
    var readyListener: (() -> Unit)?

    /** Opens the game and its save data. Does not run it. */
    fun load(request: EngineLaunchRequest): LoadResult

    fun start()

    fun pause()

    fun resume()

    /** Writes in-game save data (the battery save) to `paths.save` now. Called on pause and quit. */
    fun flushSave()

    /**
     * Writes a state to [target] (`StateContainer` format), atomically, and a thumbnail PNG next to it with the same
     * base name when the engine can capture one. Only when [EngineCapabilities.saveStates].
     */
    fun saveState(target: File): StateResult

    fun loadState(source: File): StateResult

    fun setButton(button: PadButton, pressed: Boolean)

    /**
     * DS touch screen. [x] and [y] are 0..1 across the engine's whole picture (top-left is 0,0), whatever the
     * [ScreenLayout]; the engine works out which screen was touched. [pressed] false lifts the stylus.
     */
    fun setTouch(x: Float, y: Float, pressed: Boolean)

    /**
     * Replaces the cheats the engine keeps applied with [codes], one string per cheat in the form the core reads
     * (`GbaCorePlanner` and `NdsCorePlanner` write them); an empty list clears them. Ignored unless
     * [EngineCapabilities.memoryCheats]. May be called at any time, also before the game is ready: the codes are
     * kept and applied once it is.
     */
    fun setCheatCodes(codes: List<String>) = Unit

    /** Arranges the two screens of a dual-screen game ([EngineCapabilities.dualScreen]). May be called at any time. */
    fun setScreenLayout(layout: ScreenLayout) = Unit

    /** Emulation speed: 1 is normal, 2 is double and so on. Engines that cannot change it ignore this. */
    fun setSpeed(multiplier: Int) = Unit

    /**
     * Writes the current picture as a PNG at [target]: full size while the game runs, the picture taken at pause
     * (smaller) while it is paused. The file may appear a moment after this returns.
     */
    fun captureScreenshot(target: File): StateResult = StateResult.Failed("This game cannot take screenshots.")

    /**
     * The drawing surface. On Android this is an `android.view.View`; `engine-api` is a plain Kotlin module
     * and cannot name that type, so the player casts it once. Valid after [load].
     */
    val view: Any

    /** Ends the session and reports how it went. Flushes saves first. */
    fun stop(reason: ExitReason = ExitReason.USER_QUIT): EngineResult
}

/** Builds engines. The app registers one provider per engine family; features only see the list. */
interface EngineProvider {
    fun supports(engine: EngineRef): Boolean

    fun capabilities(engine: EngineRef): EngineCapabilities

    fun create(engine: EngineRef): EngineRuntime
}
