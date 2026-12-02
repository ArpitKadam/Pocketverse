// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.PadButton

/**
 * The four pad toggles of the GBA reference's Controller Settings (`UI_SPEC_GBA.md` S16): hide the pad, autofire on A,
 * autofire on B, and L/R as latching buttons. The reference does not say what its "Toggle L/R" does; ours latches:
 * one tap holds the shoulder button down, the next tap lets go. They last for the session.
 */
data class ControllerOptions(
    val hidePad: Boolean = false,
    val turboA: Boolean = false,
    val turboB: Boolean = false,
    val latchShoulders: Boolean = false,
) {
    val anyTurbo: Boolean get() = turboA || turboB
}

/**
 * Sits between the touch pad and the engine and applies [ControllerOptions]. Autofire is driven from outside: call
 * [tick] on a steady beat (about every 40 ms) with an alternating flag, so there is no timer in here to test around.
 */
internal class ButtonFilter(private val send: (PadButton, Boolean) -> Unit) {
    var options = ControllerOptions()
        set(value) {
            field = value
            if (!value.latchShoulders) latched.toList().forEach { latched -= it; emit(it, false) }
            if (!value.anyTurbo) down.forEach { emit(it, true) }
        }

    private val down = mutableSetOf<PadButton>()
    private val sent = mutableSetOf<PadButton>()
    private val latched = mutableSetOf<PadButton>()

    fun set(button: PadButton, pressed: Boolean) {
        if (options.latchShoulders && (button == PadButton.L || button == PadButton.R)) {
            if (pressed) {
                if (!latched.remove(button)) latched += button
                emit(button, button in latched)
            }
            return
        }
        if (pressed) down += button else down -= button
        emit(button, pressed)
    }

    /** Presses and releases the autofire buttons that are held, one step per call. */
    fun tick(on: Boolean) {
        for (b in down) if (autofire(b)) emit(b, on)
    }

    fun releaseAll() {
        down.clear()
        latched.clear()
        sent.toList().forEach { emit(it, false) }
    }

    private fun autofire(b: PadButton) = (b == PadButton.A && options.turboA) || (b == PadButton.B && options.turboB)

    private fun emit(button: PadButton, value: Boolean) {
        if ((button in sent) == value) return
        if (value) sent += button else sent -= button
        send(button, value)
    }
}

/** "3:07": minutes and seconds of play, as the exit dialog shows them. */
internal fun formatPlayTime(millis: Long): String {
    val total = (millis / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
