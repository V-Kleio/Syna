package com.lgtm.core.data

import android.content.Context
import com.lgtm.core.data.integration.ChatConnection
import com.lgtm.core.data.local.SynaDatabase
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.LOCAL_ACCOUNT_ID
import com.lgtm.core.data.repository.MessageDeliveryRepository
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.data.repository.RoomChatRepository
import com.lgtm.core.data.repository.RoomContactRepository
import com.lgtm.core.data.repository.RoomProfileRepository
import com.lgtm.core.network.SynaNetworks
import com.lgtm.core.network.api.NetworkSession
import kotlinx.coroutines.sync.Mutex

object SynaProfiles {
    @Volatile
    private var instance: Repositories? = null
    private val connection = Mutex()

    fun repository(context: Context): ProfileRepository = repositories(context).profile

    fun contacts(context: Context): ContactRepository = repositories(context).contacts

    fun chat(context: Context): ChatRepository = repositories(context).chat

    fun deliveries(context: Context): MessageDeliveryRepository = repositories(context).chat

    /** Runs the network and outbox until logout, network stop, or cancellation of the caller. */
    suspend fun runChatConnection(context: Context) {
        check(connection.tryLock()) { "A local chat connection is already active" }
        try {
            val repositories = repositories(context)
            ChatConnection(SynaNetworks.network(context), repositories.profile, repositories.contacts, repositories.chat)
                .run(networkSession(context))
        } finally {
            connection.unlock()
        }
    }

    /** Builds the M1 session from the live Room trust store after local login. */
    suspend fun networkSession(context: Context): NetworkSession {
        val repositories = repositories(context)
        return repositories.profile.whileUnlocked { NetworkSession(LOCAL_ACCOUNT_ID, repositories.contacts) }
    }

    private fun repositories(context: Context): Repositories = instance ?: synchronized(this) {
        instance ?: run {
            val database = SynaDatabase.open(context)
            val identity = SynaNetworks.identityManager()
            val profile = RoomProfileRepository(database, identity)
            Repositories(profile, RoomContactRepository(database, profile, identity), RoomChatRepository(database, profile))
                .also { instance = it }
        }
    }

    private class Repositories(
        val profile: RoomProfileRepository,
        val contacts: RoomContactRepository,
        val chat: RoomChatRepository,
    )
}
