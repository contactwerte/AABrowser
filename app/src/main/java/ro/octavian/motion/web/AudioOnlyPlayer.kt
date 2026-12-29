/*
 * Motion — Copyright (C) 2026 Octavian (https://github.com/contactwerte/Motion)
 * Copyright (C) 2025 AABrowser Contributors (https://github.com/kododake/AABrowser)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://gnu.org>.
 */

package ro.octavian.motion.web

import android.app.Presentation
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.car.app.connection.CarConnection
import ro.octavian.motion.R

/**
 * Audio-only player for the media (Android Auto media template) entry.
 *
 * It owns its own WebView, independent of any Activity or car screen, so playback survives when
 * Android Auto ends the navigation session (e.g. when Waze is opened). The WebView sits on a small
 * private virtual display so Chromium treats it as attached and visible and keeps media running.
 *
 * Its BrowserWebMediaController drives the shared media session exactly like the phone/car shells,
 * so the media checkpoint (page + position) is shared: audio resumes where video stopped and vice versa.
 */
internal object AudioOnlyPlayer {
    private const val TAG = "AudioOnlyPlayer"
    private const val WIDTH = 640
    private const val HEIGHT = 360
    private const val DPI = 160

    private val handler = Handler(Looper.getMainLooper())
    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var page: WebViewPage? = null
    private var controller: BrowserWebMediaController? = null
    private var carConnectionObserved = false
    private var inCar = false

    /** True while this player's own controller is being built (its attach must not stop the player). */
    @Volatile
    var isConstructing = false
        private set

    fun isRunning(): Boolean = controller != null

    fun owns(candidate: BrowserWebMediaController?): Boolean = candidate != null && candidate === controller

    fun isInCar(): Boolean = inCar

    /** Tracks the Android Auto connection; leaving the car stops the audio-only player. Main thread only. */
    fun observeCarConnection(context: Context) {
        if (carConnectionObserved) return
        carConnectionObserved = true
        try {
            CarConnection(context.applicationContext).type.observeForever { type ->
                inCar = type == CarConnection.CONNECTION_TYPE_PROJECTION ||
                    type == CarConnection.CONNECTION_TYPE_NATIVE
                if (!inCar && isRunning()) {
                    Log.i(TAG, "Car disconnected: stopping audio-only playback")
                    stop()
                }
            }
        } catch (error: RuntimeException) {
            carConnectionObserved = false
            Log.w(TAG, "Unable to observe the car connection", error)
        }
    }

    /**
     * Starts (or reuses) the player and loads [url], or runs a YouTube search for [searchQuery].
     * Returns false when the player could not be created. Main thread only.
     */
    fun start(context: Context, url: String?, searchQuery: String? = null, extras: Bundle? = null): Boolean {
        val app = context.applicationContext
        return try {
            val currentPage = page ?: createPage(app) ?: return false
            val currentController = controller ?: run {
                isConstructing = true
                try {
                    BrowserWebMediaController(
                        context = app,
                        getPage = { page },
                        isPageOpen = { it === page },
                        getPageTitle = { "" },
                        getPageUrl = { page?.url.orEmpty() },
                        onStateChanged = {}
                    )
                } finally {
                    isConstructing = false
                }
            }.also { controller = it }

            currentPage.onResume()
            if (!searchQuery.isNullOrBlank()) {
                currentController.searchYouTubeFromMediaSession(searchQuery, extras)
            } else if (!url.isNullOrBlank()) {
                currentPage.loadUrl(url)
            }
            currentController.startMonitoring()
            Log.i(TAG, "Audio-only playback started: ${searchQuery ?: url}")
            true
        } catch (error: RuntimeException) {
            Log.e(TAG, "Unable to start audio-only playback", error)
            stop()
            false
        }
    }

    /** Saves the position, releases the WebView and frees the media session for the next owner. */
    fun stop() {
        val currentController = controller
        if (currentController != null) {
            currentController.captureCurrentPosition()
            currentController.destroy() // detaches from the session while owns() is still true
        }
        controller = null
        presentation?.let { runCatching { it.dismiss() } }
        presentation = null
        page?.let { runCatching { it.release() } }
        page = null
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        handler.removeCallbacksAndMessages(null)
    }

    private fun createPage(app: Context): WebViewPage? {
        val displayManager = app.getSystemService(DisplayManager::class.java) ?: return null
        val reader = ImageReader.newInstance(WIDTH, HEIGHT, PixelFormat.RGBA_8888, 2).apply {
            // Nobody looks at these frames: drop them so the producer never blocks.
            setOnImageAvailableListener({ it.acquireLatestImage()?.close() }, handler)
        }
        val display = displayManager.createVirtualDisplay(
            "VelaView audio",
            WIDTH,
            HEIGHT,
            DPI,
            reader.surface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
        )
        if (display == null) {
            reader.close()
            return null
        }
        imageReader = reader
        virtualDisplay = display

        val hostPresentation = Presentation(app, display.display, R.style.Theme_Motion)
        val newPage = WebViewPage(
            context = hostPresentation.context,
            onRequestSpeechMicrophone = {},
            onSanitizeJsExternalUrl = { _, _ -> null },
            onOpenUriExternally = {}
        )
        newPage.attach(
            BrowserCallbacks(
                onRenderProcessGone = {
                    Log.w(TAG, "WebView renderer gone: resetting the audio-only player")
                    handler.post { stop() }
                }
            )
        )
        hostPresentation.setContentView(newPage.view)
        hostPresentation.show()
        presentation = hostPresentation
        page = newPage
        return newPage
    }
}
