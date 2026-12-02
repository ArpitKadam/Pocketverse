// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.renpy.api

import android.content.Context
import android.content.Intent
import com.pocketverse.engine.api.api.GamePaths
import com.pocketverse.engine.scripthost.api.ScriptHost

/** Prepares a Ren'Py game and builds the intent that starts [RenpyActivity]. */
object RenpyLauncher {
    fun intent(context: Context, paths: GamePaths, cheatsScreen: Intent? = null): Intent {
        val launch = RenpyLaunchFiles.prepare(paths)
        return Intent(context, RenpyActivity::class.java)
            .putExtra(RenpyActivity.EXTRA_PUBLIC, launch.public.path)
            .putExtra(RenpyActivity.EXTRA_PACK, launch.pack.path)
            .apply { if (cheatsScreen != null) putExtra(ScriptHost.EXTRA_CHEATS, cheatsScreen) }
    }
}
