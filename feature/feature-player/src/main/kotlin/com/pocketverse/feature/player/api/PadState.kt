// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.PadButton

/** Turns "which buttons are held now" into press and release events, sending only what changed. */
class PadState(private val send: (PadButton, Boolean) -> Unit) {
    private var held: Set<PadButton> = emptySet()

    fun update(now: Set<PadButton>) {
        (now - held).forEach { send(it, true) }
        (held - now).forEach { send(it, false) }
        held = now
    }

    fun releaseAll() = update(emptySet())
}
