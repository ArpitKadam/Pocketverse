// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.scripthost.api

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import com.pocketverse.engine.api.api.PadButton
import com.pocketverse.engine.api.api.PadState

/**
 * The on-screen pad, a transparent view over the game. Finger positions become button presses through [PadState],
 * so only changes are sent. Drawn at 35 % white, 70 % while held. [onMenu] runs when a finger goes down on the menu
 * button.
 */
internal class ScriptPadView(
    context: Context,
    send: (PadButton, Boolean) -> Unit,
    private val onMenu: () -> Unit,
) : View(context) {
    private val state = PadState(send)
    private var geometry: ScriptPadGeometry? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Releases every button still held, for example when the menu opens over the pad. */
    fun releaseAll() {
        state.releaseAll()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        geometry = ScriptPadGeometry(w.toFloat(), h.toFloat())
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val g = geometry ?: return false
        val down = event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN
        if (down && g.isMenuAt(event.getX(event.actionIndex), event.getY(event.actionIndex))) {
            onMenu()
            return true
        }
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
            state.releaseAll()
        } else {
            // A finger that is lifting no longer holds anything; every other finger keeps its buttons.
            val lifting = event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_POINTER_UP
            val held = mutableSetOf<PadButton>()
            for (i in 0 until event.pointerCount) {
                if (lifting && i == event.actionIndex) continue
                held += g.buttonsAt(event.getX(i), event.getY(i))
            }
            state.update(held)
        }
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val g = geometry ?: return
        val held = state.held
        val arm = g.dpadRadius * 0.3f
        val cx = g.dpadX
        val cy = g.dpadY
        val r = g.dpadRadius
        paint.color = colorFor(PadButton.UP in held)
        canvas.drawRect(cx - arm, cy - r, cx + arm, cy - arm, paint)
        paint.color = colorFor(PadButton.DOWN in held)
        canvas.drawRect(cx - arm, cy + arm, cx + arm, cy + r, paint)
        paint.color = colorFor(PadButton.LEFT in held)
        canvas.drawRect(cx - r, cy - arm, cx - arm, cy + arm, paint)
        paint.color = colorFor(PadButton.RIGHT in held)
        canvas.drawRect(cx + arm, cy - arm, cx + r, cy + arm, paint)

        paint.color = colorFor(PadButton.A in held)
        canvas.drawCircle(g.aX, g.aY, g.buttonRadius, paint)
        paint.color = colorFor(PadButton.B in held)
        canvas.drawCircle(g.bX, g.bY, g.buttonRadius, paint)

        // The menu button: three bars, drawn without text so it needs no font.
        paint.color = colorFor(false)
        val m = g.menuRadius
        for (k in -1..1) {
            val y = g.menuY + k * m * 0.5f
            canvas.drawRect(g.menuX - m * 0.8f, y - m * 0.1f, g.menuX + m * 0.8f, y + m * 0.1f, paint)
        }
    }

    private fun colorFor(pressed: Boolean): Int = if (pressed) PRESSED else IDLE

    private companion object {
        val IDLE = 0x59FFFFFF.toInt()
        val PRESSED = 0xB3FFFFFF.toInt()
    }
}
