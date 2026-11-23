package com.lgtm.syna.dev

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import com.lgtm.core.model.HeadingAccuracy
import com.lgtm.core.sensors.FusedLocationSource
import com.lgtm.core.sensors.RotationHeadingSource
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Debug screen for :core:sensors (plan step 11) on one phone: the live GPS fix and the compass.
 * Check: the fix gets more accurate outdoors and works in airplane mode; the red arrow points to
 * true north (compare with a map app); "calibrate" shows up near magnets and goes after a figure-8.
 *
 * Owned by M1. Not a product screen.
 */
@Composable
fun SensorsTestScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val location = remember { FusedLocationSource(context) }
    val compass = remember { RotationHeadingSource(context, location) }

    var fix by remember { mutableStateOf<GeoFix?>(null) }
    var heading by remember { mutableStateOf<Heading?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var granted by remember { mutableStateOf(hasLocationPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasLocationPermission(context)
    }

    LaunchedEffect(granted) {
        if (!granted) return@LaunchedEffect
        try {
            location.updates(intervalMs = 2_000).collect { fix = it }
        } catch (e: SecurityException) {
            problem = "location permission missing"
        }
    }
    LaunchedEffect(Unit) {
        try {
            compass.heading().collect { heading = it }
        } catch (e: IllegalStateException) {
            problem = e.message
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Sensors test", style = MaterialTheme.typography.titleLarge)
        if (!granted) {
            Button(onClick = {
                launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }) { Text("Grant location") }
        }
        problem?.let { Text("Problem: $it", color = MaterialTheme.colorScheme.error) }

        HorizontalDivider()
        Text("GPS", style = MaterialTheme.typography.titleSmall)
        val f = fix
        if (f == null) {
            Text("waiting for a fix… (outdoors is faster)")
        } else {
            Text("%.6f, %.6f".format(f.lat, f.lon))
            Text("± ${f.accuracyM.roundToInt()} m · taken ${DevGeo.formatAge((now - f.fixTime).coerceAtLeast(0))}")
            val declination = GeomagneticField(f.lat.toFloat(), f.lon.toFloat(), 0f, now).declination
            Text("declination %+.1f° (magnetic → true north)".format(declination))
        }

        HorizontalDivider()
        Text("Compass", style = MaterialTheme.typography.titleSmall)
        val h = heading
        if (h == null) {
            Text("waiting for the sensor…")
        } else {
            Text("${h.azimuthDeg.roundToInt()}° from true north · accuracy ${h.accuracy}")
            if (f == null) Text("(no GPS fix yet: still magnetic north)", style = MaterialTheme.typography.bodySmall)
            if (h.accuracy == HeadingAccuracy.UNRELIABLE || h.accuracy == HeadingAccuracy.LOW) {
                Text("Calibrate: move the phone in a figure-8", color = MaterialTheme.colorScheme.error)
            }
            // Points to true north: rotate against the phone's heading. Hold the phone flat.
            Text("↑", fontSize = 96.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.rotate(-h.azimuthDeg))
            Text("N", style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal fun hasLocationPermission(context: android.content.Context) =
    context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
