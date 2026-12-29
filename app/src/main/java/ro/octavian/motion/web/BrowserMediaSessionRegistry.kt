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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.app.PendingIntent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import ro.octavian.motion.MainActivity
import ro.octavian.motion.R
import ro.octavian.motion.car.CarVideoLauncher
import ro.octavian.motion.data.BrowserPreferences
import ro.octavian.motion.model.BrowserMediaState

internal object BrowserMediaSessionRegistry {
    private val callbackHandler = Handler(Looper.getMainLooper())
    private var mediaSession: MediaSessionCompat? = null
    private var activeController: BrowserWebMediaController? = null
    private var browserService: BrowserMediaBrowserService? = null
    private var currentState = BrowserMediaState.None
    private var currentMetadata: MediaMetadataCompat? = null
    private var serviceStartRequested = false
    private var appContext: Context? = null
    private var resumePlaybackRequested = false

    private val resumeTimeout = Runnable {
        if (!resumePlaybackRequested) return@Runnable
        resumePlaybackRequested = false
        // The browser never came up (e.g. background activity start blocked): tell the user instead of failing silently.
        if (activeController == null) {
            val context = appContext ?: return@Runnable
            mediaSession?.setPlaybackState(
                PlaybackStateCompat.Builder()
                    .setActions(RESUMABLE_ACTIONS)
                    .setErrorMessage(
                        PlaybackStateCompat.ERROR_CODE_APP_ERROR,
                        context.getString(R.string.media_resume_open_app)
                    )
                    .setState(PlaybackStateCompat.STATE_ERROR, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 0f)
                    .build()
            )
        }
    }

    @Synchronized
    fun getSession(context: Context): MediaSessionCompat {
        mediaSession?.let { return it }
        appContext = context.applicationContext
        return MediaSessionCompat(context.applicationContext, SESSION_TAG).apply {
            setSessionActivity(
                PendingIntent.getActivity(
                    context.applicationContext,
                    SESSION_ACTIVITY_REQUEST,
                    Intent(context.applicationContext, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    activeController?.playFromMediaSession() ?: resumeLastMedia()
                }

                override fun onPause() {
                    activeController?.pauseFromMediaSession()
                }

                override fun onStop() {
                    activeController?.pauseFromMediaSession()
                }

                // Car next/previous keys: tap skips, hold seeks (see BrowserWebMediaController.handleMediaKey).
                override fun onMediaButtonEvent(mediaButtonEvent: Intent): Boolean {
                    @Suppress("DEPRECATION")
                    val event = mediaButtonEvent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
                    val direction = when (event?.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_NEXT -> 1L
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> -1L
                        else -> return super.onMediaButtonEvent(mediaButtonEvent)
                    }
                    Log.d(TAG, "Media key $event")
                    activeController?.handleMediaKey(event, direction)
                    return true
                }

                override fun onSkipToNext() {
                    activeController?.skipNext()
                }

                override fun onSkipToPrevious() {
                    activeController?.skipPrevious()
                }

                override fun onSeekTo(pos: Long) {
                    activeController?.seekTo(pos)
                }

                override fun onFastForward() {
                    activeController?.seekBy(FAST_FORWARD_INTERVAL_MS)
                }

                override fun onRewind() {
                    activeController?.seekBy(-FAST_FORWARD_INTERVAL_MS)
                }

                override fun onPlayFromMediaId(mediaId: String?, extras: android.os.Bundle?) {
                    if (activeController == null) {
                        resumeLastMedia()
                    } else if (mediaId == null || mediaId == currentState.mediaId) {
                        activeController?.playFromMediaSession()
                    }
                }

                // "Full Motion" button on the media screen: offers a car notification that reopens the video screen.
                override fun onCustomAction(action: String?, extras: android.os.Bundle?) {
                    if (action == CarVideoLauncher.ACTION_SHOW_VIDEO) appContext?.let(CarVideoLauncher::post)
                }

                override fun onPlayFromSearch(query: String?, extras: android.os.Bundle?) {
                    val controller = activeController
                    if (controller != null) {
                        controller.searchYouTubeFromMediaSession(query, extras)
                    } else {
                        // No browser open (e.g. the car screen was closed by Waze): search and play audio-only.
                        appContext?.let { AudioOnlyPlayer.start(it, url = null, searchQuery = query, extras = extras) }
                    }
                }
            }, callbackHandler)
        }.also {
            mediaSession = it
            publishResumableState(it)
            val app = context.applicationContext
            callbackHandler.post { AudioOnlyPlayer.observeCarConnection(app) }
        }
    }

    private val reannounceSession = Runnable {
        val session = synchronized(this) { mediaSession?.takeIf { currentState.isAvailable } } ?: return@Runnable
        if (!session.isActive) return@Runnable
        session.isActive = false
        session.isActive = true
    }

