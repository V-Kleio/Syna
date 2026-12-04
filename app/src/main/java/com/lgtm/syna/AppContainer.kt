package com.lgtm.syna

import android.content.Context
import com.lgtm.core.data.ModuleWiring
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.MessageDeliveryRepository
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.network.SynaNetworks
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.TrustStore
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
 * Profile, contacts, chat and identity are the real Room/Keystore implementations.
 * Network, trust store and locations stay scripted until the network phases land.
 * Sensors are wrapped so a denied permission or a phone without a rotation-vector
 * sensor degrades to the UI's "no fix / no heading" state instead of crashing.
 */
class AppContainer(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val appContext = context.applicationContext

    /**
     * Mirrors `:core:data`'s internal LOCAL_ACCOUNT_ID. It cannot be imported across the
     * module boundary, but it must match the account id the profile repository registered.
     */
    private val localAccountId = "device_profile_1"

    val accountId: String = localAccountId
    val trustStore: TrustStore = FakeTrustStore()

    /** Real local account: registration, password unlock and the profile session. */
    val profile: ProfileRepository = ModuleWiring.repository(appContext)
    val session: Flow<AccountSession> = profile.session

    /** Real QR-verified contacts for the unlocked account. */
    val contacts: ContactRepository = ModuleWiring.contacts(appContext)

    /** Real offline chat timeline and outgoing delivery state for the unlocked account. */
    val chat: ChatRepository = ModuleWiring.chat(appContext)
    val deliveries: MessageDeliveryRepository = ModuleWiring.deliveries(appContext)

    val identity: IdentityManager = SynaNetworks.identityManager()
    val network: FakeSynaNetwork = FakeSynaNetwork(scope)

    private val fusedLocation = FusedLocationSource(appContext)
    val location: LocationSource = SafeLocationSource(fusedLocation)
    val heading: HeadingSource = SafeHeadingSource(RotationHeadingSource(appContext, fusedLocation))
}
