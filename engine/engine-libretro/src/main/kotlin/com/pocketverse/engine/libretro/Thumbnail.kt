// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.libretro

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.PixelCopy
import android.view.SurfaceView
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * A small PNG of what is on screen, for the state slot list. Failure is never an error: a state without a picture is
 * fine. The compositor can only copy a surface that is being drawn, so a game paused by the menu has to be captured
 * just before it pauses ([captureBeforePause]) and that picture reused when a state is saved from the menu.
 */
internal object Thumbnail {
    private const val TAG = "Thumbnail"
    private const val MAX_WIDTH = 320
    private const val PAUSE_WAIT_MS = 250L

    /**
     * Starts a copy of the current picture and returns at once; the PNG appears at [target] a moment later, written
     * on a helper thread. For a running game. Call on the main thread.
     */
    fun capture(view: SurfaceView, target: File, maxWidth: Int = MAX_WIDTH) {
        val request = prepare(view, maxWidth) ?: return
        PixelCopy.request(
            view,
            request.bitmap,
            { code ->
                try {
                    if (code == PixelCopy.SUCCESS) write(request.bitmap, target) else Log.w(TAG, "no thumbnail: PixelCopy result $code")
                } finally {
                    request.release()
                }
            },
            Handler(request.thread.looper),
        )
    }

    /**
     * Copies the picture to [target] and waits briefly for it. Used as the game is about to pause, when the copy still
     * works; the wait is bounded so a surface that is going away cannot hold the main thread.
     */
    @SuppressLint("ThreadConstraint")
    fun captureBeforePause(view: SurfaceView, target: File): Boolean {
        val request = prepare(view) ?: return false
        val done = CountDownLatch(1)
        var code = PixelCopy.ERROR_UNKNOWN
        try {
            PixelCopy.request(view, request.bitmap, { c -> code = c; done.countDown() }, Handler(request.thread.looper))
            if (!done.await(PAUSE_WAIT_MS, TimeUnit.MILLISECONDS) || code != PixelCopy.SUCCESS) {
                Log.w(TAG, "no pause picture: PixelCopy result $code")
                return false
            }
            write(request.bitmap, target)
            return true
        } finally {
            request.release()
        }
    }

    private class Request(val bitmap: Bitmap, val thread: HandlerThread) {
        fun release() {
            bitmap.recycle()
            thread.quitSafely()
        }
    }

    private fun prepare(view: SurfaceView, maxWidth: Int = MAX_WIDTH): Request? {
        if (view.width <= 0 || view.height <= 0 || !view.holder.surface.isValid) {
            Log.w(TAG, "no thumbnail: view ${view.width}x${view.height}, surface valid=${view.holder.surface.isValid}")
            return null
        }
        val width = minOf(view.width, maxWidth)
        val height = (view.height.toLong() * width / view.width).toInt().coerceAtLeast(1)
        return Request(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888), HandlerThread("pv-thumbnail").apply { start() })
    }

    private fun write(bitmap: Bitmap, target: File) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!tmp.renameTo(target)) tmp.delete()
    }
}
