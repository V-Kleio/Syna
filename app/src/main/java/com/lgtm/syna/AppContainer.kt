package com.lgtm.syna

import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.TrustStore
import com.lgtm.core.network.fake.FakeIdentityManager
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.core.network.fake.FakeTrustStore
import com.lgtm.core.sensors.HeadingSource
import com.lgtm.core.sensors.LocationSource
import com.lgtm.syna.fake.FakeHeadingSource
import com.lgtm.syna.fake.FakeLocationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Hand-wired dependencies (no Hilt). Holds the fakes the UI runs against until
 * the real repos (M2) and sensors (W3) land; swap the values here when they do.
 */
class AppContainer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val accountId: String = "local"
    val trustStore: TrustStore = FakeTrustStore()

    val identity: IdentityManager = FakeIdentityManager()
    val network: FakeSynaNetwork = FakeSynaNetwork(scope)
    val location: LocationSource = FakeLocationSource()
    val heading: HeadingSource = FakeHeadingSource()
}
