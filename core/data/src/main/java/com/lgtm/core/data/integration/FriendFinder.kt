package com.lgtm.core.data.integration

import com.lgtm.core.data.model.FriendDirections
import com.lgtm.core.data.model.FriendFinderState
import com.lgtm.core.data.model.isValidLocation
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.LastKnownLocationRepository
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import com.lgtm.core.sensors.HeadingSource
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import java.util.UUID

internal class FriendFinder(
    private val profile: ProfileRepository,
    private val friends: LastKnownLocationRepository,
    private val location: LocationSource,
    private val compass: HeadingSource,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(friendId: UUID): Flow<FriendFinderState> = profile.session
        .map { it is AccountSession.Unlocked }.distinctUntilChanged()
        .flatMapLatest { unlocked ->
            if (unlocked) observeUnlocked(friendId) else flowOf(FriendFinderState())
        }

    private fun observeUnlocked(friendId: UUID): Flow<FriendFinderState> {
        val deviceLocation = flow<GeoFix?> {
            emit(null)
            emit(location.lastKnown())
            location.updates().collect { emit(it) }
        }.catch { /* Preserve the last available fix if the location source stops. */ }
        val heading = compass.heading().map<Heading, Heading?> { it }
            .onStart { emit(null) }.catch { emit(null) }
        return combine(friends.observeLastKnownLocation(friendId), deviceLocation, heading) { saved, local, azimuth ->
            val fix = local?.takeIf { it.isValidLocation() }
            val direction = if (saved != null && fix != null) {
                FriendDirections.calculate(fix, saved.fix, azimuth)
            } else null
            FriendFinderState(lastLocation = saved, direction = direction, deviceFix = fix, heading = azimuth)
        }
    }
}