    /**
     * On the head unit, each audio focus grant to Motion makes the cluster app blank the track shown on the
     * instrument cluster. The listener that feeds the cluster sends a track only when it changes, so it would
     * not send it again. Re-announcing the session afterwards makes it pick the session again and send it.
     */
    fun reannounceAfterFocusGrant() {
        callbackHandler.removeCallbacks(reannounceSession)
        callbackHandler.postDelayed(reannounceSession, FOCUS_GRANT_REANNOUNCE_DELAY_MS)
    }

    fun attach(context: Context, controller: BrowserWebMediaController): MediaSessionCompat {
        // A browser shell (phone or car video screen) opening takes over from the audio-only player.
        // The player saves its position first, so the shell resumes the same media at the same point.
        if (!AudioOnlyPlayer.isConstructing && AudioOnlyPlayer.isRunning()) {
            Log.i(TAG, "Browser shell opened: handing playback over from the audio-only player")
            AudioOnlyPlayer.stop()
        }
        return attachController(context, controller)
    }

    @Synchronized
    private fun attachController(context: Context, controller: BrowserWebMediaController): MediaSessionCompat {
        activeController = controller
        currentState = BrowserMediaState.None
        return getSession(context)
    }

    fun updateState(
        controller: BrowserWebMediaController,
        state: BrowserMediaState,
        metadata: MediaMetadataCompat?,
        playbackState: PlaybackStateCompat,
        updateMetadata: Boolean
    ) {
        val session: MediaSessionCompat
        val service: BrowserMediaBrowserService?
        val startedPlaying: Boolean
        synchronized(this) {
            if (activeController !== controller) {
                // Another shell (phone or car) owns the session; the one that is playing takes it over.
                // "Most recent shell wins" alone broke the phone: Android Auto re-binds the car service after
                // every install or process restart, so the car shell was created last and swallowed the phone's
                // updates, leaving YouTube Music as the system's current media app.
                if (!state.isPlaying) return
                activeController = controller
            }
            startedPlaying = state.isPlaying && !currentState.isPlaying
            currentState = state
            if (updateMetadata) currentMetadata = metadata
            session = getSession(controller.applicationContext)
            service = browserService
        }

        // Publish metadata and state before (re)activating: session listeners choose a player when the
        // active-session list changes and read its state right then, so it must already say "playing".
        if (updateMetadata) session.setMetadata(metadata)
        session.setPlaybackState(withVideoAction(controller.applicationContext, playbackState))
        if (startedPlaying && session.isActive && isAutomotive(controller.applicationContext)) {
            // The active-session list only changes on (de)activation, not when playback starts. Listeners that
            // pick "the playing session" at that moment (the instrument cluster's track feed on the head unit)
            // stay on another player if our session was activated while paused or loading. Re-announce it.
            session.isActive = false
        }
        session.isActive = state.isAvailable
        service?.updateForState(state)
        if (resumePlaybackRequested && state.isAvailable) {
            if (state.isPlaying) {
                resumePlaybackRequested = false
                callbackHandler.removeCallbacks(resumeTimeout)
            } else {
                controller.playFromMediaSession()
            }
        }
        if (state.isPlaying && service == null) {
            startBrowserService(controller.applicationContext)
        }
    }

    fun detach(controller: BrowserWebMediaController) {
        val session: MediaSessionCompat
        val service: BrowserMediaBrowserService?
        val wasPlaying: Boolean
        synchronized(this) {
            if (activeController !== controller) return
            wasPlaying = currentState.isPlaying
            activeController = null
            currentState = BrowserMediaState.None
            currentMetadata = null
            session = mediaSession ?: return
            service = browserService
        }

        session.isActive = false
        publishResumableState(session)
        service?.updateForState(BrowserMediaState.None)

        // The shell playing in the car went away (Android Auto ends the navigation session when Waze opens):
        // keep the sound going audio-only from the saved checkpoint instead of leaving the session dead.
        if (wasPlaying && !AudioOnlyPlayer.owns(controller) && AudioOnlyPlayer.isInCar()) {
            Log.i(TAG, "Playing shell closed in the car: continuing audio-only")
            callbackHandler.post { resumeLastMedia() }
        }
    }

