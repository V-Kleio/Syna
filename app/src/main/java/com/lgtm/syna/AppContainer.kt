package com.lgtm.syna

import android.content.Context
import com.lgtm.core.data.ModuleWiring
import com.lgtm.core.data.model.FriendFinderState
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.AttachmentRepository
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.LastKnownLocationRepository
import com.lgtm.core.data.repository.MessageDeliveryRepository
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.network.SynaNetworks
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.sensors.FusedLocationSource
import com.lgtm.core.sensors.HeadingSource
import com.lgtm.core.sensors.LocationSource
import com.lgtm.core.sensors.RotationHeadingSource
import com.lgtm.syna.di.SafeHeadingSource
import com.lgtm.syna.di.SafeLocationSource
import com.lgtm.syna.pairing.PairingCoordinator
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.radio.RadioStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Hand-wired dependencies (no Hilt). Composition root: the one place fakes become real.
 *
 * Profile, contacts, chat, identity, network and last-known locations are the real
 * implementations. The network is the process-wide [SynaNetworks] instance; a single
 * [ModuleWiring.runChatConnection] session owns starting/stopping the radio.
 * Sensors are wrapped so a denied permission or a phone without a rotation-vector
 * sensor degrades to the UI's "no fix / no heading" state instead of crashing.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** One source of truth for the singleton local account id. */
    val accountId: String = ModuleWiring.accountId()

    /** Real local account: registration, password unlock and the profile session. */
    val profile: ProfileRepository = ModuleWiring.repository(appContext)
    val session: Flow<AccountSession> = profile.session

    /** Real QR-verified contacts for the unlocked account. */
    val contacts: ContactRepository = ModuleWiring.contacts(appContext)

    /** Real offline chat timeline and outgoing delivery state for the unlocked account. */
    val chat: ChatRepository = ModuleWiring.chat(appContext)
    val attachments: AttachmentRepository = ModuleWiring.attachments(appContext)
    val deliveries: MessageDeliveryRepository = ModuleWiring.deliveries(appContext)

    /** Real last-known fixes saved by the connection for the map, chat and profiles. */
    val locations: LastKnownLocationRepository = ModuleWiring.lastKnownLocations(appContext)

    val identity: IdentityManager = SynaNetworks.identityManager()
    val network: SynaNetwork = SynaNetworks.network(appContext)

    /** Live Bluetooth readiness for Home and the pairing screens. */
    val radio: RadioStatus = RadioStatus(appContext)

    /** One paired-request state machine shared by every screen and the app overlay. */
    val pairing: PairingCoordinator = PairingCoordinator(
        profile = profile,
        contacts = contacts,
        network = network,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        radioReady = { radio.state.value is RadioState.Ready },
        log = { message -> android.util.Log.d("SynaPairing", message) },
    )

    /** Distance and screen-relative direction to a contact, driven by the live finder. */
    fun observeFinder(friendId: UUID): Flow<FriendFinderState> =
        ModuleWiring.observeFinder(appContext, friendId)

    private val fusedLocation = FusedLocationSource(appContext)
    val location: LocationSource = SafeLocationSource(fusedLocation)
    val heading: HeadingSource = SafeHeadingSource(RotationHeadingSource(appContext, fusedLocation))

    /** Owns the one long-running chat connection; the app starts and stops it with the session. */
    private val connectionScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connections = ChatConnectionOwner(
        scope = connectionScope,
        stopNetwork = { network.stop() },
        runConnection = { onNewMessage -> ModuleWiring.runChatConnection(appContext, onNewMessage) },
    )

    /**
     * Starts the single chat connection. Idempotent: a second call while it is
     * active is a no-op, and a failure is logged instead of crashing the app.
     */
    fun startConnection(onNewMessage: suspend (UUID, String, String, Long) -> Unit = { _, _, _, _ -> }) {
        connections.start(onNewMessage)
    }

    /** Stops the chat connection and the radio. Safe to call repeatedly. */
    fun stopConnection() {
        connections.stop()
    }
}
