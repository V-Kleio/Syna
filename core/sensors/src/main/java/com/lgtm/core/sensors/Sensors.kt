package com.lgtm.core.sensors

import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import kotlinx.coroutines.flow.Flow

/**
 * GPS readings (plan section 9.3). Implementation: [FusedLocationSource].
 * Collecting the flow starts updates; cancelling the collector stops them.
 */
interface LocationSource {
    fun updates(intervalMs: Long = 5_000): Flow<GeoFix>
    suspend fun lastKnown(): GeoFix?
}

/**
 * Compass heading from the rotation-vector sensor, relative to TRUE north (plan section 9.3).
 * Implementation: [RotationHeadingSource].
 */
interface HeadingSource {
    fun heading(): Flow<Heading>
}