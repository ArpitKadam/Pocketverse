// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.api.api

/** Turns "which buttons are held now" into press and release events, sending only what changed. */
class PadState(private val send: (PadButton, Boolean) -> Unit) {
    /** The buttons held now, as sent so far. */
    var held: Set<PadButton> = emptySet()
        private set

    fun update(now: Set<PadButton>) {
        (now - held).forEach { send(it, true) }
        (held - now).forEach { send(it, false) }
        held = now
    }

    fun releaseAll() = update(emptySet())
}
