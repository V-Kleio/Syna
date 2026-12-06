package com.lgtm.core.data

import android.content.Context
import com.lgtm.core.data.integration.ChatConnection
import com.lgtm.core.data.integration.FriendFinder
import com.lgtm.core.data.local.SynaDatabase
import com.lgtm.core.data.model.FriendFinderState
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.AttachmentRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.LOCAL_ACCOUNT_ID
import com.lgtm.core.data.repository.LastKnownLocationRepository
import com.lgtm.core.data.repository.MessageDeliveryRepository
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.data.repository.RoomChatRepository
import com.lgtm.core.data.repository.RoomContactRepository
import com.lgtm.core.data.repository.RoomLastKnownLocationRepository
import com.lgtm.core.data.repository.RoomProfileRepository
import com.lgtm.core.network.SynaNetworks
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.sensors.FusedLocationSource
import com.lgtm.core.sensors.LocationSource
import com.lgtm.core.sensors.RotationHeadingSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import java.util.UUID

object ModuleWiring {
    @Volatile
    private var instance: Repositories? = null
    private val connection = Mutex()

    fun repository(context: Context): ProfileRepository = repositories(context).profile

    /** The singleton local account key shared with the identity and profile repositories. */
    fun accountId(): String = LOCAL_ACCOUNT_ID

    fun contacts(context: Context): ContactRepository = repositories(context).contacts

    fun chat(context: Context): ChatRepository = repositories(context).chat

    fun attachments(context: Context): AttachmentRepository = repositories(context).chat

    fun deliveries(context: Context): MessageDeliveryRepository = repositories(context).chat

    fun lastKnownLocations(context: Context): LastKnownLocationRepository = repositories(context).locations

    /** Observes the distance and direction to a single contact from this device's live sensors. */
    fun observeFinder(context: Context, friendId: UUID): Flow<FriendFinderState> =
        repositories(context).finder.observe(friendId)

    /** Runs the network, outbox, and opted-in location sharing for the unlocked account. */
    suspend fun runChatConnection(
        context: Context,
        onNewMessage: suspend (friendId: UUID, senderName: String, text: String, sentAtMs: Long) -> Unit = { _, _, _, _ -> },
    ) {
        check(connection.tryLock()) { "A local chat connection is already active" }
        try {
            val repositories = repositories(context)
            ChatConnection(
                SynaNetworks.network(context), repositories.profile, repositories.contacts, repositories.chat,
                repositories.chat, repositories.locations, repositories.localLocation, onNewMessage,
            ).run(networkSession(context))
        } finally {
            connection.unlock()
        }
    }

    /** Creates a network session with the unlocked account's current contacts. */
    suspend fun networkSession(context: Context): NetworkSession {
        val repositories = repositories(context)
        return repositories.profile.whileUnlocked { NetworkSession(LOCAL_ACCOUNT_ID, repositories.contacts) }
    }

    private fun repositories(context: Context): Repositories = instance ?: synchronized(this) {
        instance ?: run {
            val database = SynaDatabase.open(context)
            val identity = SynaNetworks.identityManager()
            val profile = RoomProfileRepository(database, identity)
            val locations = RoomLastKnownLocationRepository(database, profile)
            val app = context.applicationContext
            val localLocation = FusedLocationSource(app)
            Repositories(
                profile, RoomContactRepository(database, profile, identity), RoomChatRepository(database, profile),
                locations, localLocation, FriendFinder(profile, locations, localLocation, RotationHeadingSource(app, localLocation)),
            ).also { instance = it }
        }
    }

    private class Repositories(
        val profile: RoomProfileRepository,
        val contacts: RoomContactRepository,
        val chat: RoomChatRepository,
        val locations: RoomLastKnownLocationRepository,
        val localLocation: LocationSource,
        val finder: FriendFinder,
    )
}
