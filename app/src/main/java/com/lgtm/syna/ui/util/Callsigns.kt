package com.lgtm.syna.ui.util

import kotlin.random.Random

/**
 * The local callsign shuffle pool, shared by Onboarding and Login
 * (PLAN-ADDITIONS Phase 3). There are no preset chips in the UI; Randomize is the
 * only way to pull from this list.
 */
object SynaCallsigns {

    val all: List<String> = listOf(
        "Elena Vance",
        "Apex Rover",
        "Nomad-7",
        "Sierra Echo",
        "Ghost Fox",
        "Kestrel-4",
    )

    /** A callsign that is not the current one, so Randomize always changes the field. */
    fun random(excluding: String = ""): String {
        val available = all.filter { it != excluding }
        val pool = available.ifEmpty { all }
        return pool[Random.nextInt(pool.size)]
    }
}
