package com.lgtm.core.network.service

import com.lgtm.core.network.api.NetworkStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the foreground service in step with the network (plan 8.1): [start] when the status
 * becomes Running, [stop] when it leaves Running (logout, notification Stop, failure, missing
 * permissions). Pure Kotlin so the rule is unit-tested; the Android calls are passed in.
 */
internal fun CoroutineScope.followStatus(
    status: Flow<NetworkStatus>,
    start: () -> Unit,
    stop: () -> Unit,
): Job = launch {
    status
        .map { it is NetworkStatus.Running }
        .distinctUntilChanged()
        .drop(1)                                   // the initial Stopped is not a change
        .collect { running -> if (running) start() else stop() }
}
