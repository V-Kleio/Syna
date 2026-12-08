package com.lgtm.syna.radio

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.lgtm.core.network.NearbyPermissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the UI needs to know before it offers a nearby action. */
sealed interface RadioState {
    data object Ready : RadioState

    data object BluetoothOff : RadioState

    data class MissingPermissions(val permissions: List<String>) : RadioState

    data object Unavailable : RadioState
}

/**
 * Live Bluetooth and Nearby readiness for the UI. The network has its own
 * BluetoothOff status; this class is the earlier, passive check that prevents a
 * pairing action from looking active when the radio is off.
 */
class RadioStatus(context: Context) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(read())
    val state: StateFlow<RadioState> = _state.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refresh()
        }
    }

    init {
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    fun refresh() {
        _state.value = read()
    }

    fun close() {
        runCatching { appContext.unregisterReceiver(receiver) }
    }

    /** The system dialog. The app never toggles Bluetooth silently. */
    fun enableIntent(): Intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)

    private fun read(): RadioState {
        val missing = NearbyPermissions.missing(appContext)
        if (missing.isNotEmpty()) return RadioState.MissingPermissions(missing)
        val adapter = runCatching {
            appContext.getSystemService(BluetoothManager::class.java)?.adapter
        }.getOrNull() ?: return RadioState.Unavailable
        return try {
            if (adapter.isEnabled) RadioState.Ready else RadioState.BluetoothOff
        } catch (_: SecurityException) {
            RadioState.MissingPermissions(NearbyPermissions.required())
        }
    }
}
