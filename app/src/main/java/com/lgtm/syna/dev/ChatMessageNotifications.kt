package com.lgtm.syna.dev

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.lgtm.syna.MainActivity
import com.lgtm.syna.R
import java.util.UUID

internal object ChatMessageNotifications {
    private const val CHANNEL_ID = "syna_chat_messages"

    fun show(context: Context, friendId: UUID, senderName: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "Not posting chat notification because POST_NOTIFICATIONS is not granted")
            return
        }

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.syna_channel_messages), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val openApp = PendingIntent.getActivity(
            context,
            friendId.hashCode(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_syna_notification)
            .setContentTitle("Message from $senderName")
            .setContentText(text)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(friendId.hashCode(), notification)
            Log.d(TAG, "Posted chat notification for friend=${friendId.hashCode()}")
        } catch (_: SecurityException) {
            Log.w(TAG, "Notification permission was revoked while posting")
        }
    }

    private const val TAG = "SynaChatNotification"
}
