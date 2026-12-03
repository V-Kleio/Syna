package com.lgtm.core.data.model

import com.lgtm.core.model.GeoFix
import java.util.UUID

/**
 * Most recent accepted fix for a friend. Use [receivedAtMs] to display its age on this device.
 */
data class FriendLastLocation(
    val friendId: UUID,
    val fix: GeoFix,
    val receivedAtMs: Long,
) {
    init {
        require(fix.isValidLocation()) { "Invalid coordinates or horizontal accuracy" }
    }
}

internal fun GeoFix.isValidLocation(): Boolean =
    lat in -90.0..90.0 && lon in -180.0..180.0 && accuracyM.isFinite() && accuracyM >= 0f
