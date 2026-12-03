package com.lgtm.syna.dev

import android.Manifest
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.lgtm.core.data.ModuleWiring
import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendDirections
import com.lgtm.core.data.model.FriendFinderState
import com.lgtm.core.model.HeadingAccuracy
import com.lgtm.core.network.api.PeerState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun FinderTestControls(friend: Friend, connection: PeerState?, onBack: () -> Unit) {
    val context = LocalContext.current
    var locationGranted by remember { mutableStateOf(hasLocationPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        locationGranted = hasLocationPermission(context)
    }
    val readings = remember(context.applicationContext, friend.friendId, locationGranted) {
        ModuleWiring.observeFinder(context, friend.friendId)
    }
    val state by readings.collectAsState(initial = FriendFinderState())
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(1_000)
            value = System.currentTimeMillis()
        }
    }
    val view = LocalView.current
    val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    if (debuggable) {
        LaunchedEffect(now) {
            if (view.hasWindowFocus()) logFinder(state, connection, now)
        }
    }

    TextButton(onClick = onBack) { Text("Back to friends") }
    Text("Find ${friend.displayName}", style = MaterialTheme.typography.headlineSmall)
    Text("Connection: ${connection?.name ?: "Offline"}")
    if (!locationGranted) {
        TextButton(onClick = {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }) { Text("Allow location for directions") }
    }
    val location = state.lastLocation
    if (location == null) {
        Text("No saved location yet. Ask ${friend.displayName} to share their location.")
        return
    }

    Text("Last location received ${DevGeo.formatAge((now - location.receivedAtMs).coerceAtLeast(0))}")
    Text("Friend GPS %.5f, %.5f · ± %d m".format(location.fix.lat, location.fix.lon, location.fix.accuracyM.roundToInt()))
    state.deviceFix?.let { own ->
        val age = DevGeo.formatAge((now - own.fixTime).coerceAtLeast(0))
        Text("Your GPS ± ${own.accuracyM.roundToInt()} m · taken $age")
    }
    val heading = state.heading
    if (heading != null && heading.azimuthDeg.isFinite()) {
        Text("Compass heading ${heading.azimuthDeg.roundToInt() % 360}° · accuracy ${heading.accuracy}")
    }
    val direction = state.direction
    if (direction == null) {
        Text("Waiting for your current location…")
        return
    }
    if (direction.hasCoarseFix) {
        Text("GPS accuracy is too low for directions. Both phones need an accuracy of ${FriendDirections.MAX_FIX_ACCURACY_M} m or better.")
        return
    }

    Text("About ${DevGeo.formatDistance(direction.distanceM)}", style = MaterialTheme.typography.headlineMedium)
    if (direction.accuracyRadiiOverlap) {
        Text("GPS accuracy areas overlap (${direction.combinedAccuracyM.roundToInt()} m combined). Direction is unavailable.")
        return
    }
    direction.bearingDeg?.let { Text("Bearing ${it.roundToInt() % 360}° true north") }
    val rotation = direction.arrowRotationDeg
    when {
        direction.bearingDeg == null -> Text("Direction is undefined for these positions.")
        rotation == null -> Text("Compass heading unavailable.")
        else -> {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("↑", Modifier.rotate(rotation), style = MaterialTheme.typography.displayLarge)
            }
            Text("Hold the phone flat and follow the arrow.")
            if (heading?.accuracy == HeadingAccuracy.LOW || heading?.accuracy == HeadingAccuracy.UNRELIABLE) {
                Text("Compass accuracy is low. Move the phone in a figure-eight to calibrate.")
            }
        }
    }
}

private fun logFinder(state: FriendFinderState, connection: PeerState?, now: Long) {
    val direction = state.direction
    val heading = state.heading
    val friendFix = state.lastLocation
    val ownFix = state.deviceFix
    val receivedAgeMs = friendFix?.let { (now - it.receivedAtMs).coerceAtLeast(0) }
    val ownFixAgeMs = ownFix?.let { (now - it.fixTime).coerceAtLeast(0) }
    Log.d(
        "SynaFinder",
        "connection=$connection bearingDeg=${direction?.bearingDeg} headingDeg=${heading?.azimuthDeg} " +
            "arrowDeg=${direction?.arrowRotationDeg} compassAccuracy=${heading?.accuracy} " +
            "distanceM=${direction?.distanceM} gpsOverlap=${direction?.accuracyRadiiOverlap} coarseFix=${direction?.hasCoarseFix} " +
            "ownGpsAccuracyM=${ownFix?.accuracyM} friendGpsAccuracyM=${friendFix?.fix?.accuracyM} " +
            "ownFixAgeMs=$ownFixAgeMs friendReceivedAgeMs=$receivedAgeMs",
    )
}
