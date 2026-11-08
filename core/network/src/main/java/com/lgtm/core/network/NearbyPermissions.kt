package com.lgtm.core.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Runtime permissions Nearby needs on our minSdk 31 (plan section 8.2).
 * The manifest entries live in this module's AndroidManifest.xml; M3 shows the prompts.
 */
object NearbyPermissions {

    fun required(): List<String> = buildList {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
        // Nearby needs location on API 31; we need it everywhere for GPS sharing anyway.
        // Android 12+ requires asking for COARSE together with FINE.
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
    }

    fun missing(context: Context): List<String> =
        required().filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
}
