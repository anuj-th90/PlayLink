package com.wifigamepad.controller.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.wifigamepad.controller.MainActivity
import com.wifigamepad.controller.R
import com.wifigamepad.controller.domain.model.ConnectionState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows a persistent, ongoing notification in the status bar/notification
 * panel for exactly as long as the phone is paired to a PC host — mirroring
 * what's actually true of the connection (the user asked for this because
 * there was previously no in-panel indication the controller was live).
 *
 * This is a plain notification, not a foreground service: PlayLink doesn't
 * need to keep running after the user leaves/kills the app, it only needs to
 * reflect connection state while the app process is alive, which matches
 * GamepadWebSocketClient's own lifetime. If background operation (e.g.
 * surviving the Activity being backgrounded while still gaming on the PC)
 * becomes a requirement later, this would need to move into a foreground
 * Service instead — notifications alone don't keep a process alive.
 */
@Singleton
class ConnectionNotifier @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val CHANNEL_ID = "connection_status"
        private const val NOTIFICATION_ID = 1001
    }

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Connection status",
                NotificationManager.IMPORTANCE_LOW // no sound/heads-up — this is a status indicator
            ).apply {
                description = "Shows when this phone is connected to a PC as a gamepad"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    /** Call whenever the connection state changes; shows/updates/clears the notification to match. */
    fun onConnectionStateChanged(state: ConnectionState) {
        when (state) {
            is ConnectionState.Connected -> show(state)
            else -> clear()
        }
    }

    private fun show(state: ConnectionState.Connected) {
        if (!hasPostNotificationsPermission()) return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_gamepad)
            .setContentTitle("Connected to ${state.host.name}")
            .setContentText("Controlling ${state.host.ip}:${state.host.port}")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)       // can't be swiped away while actually connected
            .setOnlyAlertOnce(true) // don't re-buzz/re-sound on every update
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun clear() {
        notificationManager.cancel(NOTIFICATION_ID)
    }

    private fun hasPostNotificationsPermission(): Boolean {
        // Only gated at runtime from API 33 (Tiramisu) onward; granted by
        // manifest alone on older versions.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ActivityCompat.checkSelfPermission(
            context, android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }
}
