package com.lgtm.syna.ui.screen.map

import android.content.Context

/** Remembers whether the first-run offline map explanation should stop appearing. */
internal object OfflineMapTipStore {
    private const val PREFS = "syna_map"
    private const val KEY_DISMISSED = "offline_tip_dismissed"

    fun isDismissed(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_DISMISSED, false)

    fun dismiss(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DISMISSED, true)
            .apply()
    }
}
