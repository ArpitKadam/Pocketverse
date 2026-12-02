// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.mkxp.api

import android.os.Build
import android.os.Bundle
import android.os.Process
import android.view.KeyEvent
import android.window.OnBackInvokedDispatcher
import com.pocketverse.engine.scripthost.api.ScriptHost
import com.pocketverse.mkxp.sdl.SDLActivity

/**
 * Hosts mkxp-z. mkxp-z is built with SDL linked in, as one library `libmain.so` that exports `SDL_main` and SDL's JNI
 * entry points (`tools/mkxp-android/build.sh`), so only that one library is loaded. The app declares this activity in
 * its own process (`:mkxp`, `MODULE_MAP.md` change 5): Ruby and SDL stay out of the main process.
 *
 * mkxp-z changes into the folder named by the environment variable `SRCDIR` (`src/main.cpp`), where it finds
 * `mkxp.json`; the folder is the one [MkxpLaunchFiles] filled in, passed as [EXTRA_WORK_DIR].
 */
class MkxpActivity : SDLActivity() {
    private lateinit var host: ScriptHost

    override fun getLibraries(): Array<String> = arrayOf("main")

    override fun loadLibraries() {
        super.loadLibraries()
        intent.getStringExtra(EXTRA_WORK_DIR)?.let { nativeSetenv("SRCDIR", it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        host = ScriptHost(this, ::sendKey, onExit = { finish() }, onCheats = ScriptHost.cheatsAction(this))
        host.install()
        // From Android 13 (and always for apps that target 36) Back reaches the app as a callback, not through
        // onBackPressed. Back opens the pause menu, whose Exit ends the game.
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { host.toggleMenu() }
        }
    }

    /** The pad's presses, as key events for SDL. */
    private fun sendKey(keyCode: Int, down: Boolean) {
        if (down) SDLActivity.onNativeKeyDown(keyCode) else SDLActivity.onNativeKeyUp(keyCode)
    }

    /** A Back key event (hardware key, three-button bar) would go to SDL as a game key and be swallowed there. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) host.toggleMenu()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        super.onDestroy()
        // The process exists only for this game, and SDL and Ruby keep static state that a second launch in the same
        // process would inherit, so the process ends with the game.
        Process.killProcess(Process.myPid())
    }

    companion object {
        const val EXTRA_WORK_DIR = "com.pocketverse.engine.mkxp.WORK_DIR"
    }
}
