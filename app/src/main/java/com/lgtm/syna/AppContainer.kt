package com.lgtm.syna

import android.content.Context
import com.lgtm.core.data.ModuleWiring
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.TrustStore
import com.lgtm.core.network.fake.FakeIdentityManager
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.core.network.fake.FakeTrustStore
import com.lgtm.core.sensors.FusedLocationSource
import com.lgtm.core.sensors.HeadingSource
import com.lgtm.core.sensors.LocationSource
import com.lgtm.core.sensors.RotationHeadingSource
import com.lgtm.syna.di.SafeHeadingSource
import com.lgtm.syna.di.SafeLocationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow

/**
 * Hand-wired dependencies (no Hilt). Composition root: the one place fakes become real.
 *
 * Sensors are wired to Rafael's real implementations in :core:sensors (fused GPS + true-north
 * compass), wrapped so a denied permission or a phone without a rotation-vector sensor degrades
 * to the UI's "no fix / no heading" state instead of crashing. Identity, network and TrustStore
 * stay fake until Andrew's Room repositories land; swap those lines when they do.
 */
class AppContainer(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val appContext = context.applicationContext

    val accountId: String = "local"
    val trustStore: TrustStore = FakeTrustStore()

    /** Real local account: registration, password unlock and the profile session. */
    val profile: ProfileRepository = ModuleWiring.repository(appContext)
    val session: Flow<AccountSession> = profile.session

    val identity: IdentityManager = FakeIdentityManager()
    val network: FakeSynaNetwork = FakeSynaNetwork(scope)

    private val fusedLocation = FusedLocationSource(appContext)
    val location: LocationSource = SafeLocationSource(fusedLocation)
    val heading: HeadingSource = SafeHeadingSource(RotationHeadingSource(appContext, fusedLocation))
}
