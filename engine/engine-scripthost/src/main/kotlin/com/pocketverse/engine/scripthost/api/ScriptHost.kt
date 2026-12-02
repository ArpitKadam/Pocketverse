// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.scripthost.api

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.pocketverse.engine.api.api.PadButton
import com.pocketverse.engine.scripthost.R

/**
 * Adds the on-screen pad and the pause menu to a script engine's activity, over the engine's own view. Pad presses
 * reach the engine as Android key events through [sendKey], which the activity passes to SDL. The menu button and
 * Back open the pause menu ([toggleMenu]); Resume closes it, and Exit calls [onExit], which the activity uses to finish.
 *
 * The engine keeps running under the menu: the host cannot stop a script engine's loop. See
 * `docs/architecture/SCRIPT_HOST_UI.md`.
 */
class ScriptHost(
    private val activity: Activity,
    private val sendKey: (keyCode: Int, down: Boolean) -> Unit,
    private val onExit: () -> Unit,
) {
    private val pad = ScriptPadView(activity, ::onPadButton, ::toggleMenu)
    private val menu: View = buildMenu()
    private var menuOpen = false

    /** Adds the views. Call once, from the activity's onCreate, after super. */
    fun install() {
        val match = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        activity.addContentView(pad, match)
        activity.addContentView(menu, match)
    }

    /** Opens the pause menu, or closes it when it is open. */
    fun toggleMenu() {
        menuOpen = !menuOpen
        if (menuOpen) pad.releaseAll()
        pad.visibility = if (menuOpen) View.GONE else View.VISIBLE
        menu.visibility = if (menuOpen) View.VISIBLE else View.GONE
    }

    private fun onPadButton(button: PadButton, down: Boolean) {
        ScriptKeys.keyCode(button)?.let { sendKey(it, down) }
    }

    private fun buildMenu(): View {
        val density = activity.resources.displayMetrics.density
        val padding = (16 * density).toInt()
        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(padding, padding, padding, padding)
            addView(TextView(activity).apply {
                text = activity.getString(R.string.script_menu_title)
                textSize = 22f
                gravity = Gravity.CENTER_HORIZONTAL
            })
            addView(Button(activity).apply {
                text = activity.getString(R.string.script_menu_resume)
                setOnClickListener { toggleMenu() }
            })
            addView(Button(activity).apply {
                text = activity.getString(R.string.script_menu_exit)
                setOnClickListener { onExit() }
            })
        }
        return FrameLayout(activity).apply {
            setBackgroundColor(MENU_SHADE)
            visibility = View.GONE
            addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }
    }

    private companion object {
        val MENU_SHADE = 0xCC000000.toInt()
    }
}
