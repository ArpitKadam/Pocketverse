// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.libretro

import android.view.KeyEvent
import com.pocketverse.core.common.api.AtomicFiles
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.api.api.PadButton
import com.swordfish.libretrodroid.LibretroDroid
import java.io.File

internal const val MELONDS_LAYOUT_KEY = "melonds_screen_layout"
internal const val MELONDS_STACKED = "Top/Bottom"
internal const val MELONDS_SIDE_BY_SIDE = "Left/Right"

/** A libretro core we ship, built by `tools/build-cores.sh` and packaged as `lib<libName>.so`. */
internal data class LibretroCore(
    val engineId: String,
    val libName: String,
    val stateTag: String,
    val dualScreen: Boolean,
    /** Core options set before the game starts (libretro variable key to value). */
    val options: Map<String, String> = emptyMap(),
    /**
     * True when the core reads and writes `<game name>.sav` itself in the saves directory and does not expose its save
     * RAM to the host (melonDS). Such a core gets `save/` as its saves directory; for the others the host moves the
     * save RAM in and out (`BatteryFile`).
     */
    val ownsSaveFile: Boolean = false,
    /**
     * True when the core runs a cheat once, when it is set, instead of keeping it (melonDS): the host sets every
     * cheat again on each frame. False when the core keeps and re-runs cheats itself (mGBA).
     */
    val cheatsEveryFrame: Boolean = false,
    /** Characters the core reads from a cheat string whatever its length (melonDS copies 128 bytes for a name). */
    val cheatMinLength: Int = 0,
) {
    /** [code] as the core wants to be handed it: padded with spaces where the core reads past the end. */
    fun cheatString(code: String): String = code.padEnd(cheatMinLength)

    /** File name Android extracts into the native library directory. */
    val fileName: String get() = "lib$libName.so"

    companion object {
        val ALL = listOf(
            LibretroCore("libretro-mgba", "mgba_libretro", stateTag = "mgba-662dada", dualScreen = false),
            LibretroCore(
                "libretro-melonds", "melonds_libretro", stateTag = "melonds-66b5d26", dualScreen = true, ownsSaveFile = true,
                cheatsEveryFrame = true, cheatMinLength = 128,
                options = mapOf(
                    // The default "Mouse" moves a cursor; a phone screen needs the stylus to land where the finger does.
                    "melonds_touch_mode" to "Touch",
                    "melonds_screen_layout" to MELONDS_STACKED,
                ),
            ),
        )

        fun forEngine(engineId: String): LibretroCore? = ALL.firstOrNull { it.engineId == engineId }
    }
}

/**
 * LibretroDroid reads the pad from Android gamepad key codes and maps them to the libretro pad by label
 * (`BUTTON_A` is the pad's A), so our Nintendo-labelled buttons map one to one.
 */
internal object PadKeys {
    fun keyCode(button: PadButton): Int = when (button) {
        PadButton.A -> KeyEvent.KEYCODE_BUTTON_A
        PadButton.B -> KeyEvent.KEYCODE_BUTTON_B
        PadButton.X -> KeyEvent.KEYCODE_BUTTON_X
        PadButton.Y -> KeyEvent.KEYCODE_BUTTON_Y
        PadButton.L -> KeyEvent.KEYCODE_BUTTON_L1
        PadButton.R -> KeyEvent.KEYCODE_BUTTON_R1
        PadButton.START -> KeyEvent.KEYCODE_BUTTON_START
        PadButton.SELECT -> KeyEvent.KEYCODE_BUTTON_SELECT
        PadButton.UP -> KeyEvent.KEYCODE_DPAD_UP
        PadButton.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
        PadButton.LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
        PadButton.RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
    }
}

/** The cartridge's battery save: `save/<ROM base name>.sav`, raw, so it can be taken out unchanged (STORAGE.md). */
internal object BatteryFile {
    fun of(paths: GamePaths, launchFile: String): File = File(paths.save, File(launchFile).nameWithoutExtension + ".sav")

    fun read(file: File): ByteArray? = if (file.isFile) file.readBytes().takeIf { it.isNotEmpty() } else null

    /** Writes [bytes] atomically. An empty array (the core has no battery save) writes nothing. */
    fun write(file: File, bytes: ByteArray) {
        if (bytes.isEmpty()) return
        file.parentFile?.mkdirs()
        AtomicFiles.write(file, bytes)
    }
}

/** Play time: only the time between [start] and [pause] counts. [now] is a monotonic millisecond clock. */
internal class PlayClock(private val now: () -> Long) {
    private var startedAt = -1L
    private var total = 0L

    fun start() {
        if (startedAt < 0) startedAt = now()
    }

    fun pause() {
        if (startedAt >= 0) {
            total += now() - startedAt
            startedAt = -1
        }
    }

    fun totalMillis(): Long = total + if (startedAt >= 0) now() - startedAt else 0
}

internal fun failureMessage(errorCode: Int): String = when (errorCode) {
    LibretroDroid.ERROR_LOAD_LIBRARY -> "The emulator core could not be loaded."
    LibretroDroid.ERROR_LOAD_GAME -> "The game could not be opened. The file may be damaged or not a supported game."
    LibretroDroid.ERROR_GL_NOT_COMPATIBLE -> "This phone's graphics driver is not supported by the emulator."
    LibretroDroid.ERROR_SERIALIZATION -> "The save state could not be read or written."
    LibretroDroid.ERROR_CHEAT -> "A cheat code was rejected by the emulator."
    else -> "The emulator stopped unexpectedly."
}
