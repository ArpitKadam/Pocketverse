// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.libretro

import android.app.Activity
import android.os.Bundle
import android.view.View

/** Puts an engine's view on screen: LibretroDroid only loads the game once its surface exists. */
class HostActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        pending?.let { setContentView(it) }
    }

    companion object {
        @Volatile
        var pending: View? = null
    }
}
