package com.lgtm.syna.di

import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import com.lgtm.core.sensors.HeadingSource
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/**
 * The real sensor sources fail loudly when the runtime permission is missing
 * (SecurityException) or the phone has no rotation-vector sensor (IllegalStateException).
 * The UI already renders "no fix / waiting" states, so swallow those failures and let the
 * flow stay silent instead of cancelling the ViewModel's stateIn scope.
 */
class SafeLocationSource(private val delegate: LocationSource) : LocationSource {

    override fun updates(intervalMs: Long): Flow<GeoFix> =
        delegate.updates(intervalMs).catch { /* permission denied or GPS unavailable */ }

    override suspend fun lastKnown(): GeoFix? =
        try {
            delegate.lastKnown()
        } catch (t: Throwable) {
            null
        }
}

class SafeHeadingSource(private val delegate: HeadingSource) : HeadingSource {

    override fun heading(): Flow<Heading> =
        delegate.heading().catch { /* no rotation-vector sensor on this device */ }
}
