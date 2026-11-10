package com.lgtm.syna.fake

import com.lgtm.core.model.Heading
import com.lgtm.core.model.HeadingAccuracy
import com.lgtm.core.sensors.HeadingSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Static heading so radar/map work before W3 sensors land. */
class FakeHeadingSource(private val azimuthDeg: Float = 0f) : HeadingSource {
    override fun heading(): Flow<Heading> = flow { emit(Heading(azimuthDeg, HeadingAccuracy.HIGH)) }
}
