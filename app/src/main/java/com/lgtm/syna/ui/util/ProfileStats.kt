package com.lgtm.syna.ui.util

import com.lgtm.core.model.GeoFix

/** Pure distance helpers for the Profile stat row (PLAN-ADDITIONS §3.2.7). */
object ProfileStats {

    /**
     * Distance to the closest live fix, or null when either end is missing.
     *
     * The caller filters fix owners to live peer states, so a fix from a LOST or
     * NOT_MUTUAL peer never makes the `live fix` caption untrue.
     */
    fun nearestMeters(my: GeoFix?, fixes: Collection<GeoFix>): Double? {
        if (my == null || fixes.isEmpty()) return null
        return fixes.minOf { fix -> RadarMath.distanceMeters(my, fix) }
    }
}
