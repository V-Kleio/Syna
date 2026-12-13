package com.lgtm.syna

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.network.NearbyPermissions
import com.lgtm.syna.notify.MessageNotifier
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.navigation.SynaNav
import com.lgtm.syna.ui.screen.launch.LaunchScreen

@Composable
fun SynaApp(
    openChatId: String? = null,
    onChatOpened: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val container = remember { AppContainer(context.applicationContext) }
    val session by container.session.collectAsState(initial = AccountSession.Loading)
    val radioState by container.radio.state.collectAsState()
    val notifier = remember { MessageNotifier(context.applicationContext) }

    // One short brand moment per cold start; tapping skips it.
    var showLaunch by rememberSaveable { mutableStateOf(true) }

    // The radio needs Bluetooth (plus location) permissions, not just GPS.
    var permissionsGranted by remember { mutableStateOf(NearbyPermissions.missing(context).isEmpty()) }
    var resumeTick by remember { mutableStateOf(0) }
    val requestPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permissionsGranted = NearbyPermissions.missing(context).isEmpty()
    }

    // The radio adapter state outlives the activity; keep the receiver only while
    // this container is in composition.
    DisposableEffect(container) {
        onDispose { container.radio.close() }
    }

    LaunchedEffect(showLaunch) {
        permissionsGranted = NearbyPermissions.missing(context).isEmpty()
        // Let the welcome finish before a system permission dialog covers it.
        if (!showLaunch) {
            val missing = missingRuntimePermissions(context)
            if (missing.isNotEmpty()) requestPermissions.launch(missing.toTypedArray())
        }
    }

    LaunchedEffect(permissionsGranted) {
        container.radio.refresh()
    }

    // Remember a grant made from system settings while the app was in the background.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionsGranted = NearbyPermissions.missing(context).isEmpty()
                container.radio.refresh()
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // One connection, only while the account is unlocked and the radio can start.
    // A Bluetooth toggle changes radioState, so the network is restarted after
    // the user turns Bluetooth back on.
    LaunchedEffect(session, permissionsGranted, radioState, resumeTick) {
        if (session is AccountSession.Unlocked &&
            permissionsGranted &&
            radioState is RadioState.Ready
        ) {
            container.startConnection(
                onNewMessage = { friendId, name, text, atMs ->
                    notifier.notify(friendId, name, text, atMs)
                },
            )
            // Pairing is allowed while the unlocked app is open, not only while
            // the pair screen is visible. Unknown sessions still carry pair frames only.
            container.pairing.start()
        } else {
            container.pairing.stop()
            container.stopConnection()
        }
    }

    Box(Modifier.fillMaxSize()) {
        SynaNav(
            container = container,
            session = session,
            openChatId = openChatId,
            onChatOpened = onChatOpened,
        )
        if (showLaunch) {
            LaunchScreen(onDone = { showLaunch = false })
        }
    }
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
