// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.renpy.api

import android.os.Build
import android.os.Bundle
import android.os.Process
import android.view.KeyEvent
import android.window.OnBackInvokedDispatcher
import com.pocketverse.engine.scripthost.api.ScriptHost
import org.libsdl.app.SDLActivity
import org.renpy.android.PythonSDLActivity

/**
 * Hosts the official Ren'Py runtime. The app declares it in its own process (`:renpy`, `MODULE_MAP.md` change 5).
 *
 * The official activity sets `ANDROID_PUBLIC` to the app's external files folder before it starts Python;
 * [preparePython] runs on SDL's thread just before Python starts, so the game's own folder is set afterwards.
 *
 * Back opens the pause menu ([ScriptHost]) instead of Ren'Py's own Back, which is rollback or its game menu. The
 * pad sends Enter and X and the arrow keys; Ren'Py reads them as its own keys.
 */
class RenpyActivity : PythonSDLActivity() {
    private lateinit var host: ScriptHost

    override fun preparePython() {
        super.preparePython()
        intent.getStringExtra(EXTRA_PUBLIC)?.let { nativeSetEnv("ANDROID_PUBLIC", it) }
        intent.getStringExtra(EXTRA_PACK)?.let { nativeSetEnv("ANDROID_PACK_FF1", it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        host = ScriptHost(this, ::sendKey, onExit = { finish() }, onCheats = ScriptHost.cheatsAction(this))
        host.install()
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { host.toggleMenu() }
        }
    }

    /** The pad's presses, as key events for SDL. */
    private fun sendKey(keyCode: Int, down: Boolean) {
        if (down) SDLActivity.onNativeKeyDown(keyCode) else SDLActivity.onNativeKeyUp(keyCode)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) host.toggleMenu()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        super.onDestroy()
        // The process exists only for this game; SDL and Python keep static state a second launch would inherit.
        Process.killProcess(Process.myPid())
    }

    companion object {
        const val EXTRA_PUBLIC = "com.pocketverse.engine.renpy.PUBLIC"
        const val EXTRA_PACK = "com.pocketverse.engine.renpy.PACK"
    }
}
