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
 * Type `connectedDevice` (step 10 adds `location` while sharing). Android only allows starting it
 * while the app is visible, which is true right after login, when M2 calls start().
 */
class SynaNetworkService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var showing = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            SynaNetworks.network(this).stop()         // followStatus then stops this service
            return START_NOT_STICKY
        }
        if (!showing) {
            try {
                startForeground(NOTIFICATION_ID, notification(securedFriends = 0), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } catch (e: RuntimeException) {           // e.g. Bluetooth permission revoked meanwhile
                Log.w(TAG, "startForeground failed: ${e.javaClass.simpleName}")
                stopSelf()
                return START_NOT_STICKY
            }
            showing = true
            scope.launch {
                SynaNetworks.network(this@SynaNetworkService).peers.collect { peers ->
                    val count = peers.values.count { it == PeerState.SECURED }
                    getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(count))
                }
            }
        }
        // Not sticky: after the system kills us there is no logged-in session to restore.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(securedFriends: Int): Notification {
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
            .setContentText(resources.getQuantityString(R.plurals.syna_online_friends, securedFriends, securedFriends))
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
