package com.lgtm.syna.ui.util

import android.content.Context
import android.content.pm.ApplicationInfo

/**
 * True only for a debuggable APK.
 *
 * BuildConfig is not generated in this module (only Compose is enabled), so the
 * application flag is the gate for debug-only UI such as the state gallery.
 */
fun Context.isDebuggable(): Boolean =
    (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
