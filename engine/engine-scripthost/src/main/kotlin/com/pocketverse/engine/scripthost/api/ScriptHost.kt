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
    /** Opens the game's cheat screen (another activity of the app). Null hides the pause menu's Cheats entry. */
    private val onCheats: (() -> Unit)? = null,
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

    /** Asks before closing, as the reference's plugins do: the game's unsaved progress is lost. */
    private fun confirmExit() {
        android.app.AlertDialog.Builder(activity)
            .setMessage(R.string.script_exit_confirm)
            .setNegativeButton(R.string.script_exit_no, null)
            .setPositiveButton(R.string.script_exit_yes) { _, _ -> onExit() }
            .show()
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
            if (onCheats != null) {
                addView(Button(activity).apply {
                    text = activity.getString(R.string.script_menu_cheats)
                    setOnClickListener { toggleMenu(); onCheats.invoke() }
                })
            }
            addView(Button(activity).apply {
                text = activity.getString(R.string.script_menu_exit)
                setOnClickListener { confirmExit() }
            })
        }
        return FrameLayout(activity).apply {
            setBackgroundColor(MENU_SHADE)
            visibility = View.GONE
            addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }
    }

    companion object {
        /** Extra of the engine's launch intent: the intent that opens the game's cheat screen. */
        const val EXTRA_CHEATS = "com.pocketverse.engine.scripthost.CHEATS_INTENT"

        private val MENU_SHADE = 0xCC000000.toInt()

        /** The pause menu's Cheats action for [activity], from the intent the app passed, or null when it passed none. */
        fun cheatsAction(activity: Activity): (() -> Unit)? {
            val target = if (android.os.Build.VERSION.SDK_INT >= 33) {
                activity.intent.getParcelableExtra(EXTRA_CHEATS, android.content.Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                activity.intent.getParcelableExtra<android.content.Intent>(EXTRA_CHEATS)
            }
            return target?.let { { activity.startActivity(it) } }
        }
    }
}
