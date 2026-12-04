package com.lgtm.syna

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.network.NearbyPermissions
import com.lgtm.syna.notify.MessageNotifier
import com.lgtm.syna.ui.navigation.SynaNav

@Composable
fun SynaApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val container = remember { AppContainer(context.applicationContext) }
    val session by container.session.collectAsState(initial = AccountSession.Loading)
    val notifier = remember { MessageNotifier(context.applicationContext) }

    // The radio needs Bluetooth (plus location) permissions, not just GPS.
    var permissionsGranted by remember { mutableStateOf(NearbyPermissions.missing(context).isEmpty()) }
    val requestPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permissionsGranted = NearbyPermissions.missing(context).isEmpty()
    }

    LaunchedEffect(Unit) {
        permissionsGranted = NearbyPermissions.missing(context).isEmpty()
        val missing = missingRuntimePermissions(context)
        if (missing.isNotEmpty()) requestPermissions.launch(missing.toTypedArray())
    }

    // Remember a grant made from system settings while the app was in the background.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionsGranted = NearbyPermissions.missing(context).isEmpty()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // One connection, only while the account is unlocked and the radio can start.
    LaunchedEffect(session, permissionsGranted) {
        if (session is AccountSession.Unlocked && permissionsGranted) {
            container.startConnection(
                onNewMessage = { friendId, name, text, atMs ->
                    notifier.notify(friendId, name, text, atMs)
                },
            )
        } else {
            container.stopConnection()
        }
    }

    SynaNav(container, session)
}

/**
 * Runtime permissions the app still has to ask for: the radio's permissions plus
 * notification posting on API 33+. Requesting notifications never blocks the radio.
 */
private fun missingRuntimePermissions(context: Context): List<String> = buildList {
    addAll(NearbyPermissions.missing(context))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}
