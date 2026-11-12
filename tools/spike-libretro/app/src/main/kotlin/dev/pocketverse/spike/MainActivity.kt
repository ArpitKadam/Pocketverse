// SPDX-License-Identifier: GPL-3.0-only
package dev.pocketverse.spike

import android.os.Bundle
import android.util.Log
import android.view.Choreographer
import androidx.appcompat.app.AppCompatActivity
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import java.io.File

/**
 * Throwaway spike for P3-2: runs one ROM in a libretro core through LibretroDroid and logs display fps.
 * Launch: am start -n dev.pocketverse.spike/.MainActivity --es core libmgba_libretro.so --es rom game.gba
 * The ROM sits in this app's external files dir (adb push); saves go to the app's private dir.
 */
class MainActivity : AppCompatActivity() {
    private var frames = 0
    private var windowStart = 0L

    private val tick = object : Choreographer.FrameCallback {
        override fun doFrame(nanos: Long) {
            if (windowStart == 0L) windowStart = nanos
            frames++
            if (nanos - windowStart >= 5_000_000_000L) {
                Log.i(TAG, "display fps=%.2f over 5s".format(frames * 1e9 / (nanos - windowStart)))
                frames = 0
                windowStart = nanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val core = intent.getStringExtra("core") ?: error("pass --es core <lib name>")
        val rom = intent.getStringExtra("rom") ?: error("pass --es rom <file name>")
        val data = GLRetroViewData(this).apply {
            coreFilePath = File(applicationInfo.nativeLibraryDir, core).absolutePath
            gameFilePath = File(getExternalFilesDir(null), rom).absolutePath
            systemDirectory = File(getExternalFilesDir(null), "system").apply { mkdirs() }.absolutePath
            savesDirectory = File(filesDir, "saves").apply { mkdirs() }.absolutePath
        }
        Log.i(TAG, "core=${data.coreFilePath} rom=${data.gameFilePath}")
        val view = GLRetroView(this, data)
        lifecycle.addObserver(view)
        setContentView(view)
    }

    override fun onResume() {
        super.onResume()
        Choreographer.getInstance().postFrameCallback(tick)
    }

    override fun onPause() {
        super.onPause()
        Choreographer.getInstance().removeFrameCallback(tick)
    }

    private companion object { const val TAG = "PVSpike" }
}
