package com.lgtm.core.network.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import com.lgtm.core.network.R
import com.lgtm.core.network.SynaNetworks
import com.lgtm.core.network.api.PeerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * The foreground service (plan 8.1): a visible "Syna is online" notification that keeps the app
 * process alive with the screen off, so friends stay connected in a pocket (test T7).
 *
 * It holds no network state. The network is the process-wide [SynaNetworks.network]; this service
 * is started and stopped by [followStatus] when the network starts and stops, and only shows it.
 * (Changed from the plan's "service owns the network, screens bind to it": same effect, less code,
 * and the API stays the same.)
 *
 * Type `connectedDevice`, plus `location` while the user shares their location (plan 8.1.3):
 * without it Android 14+ stops GPS updates when the screen is off. Android allows adding the
 * location type only while the app is visible, which is when M2 calls setLocationSharing(true).
 * If it is refused (no location permission), the service stays `connectedDevice` only.
 */
class SynaNetworkService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var showing = false

    /** Whether the running foreground service currently has the location type. */
    private var withLocation = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            SynaNetworks.network(this).stop()         // followStatus then stops this service
            return START_NOT_STICKY
        }
        if (!showing) {
            try {
                startForeground(NOTIFICATION_ID, notification(0, sharing = false), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } catch (e: RuntimeException) {           // e.g. Bluetooth permission revoked meanwhile
                Log.w(TAG, "startForeground failed: ${e.javaClass.simpleName}")
                stopSelf()
                return START_NOT_STICKY
            }
            showing = true
            val network = SynaNetworks.network(this)
            scope.launch {
                combine(network.peers, network.locationSharing) { peers, sharing ->
                    peers.values.count { it == PeerState.SECURED } to sharing
                }.distinctUntilChanged().collect { (friends, sharing) -> show(friends, sharing) }
            }
        }
        // Not sticky: after the system kills us there is no logged-in session to restore.
        return START_NOT_STICKY
    }

    /** Update the notification; re-promote only when the location type has to change. */
    private fun show(friends: Int, sharing: Boolean) {
        if (sharing != withLocation) {
            val types = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
                (if (sharing) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
            try {
                startForeground(NOTIFICATION_ID, notification(friends, sharing), types)
                withLocation = sharing
                return
            } catch (e: RuntimeException) {           // SecurityException: no location permission, or app not visible
                Log.w(TAG, "could not ${if (sharing) "add" else "drop"} the location type: ${e.javaClass.simpleName}")
            }
        }
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(friends, sharing))
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(securedFriends: Int, sharing: Boolean): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.syna_channel_online), NotificationManager.IMPORTANCE_LOW),
        )
        val open = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val stop = PendingIntent.getService(
            this, 1, Intent(this, SynaNetworkService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_syna_online)
            .setContentTitle(getString(R.string.syna_online_title))
            .setContentText(
                resources.getQuantityString(R.plurals.syna_online_friends, securedFriends, securedFriends) +
                    if (sharing) getString(R.string.syna_online_sharing) else "",
            )
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.syna_online_stop), stop).build())
            .build()
    }

    companion object {
        private const val TAG = "SynaNetwork"
        private const val CHANNEL_ID = "syna_online"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "com.lgtm.core.network.action.STOP"

        internal fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, SynaNetworkService::class.java))
            } catch (e: IllegalStateException) {      // ForegroundServiceStartNotAllowedException: app not visible
                Log.w(TAG, "foreground service not allowed now; online only while the app is open")
            }
        }

        internal fun stop(context: Context) {
            context.stopService(Intent(context, SynaNetworkService::class.java))
        }
    }
}
