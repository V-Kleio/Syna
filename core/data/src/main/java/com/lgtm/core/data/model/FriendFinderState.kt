package com.lgtm.core.data.model

import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading

/** Finder data for one contact. A saved fix remains usable while that contact is offline. */
data class FriendFinderState(
    val lastLocation: FriendLastLocation? = null,
    val direction: FriendDirection? = null,
    val deviceFix: GeoFix? = null,
    val heading: Heading? = null,
)
