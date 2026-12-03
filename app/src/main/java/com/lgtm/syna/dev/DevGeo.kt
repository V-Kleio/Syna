package com.lgtm.syna.dev

import kotlin.math.roundToInt

/** Display formatting shared by the developer screens. */
internal object DevGeo {
    fun formatDistance(m: Double): String = if (m < 1_000) "${m.roundToInt()} m" else "%.1f km".format(m / 1_000)

    fun formatAge(ms: Long): String = when {
        ms < 60_000 -> "${ms / 1_000} s ago"
        ms < 3_600_000 -> "${ms / 60_000} min ago"
        else -> "${ms / 3_600_000} h ago"
    }
}
