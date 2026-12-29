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

package ro.octavian.motion.car

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.support.v4.media.session.PlaybackStateCompat
import android.util.Log
import androidx.car.app.notification.CarAppExtender
import androidx.car.app.notification.CarPendingIntent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ro.octavian.motion.R

/**
 * Brings the video screen (Full Motion) back on the car display.
 *
 * Android Auto does not let a media app or the phone open a car screen directly. The supported way is a
 * car notification (CarAppExtender) whose tap target is a CarPendingIntent for FullscreenCarService:
 * the user taps it on the head unit, Full Motion opens and the media checkpoint resumes the same video.
 */
object CarVideoLauncher {
    const val ACTION_SHOW_VIDEO = "ro.octavian.motion.action.SHOW_VIDEO"
    private const val CHANNEL_ID = "car_video_launch"
    private const val NOTIFICATION_ID = 2060
    private const val REQUEST_CODE = 2061
    private const val TIMEOUT_MS = 15_000L
    private const val TAG = "CarVideoLauncher"

    /** "Full Motion" button for the media player (car media screen and system media controls). */
    fun customAction(context: Context): PlaybackStateCompat.CustomAction =
        PlaybackStateCompat.CustomAction.Builder(
            ACTION_SHOW_VIDEO,
            context.getString(R.string.full_screen_app_name),
            R.drawable.ic_fullscreen_browser
        ).build()

    /** Shows the "tap for video" notification on the car screen. */
    fun post(context: Context) {
        val app = context.applicationContext
        try {
            val title = app.getString(R.string.full_screen_app_name)
            val text = "Atinge pentru video"
            app.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, title, NotificationManager.IMPORTANCE_HIGH)
            )
            val carIntent = Intent().setComponent(ComponentName(app, FullscreenCarService::class.java))
            val openVideo = CarPendingIntent.getCarApp(app, REQUEST_CODE, carIntent, PendingIntent.FLAG_UPDATE_CURRENT)
            val notification = NotificationCompat.Builder(app, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_fullscreen_browser)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setTimeoutAfter(TIMEOUT_MS)
                .extend(
                    CarAppExtender.Builder()
                        .setContentTitle(title)
                        .setContentText(text)
                        .setSmallIcon(R.drawable.ic_fullscreen_browser)
                        .setContentIntent(openVideo)
                        .setImportance(NotificationManager.IMPORTANCE_HIGH)
                        .build()
                )
                .build()
            NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, notification)
            Log.i(TAG, "Posted the show-video car notification")
        } catch (error: SecurityException) {
            Log.w(TAG, "Notification permission missing: cannot offer the video screen", error)
        } catch (error: RuntimeException) {
            Log.e(TAG, "Unable to post the show-video car notification", error)
        }
    }
}
