package com.lgtm.core.network.service

import com.lgtm.core.network.api.NetworkStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForegroundFollowerTest {

    @Test
    fun `the service runs exactly while the network is Running`() = runTest(UnconfinedTestDispatcher()) {
        val status = MutableStateFlow<NetworkStatus>(NetworkStatus.Stopped)
        val calls = mutableListOf<String>()
        backgroundScope.followStatus(status, start = { calls += "start" }, stop = { calls += "stop" })

        assertEquals(emptyList<String>(), calls)                 // nothing at first
        status.value = NetworkStatus.MissingPermissions(listOf("x"))
        assertEquals(emptyList<String>(), calls)                 // never ran: nothing to stop
        status.value = NetworkStatus.Running
        status.value = NetworkStatus.Running
        status.value = NetworkStatus.Stopped
        status.value = NetworkStatus.Running
        status.value = NetworkStatus.Failed("radio")

        assertEquals(listOf("start", "stop", "start", "stop"), calls)
    }
}
