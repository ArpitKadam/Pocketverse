// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.PadButton

/** A rectangle in dp, origin top-left of the player area. */
data class DpBox(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
    val centerX: Float get() = left + width / 2
    val centerY: Float get() = top + height / 2

    fun contains(x: Float, y: Float) = x >= left && x <= right && y >= top && y <= bottom
}

enum class PadKind { DPAD, ROUND, SHOULDER, MENU }

/** How a DS game's two screens are arranged: by the phone's rotation, or always one way (the owner's choice is side by side). */
enum class DsScreens { AUTO, SIDE_BY_SIDE, STACKED }

/** One on-screen control. [button] is null for the cross (it yields up to two buttons) and for the menu button. */
data class PadControl(val kind: PadKind, val box: DpBox, val button: PadButton?, val label: String = "")

/** Where the game picture goes and where each control sits, for one screen size. All values in dp. */
data class PadLayout(val screen: DpBox, val controls: List<PadControl>, val landscape: Boolean = false, val sideBySide: Boolean = landscape) {
    /** Buttons held by a finger at ([x], [y]). The cross can give two (a diagonal). */
    fun buttonsAt(x: Float, y: Float): Set<PadButton> {
        val buttons = controls
            .filter { (it.kind == PadKind.ROUND || it.kind == PadKind.SHOULDER) && inside(it.box, x, y, TOUCH_SLOP) }
            .mapNotNull { it.button }
            .toSet()
        // The cross's box corners are empty and sit under neighbouring buttons (SELECT in the owner's layout), so a
        // finger on a real button never also presses the cross.
        if (buttons.isNotEmpty()) return buttons
        return controls.filter { it.kind == PadKind.DPAD }.flatMapTo(mutableSetOf()) { crossButtons(it.box, x, y) }
    }

    fun menuAt(x: Float, y: Float): Boolean = controls.any { it.kind == PadKind.MENU && inside(it.box, x, y, TOUCH_SLOP) }

    private fun inside(b: DpBox, x: Float, y: Float, slop: Float) =
        x >= b.left - slop && x <= b.right + slop && y >= b.top - slop && y <= b.bottom + slop

    private fun crossButtons(b: DpBox, x: Float, y: Float): Set<PadButton> {
        if (!inside(b, x, y, TOUCH_SLOP)) return emptySet()
        val dx = x - b.centerX
        val dy = y - b.centerY
        val dead = b.width * DEAD_ZONE
        return buildSet {
            if (dx > dead) add(PadButton.RIGHT)
            if (dx < -dead) add(PadButton.LEFT)
            if (dy > dead) add(PadButton.DOWN)
            if (dy < -dead) add(PadButton.UP)
        }
    }

    private companion object {
        /** A finger a little outside a button still counts; thumbs cover more than the drawn shape. */
        const val TOUCH_SLOP = 8f

        /** Fraction of the cross's width around the centre that presses nothing. */
        const val DEAD_ZONE = 0.12f
    }
}

/**
 * Control placement, copied from the installed MelonDS layout "My Layout" the owner chose
 * (`docs/design/UI_SPEC_NDS.md`, section 6.1 portrait, addendum A.3 landscape). The GBA has no X or Y, so the
 * diamond is reduced to A (right) and B (bottom), where those keys sit on a DS pad.
 *
 * Deviation: the spec's four utility tiles (screen swap, touch toggle, microphone, fast forward) are not built yet;
 * the first tile position holds a menu button instead, because the pause menu needs a touch entry.
 */
object PadLayouts {
    private const val REF_W = 411.4f // 720 px at 1.75 px per dp
    private const val REF_H = 914.3f // 1600 px
    private const val GBA_RATIO = 3f / 2f // 240 x 160
    private const val DS_STACKED_RATIO = 2f / 3f // 256 x 384: two 4:3 screens one above the other
    private const val DS_SIDE_RATIO = 8f / 3f // 512 x 192: two screens next to each other

    /** @param topInset height of a display cutout at the top, in dp (the picture starts below it). */
    fun gba(widthDp: Float, heightDp: Float, topInset: Float = 0f): PadLayout = build(widthDp, heightDp, topInset, ds = false)

    /**
     * Same pad plus X and Y. The picture is the core's two screens: stacked when upright, side by side when sideways
     * (the core's own arrangements, so not the 66/34 split of the MelonDS app; see UI_SPEC_NDS section 5).
     */
    fun nds(widthDp: Float, heightDp: Float, topInset: Float = 0f, screens: DsScreens = DsScreens.AUTO): PadLayout =
        build(widthDp, heightDp, topInset, ds = true, screens = screens)

    private fun build(w: Float, h: Float, topInset: Float, ds: Boolean, screens: DsScreens = DsScreens.AUTO): PadLayout =
        if (w > h) landscape(w, h, ds, screens) else portrait(w, h, topInset, ds, screens)

