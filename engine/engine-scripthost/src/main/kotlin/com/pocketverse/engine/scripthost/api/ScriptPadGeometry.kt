// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.scripthost.api

import com.pocketverse.engine.api.api.PadButton
import kotlin.math.sqrt

/**
 * Where the script pad's controls sit in a view of [width] x [height] pixels, and which of them a finger is on. The
 * D-pad is bottom left, A and B bottom right, and the menu button top right. Sizes follow the shorter side, so one
 * layout serves a phone held upright and sideways.
 *
 * ponytail: fixed positions for two thumbs. A user-chosen layout (the GBA and DS players' editable pads) is later work.
 */
class ScriptPadGeometry(val width: Float, val height: Float) {
    private val unit = minOf(width, height)
    private val margin = unit * 0.04f

    val dpadRadius = unit * 0.14f
    val dpadX = margin + dpadRadius
    val dpadY = height - margin - dpadRadius

    val buttonRadius = unit * 0.09f
    val aX = width - margin - buttonRadius
    val aY = height - margin - buttonRadius
    val bX = aX - buttonRadius * 2.6f
    val bY = aY

    val menuRadius = unit * 0.06f
    val menuX = width - margin - menuRadius
    val menuY = margin + menuRadius

    /** Buttons under the finger at ([x], [y]); a finger on a D-pad diagonal gives two. */
    fun buttonsAt(x: Float, y: Float): Set<PadButton> {
        val pressed = mutableSetOf<PadButton>()
        if (within(x, y, aX, aY, buttonRadius)) pressed += PadButton.A
        if (within(x, y, bX, bY, buttonRadius)) pressed += PadButton.B
        if (within(x, y, dpadX, dpadY, dpadRadius)) {
            val dx = x - dpadX
            val dy = y - dpadY
            val dead = dpadRadius * DEAD_ZONE
            if (dx > dead) pressed += PadButton.RIGHT
            if (dx < -dead) pressed += PadButton.LEFT
            if (dy > dead) pressed += PadButton.DOWN
            if (dy < -dead) pressed += PadButton.UP
        }
        return pressed
    }

    fun isMenuAt(x: Float, y: Float): Boolean = within(x, y, menuX, menuY, menuRadius * MENU_SCALE)

    private fun within(x: Float, y: Float, cx: Float, cy: Float, radius: Float): Boolean {
        val dx = x - cx
        val dy = y - cy
        return sqrt(dx * dx + dy * dy) <= radius + TOUCH_SLOP
    }

    private companion object {
        /** A thumb covers more than the drawn circle; a touch this far outside still counts. */
        const val TOUCH_SLOP = 8f

        /** Fraction of the D-pad radius around its centre that presses nothing. */
        const val DEAD_ZONE = 0.3f

        /** The menu button is drawn small, so its touch area is larger than its radius. */
        const val MENU_SCALE = 1.3f
    }
}
