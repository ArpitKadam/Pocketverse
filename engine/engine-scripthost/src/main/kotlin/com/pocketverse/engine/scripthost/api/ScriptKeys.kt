// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.scripthost.api

import android.view.KeyEvent
import com.pocketverse.engine.api.api.PadButton

/**
 * The Android key codes the on-screen pad sends to a script engine. SDL turns them into the keys the engine reads.
 *
 * A (confirm) sends Enter: mkxp-z binds it to C, Ren'Py to dismiss. B (cancel) sends X: mkxp-z binds it to B, and Ren'Py
 * leaves X unbound. Escape is not used, because Ren'Py opens its game menu on it. Buttons with no script-engine key
 * (START, SELECT, L, R, X, Y) send nothing.
 */
object ScriptKeys {
    fun keyCode(button: PadButton): Int? = when (button) {
        PadButton.UP -> KeyEvent.KEYCODE_DPAD_UP
        PadButton.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
        PadButton.LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
        PadButton.RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
        PadButton.A -> KeyEvent.KEYCODE_ENTER
        PadButton.B -> KeyEvent.KEYCODE_X
        else -> null
    }
}
