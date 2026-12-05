package com.lgtm.syna.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.lgtm.syna.MainActivity
import com.lgtm.syna.R
import java.util.UUID

/**
 * Shows one notification per contact for inbound chat messages.
 *
 * The notification body stays plain text: no peer ids, keys or other transport details.
 * The channel is created on construction; creating it again is a no-op.
 */
class MessageNotifier(context: Context) {
    private val appContext = context.applicationContext
    private val manager = NotificationManagerCompat.from(appContext)

    init {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        )
        appContext.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    /**
     * Notifies about a message from [friendId]. Successive messages from the same contact
     * reuse one notification id, so they update instead of stacking. Does nothing when
     * notifications are unavailable or not permitted.
     */
    fun notify(friendId: UUID, displayName: String, text: String, atMs: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!manager.areNotificationsEnabled()) return

        val contentIntent = PendingIntent.getActivity(
            appContext,
            friendId.hashCode(),
            Intent(appContext, MainActivity::class.java).apply {
                putExtra(EXTRA_CHAT_FRIEND_ID, friendId.toString())
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_syna_notification)
            .setContentTitle(displayName)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setWhen(atMs)
            .setShowWhen(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            manager.notify(friendId.hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the post.
        }
    }

    companion object {
        const val EXTRA_CHAT_FRIEND_ID = "com.lgtm.syna.extra.CHAT_FRIEND_ID"
        private const val CHANNEL_ID = "messages"
        private const val CHANNEL_NAME = "Messages"
    }
}