    // With no browser open, expose the last played item as paused so a media host can offer to resume it.
    // The session stays inactive so it doesn't take media buttons from other players.
    // Note: Android Auto does not use this to choose its startup source (see BrowserMediaBrowserService.onGetRoot);
    // it is kept as standard resumption support.
    private fun publishResumableState(session: MediaSessionCompat) {
        val checkpoint = appContext?.let(BrowserPreferences::getMediaCheckpoint)
        if (checkpoint == null) {
            session.setMetadata(null)
            session.setPlaybackState(
                PlaybackStateCompat.Builder()
                    .setState(PlaybackStateCompat.STATE_NONE, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 0f)
                    .build()
            )
            return
        }
        val title = checkpoint.title.ifBlank { Uri.parse(checkpoint.pageUrl).host.orEmpty() }
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, checkpoint.mediaId)
                .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_URI, checkpoint.pageUrl)
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, checkpoint.artist)
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, checkpoint.artist)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, checkpoint.durationMs)
                .apply {
                    checkpoint.artworkUrl?.let {
                        putString(MediaMetadataCompat.METADATA_KEY_ART_URI, it)
                        putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON_URI, it)
                    }
                }
                .build()
        )
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(RESUMABLE_ACTIONS)
                .apply { appContext?.let { addCustomAction(CarVideoLauncher.customAction(it)) } }
                .setState(PlaybackStateCompat.STATE_PAUSED, checkpoint.positionMs, 0f)
                .build()
        )
    }

    // Plays the last played page audio-only (works in the background and while driving); playback starts once its
    // media is detected (see updateState). Falls back to opening the browser if the player cannot be created.
    private fun resumeLastMedia() {
        val context = appContext ?: return
        val checkpoint = BrowserPreferences.getMediaCheckpoint(context) ?: return
        resumePlaybackRequested = true
        callbackHandler.removeCallbacks(resumeTimeout)
        callbackHandler.postDelayed(resumeTimeout, RESUME_TIMEOUT_MS)
        if (AudioOnlyPlayer.start(context, checkpoint.pageUrl)) return
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(checkpoint.pageUrl), context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (error: RuntimeException) {
            Log.w(TAG, "Unable to open the browser to resume media", error)
        }
    }

    @Synchronized
    fun registerService(service: BrowserMediaBrowserService): BrowserMediaState {
        browserService = service
        serviceStartRequested = false
        return currentState
    }

    @Synchronized
    fun unregisterService(service: BrowserMediaBrowserService) {
        if (browserService !== service) return
        browserService = null
        serviceStartRequested = false
    }

    @Synchronized
    fun isActive(controller: BrowserWebMediaController): Boolean = activeController === controller

    @Synchronized
    fun currentState(): BrowserMediaState = currentState

    @Synchronized
    fun currentMetadata(): MediaMetadataCompat? = currentMetadata

    // Adds the "Full Motion" button to every playback state the session publishes (not on Android Automotive).
    private fun withVideoAction(context: Context, state: PlaybackStateCompat): PlaybackStateCompat {
        if (isAutomotive(context)) return state
        if (state.customActions.any { it.action == CarVideoLauncher.ACTION_SHOW_VIDEO }) return state
        return PlaybackStateCompat.Builder(state).addCustomAction(CarVideoLauncher.customAction(context)).build()
    }

    private fun isAutomotive(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)

    private fun playbackServiceClass(context: Context): Class<out BrowserMediaBrowserService> =
        if (isAutomotive(context)) AutomotiveMediaPlaybackService::class.java else BrowserMediaBrowserService::class.java

    /**
     * The Android Automotive launcher lists every MediaBrowserService as its own app tile. Disable the
     * browsable service there so only the browser shows; playback keeps its notification through
     * [AutomotiveMediaPlaybackService]. Phones (and Android Auto projection) keep the browsable service.
     */
    fun hideMediaSourceOnAutomotive(context: Context) {
        if (!isAutomotive(context)) return
        val component = ComponentName(context, BrowserMediaBrowserService::class.java)
        val disabled = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        if (context.packageManager.getComponentEnabledSetting(component) == disabled) return
        context.packageManager.setComponentEnabledSetting(component, disabled, PackageManager.DONT_KILL_APP)
    }

    private fun startBrowserService(context: Context) {
        synchronized(this) {
            if (serviceStartRequested || browserService != null) return
            serviceStartRequested = true
        }
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, playbackServiceClass(context))
                    .setAction(BrowserMediaBrowserService.ACTION_UPDATE)
            )
        } catch (error: IllegalStateException) {
            synchronized(this) { serviceStartRequested = false }
            Log.e(TAG, "Unable to start the media playback service", error)
        }
    }

    private const val SESSION_TAG = "Motion.WebMedia"
    const val FAST_FORWARD_INTERVAL_MS = 15_000L
    private const val SESSION_ACTIVITY_REQUEST = 2039
    private const val RESUME_TIMEOUT_MS = 20_000L
    private const val FOCUS_GRANT_REANNOUNCE_DELAY_MS = 600L
    private const val RESUMABLE_ACTIONS = PlaybackStateCompat.ACTION_PLAY or
        PlaybackStateCompat.ACTION_PLAY_PAUSE or
        PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
        PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH
    private const val TAG = "BrowserMediaSession"
}
