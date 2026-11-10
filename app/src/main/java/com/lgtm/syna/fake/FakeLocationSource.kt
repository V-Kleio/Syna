package com.lgtm.syna.fake

import com.lgtm.core.model.GeoFix
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Fixed "you" near Baegundae so map/radar screens work before W3 sensors land. */
class FakeLocationSource(
    private val fix: GeoFix = GeoFix(37.6575, 126.9790, 6f, System.currentTimeMillis()),
) : LocationSource {
    override fun updates(intervalMs: Long): Flow<GeoFix> = flow {
        while (true) {
            emit(fix.copy(fixTime = System.currentTimeMillis()))
            delay(intervalMs)
        }
    }

    override suspend fun lastKnown(): GeoFix? = fix
}