    private fun portrait(w: Float, h: Float, topInset: Float, ds: Boolean, screens: DsScreens): PadLayout {
        fun x(pct: Float) = pct / 100f * w
        fun y(pct: Float) = pct / 100f * h
        // Percent origins are from the observed 720x1600 screenshot (UI_SPEC_NDS section 6.1).
        val side = ds && screens == DsScreens.SIDE_BY_SIDE
        val screen = DpBox(0f, topInset, w, if (side) w / DS_SIDE_RATIO else if (ds) w / DS_STACKED_RATIO else w / GBA_RATIO)
        val controls = mutableListOf(
            PadControl(PadKind.SHOULDER, DpBox(x(0f), y(72.3f), 50f, 50f), PadButton.L, "L"),
            PadControl(PadKind.SHOULDER, DpBox(x(87.9f), y(72.3f), 50f, 50f), PadButton.R, "R"),
            PadControl(PadKind.MENU, DpBox(x(29.2f), y(72.3f), 40f, 40f), null, "\u2261"),
            PadControl(PadKind.DPAD, DpBox(x(6.4f), y(81.2f), 130f, 130f), null),
            PadControl(PadKind.ROUND, DpBox(x(80.8f), y(84.7f), 43f, 43f), PadButton.A, "A"),
            PadControl(PadKind.ROUND, DpBox(x(70.1f), y(89.4f), 43f, 43f), PadButton.B, "B"),
            PadControl(PadKind.ROUND, DpBox(x(36.4f), y(92.6f), 39f, 39f), PadButton.SELECT, "SEL"),
            PadControl(PadKind.ROUND, DpBox(x(47.9f), y(92.6f), 39f, 39f), PadButton.START, "STA"),
        )
        if (ds) {
            controls += PadControl(PadKind.ROUND, DpBox(x(70.1f), y(79.8f), 43f, 43f), PadButton.X, "X")
            controls += PadControl(PadKind.ROUND, DpBox(x(59.6f), y(84.7f), 43f, 43f), PadButton.Y, "Y")
        }
        return PadLayout(screen, controls, landscape = false, sideBySide = side)
    }

    private fun landscape(w: Float, h: Float, ds: Boolean, screens: DsScreens): PadLayout {
        // Reference is 1600x720 px = 914.3 x 411.4 dp (addendum A.3). Left items keep their dp offset from the left
        // edge, right items from the right edge, bottom items from the bottom edge.
        fun fromRight(refX: Float) = w - (REF_H - refX)
        fun fromBottom(refY: Float) = h - (REF_W - refY)
        val stacked = ds && screens == DsScreens.STACKED
        val screen = if (stacked) {
            val width = h * DS_STACKED_RATIO
            DpBox((w - width) / 2f, 0f, width, h)
        } else if (ds) {
            val width = minOf(w, h * DS_SIDE_RATIO)
            DpBox((w - width) / 2f, 0f, width, width / DS_SIDE_RATIO)
        } else {
            val width = h * GBA_RATIO
            DpBox((w - width) / 2f, 0f, width, h)
        }
        val diamondLeft = fromRight(775f)
        val diamondTop = fromBottom(272f)
        val controls = mutableListOf(
            PadControl(PadKind.SHOULDER, DpBox(44f, 0f, 49f, 49f), PadButton.L, "L"),
            PadControl(PadKind.SHOULDER, DpBox(fromRight(865f), 0f, 49f, 49f), PadButton.R, "R"),
            PadControl(PadKind.MENU, DpBox(w / 2f - 40f, 0f, 40f, 40f), null, "\u2261"),
            PadControl(PadKind.DPAD, DpBox(49f, fromBottom(277f), 130f, 130f), null),
            PadControl(PadKind.ROUND, DpBox(diamondLeft + 138f - 43f, diamondTop + 138f / 2f - 21.5f, 43f, 43f), PadButton.A, "A"),
            PadControl(PadKind.ROUND, DpBox(diamondLeft + 138f / 2f - 21.5f, diamondTop + 138f - 43f, 43f, 43f), PadButton.B, "B"),
            PadControl(PadKind.ROUND, DpBox(434f - 19.5f + (w - REF_H) / 2f, fromBottom(391f) - 19.5f, 39f, 39f), PadButton.SELECT, "SEL"),
            PadControl(PadKind.ROUND, DpBox(479f - 19.5f + (w - REF_H) / 2f, fromBottom(391f) - 19.5f, 39f, 39f), PadButton.START, "STA"),
        )
        if (ds) {
            controls += PadControl(PadKind.ROUND, DpBox(diamondLeft + 138f / 2f - 21.5f, diamondTop, 43f, 43f), PadButton.X, "X")
            controls += PadControl(PadKind.ROUND, DpBox(diamondLeft, diamondTop + 138f / 2f - 21.5f, 43f, 43f), PadButton.Y, "Y")
        }
        return PadLayout(screen, controls, landscape = true, sideBySide = !stacked)
    }
}
