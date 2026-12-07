package com.lgtm.core.sensors

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.lgtm.core.model.GeoFix
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.tasks.await

/**
 * GPS through Google's Fused Location Provider (plan 9.3). It works offline: with no network it
 * falls back to raw GPS, and Play services is already required by Nearby.
 *
 * Needs ACCESS_FINE_LOCATION (or COARSE) at runtime; M3 asks for it when sharing is first
 * switched on. Without it, [updates] fails with SecurityException and [lastKnown] returns null.
 * With the screen off, updates continue only while the network's foreground service has the
 * location type, i.e. while SynaNetwork.locationSharing is on.
 */
class FusedLocationSource(context: Context) : LocationSource {

    private val app = context.applicationContext
    private val client = LocationServices.getFusedLocationProviderClient(app)

    @SuppressLint("MissingPermission")   // checked by requirePermission()
    override fun updates(intervalMs: Long): Flow<GeoFix> = callbackFlow {
        requirePermission()
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { trySend(it.toGeoFix()) }
            }
        }
        client.requestLocationUpdates(request, callback, Looper.getMainLooper()).await()
        awaitClose { client.removeLocationUpdates(callback) }
    }.conflate()                              // a slow collector gets the newest fix, not a backlog

    @SuppressLint("MissingPermission")
    override suspend fun lastKnown(): GeoFix? {
        if (!hasPermission()) return null
        return try {
            client.lastLocation.await()?.toGeoFix()
        } catch (e: SecurityException) {      // revoked between the check and the call
            null
        }
    }

    private fun hasPermission() = PERMISSIONS.any { app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun requirePermission() {
        if (!hasPermission()) throw SecurityException("Location permission not granted")
    }

    private fun Location.toGeoFix() = GeoFix(
        lat = latitude,
        lon = longitude,
        accuracyM = if (hasAccuracy()) accuracy else UNKNOWN_ACCURACY_M,
        fixTime = time,                        // UTC, from the fix itself
        courseDeg = if (hasBearing() && bearing.isFinite()) normalizeBearing(bearing) else null,
        speedMps = if (hasSpeed() && speed.isFinite()) speed else null,
    )

    private fun normalizeBearing(degrees: Float): Float =
        ((degrees % 360f) + 360f) % 360f

    private companion object {
        val PERMISSIONS = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

        /** Fused fixes nearly always have an accuracy; if not, say "very rough" rather than lie. */
        const val UNKNOWN_ACCURACY_M = 1_000f
    }
}
