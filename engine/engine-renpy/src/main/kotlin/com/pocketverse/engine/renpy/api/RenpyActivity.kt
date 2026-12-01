// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.renpy.api

import android.os.Process
import org.renpy.android.PythonSDLActivity

/**
 * Hosts the official Ren'Py runtime. The app declares it in its own process (`:renpy`, `MODULE_MAP.md` change 5).
 *
 * The official activity sets `ANDROID_PUBLIC` to the app's external files folder before it starts Python;
 * [preparePython] runs on SDL's thread just before Python starts, so the game's own folder is set afterwards.
 */
class RenpyActivity : PythonSDLActivity() {
    override fun preparePython() {
        super.preparePython()
        intent.getStringExtra(EXTRA_PUBLIC)?.let { nativeSetEnv("ANDROID_PUBLIC", it) }
        intent.getStringExtra(EXTRA_PACK)?.let { nativeSetEnv("ANDROID_PACK_FF1", it) }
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
