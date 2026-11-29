package com.lgtm.core.data

import android.content.Context
import com.lgtm.core.data.local.SynaDatabase
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.LOCAL_ACCOUNT_ID
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.data.repository.RoomContactRepository
import com.lgtm.core.data.repository.RoomProfileRepository
import com.lgtm.core.network.SynaNetworks
import com.lgtm.core.network.api.NetworkSession

object SynaProfiles {
    @Volatile
    private var instance: Repositories? = null

    fun repository(context: Context): ProfileRepository = repositories(context).profile

    fun contacts(context: Context): ContactRepository = repositories(context).contacts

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
            Repositories(profile, RoomContactRepository(database, profile, identity)).also { instance = it }
        }
    }

    private class Repositories(val profile: RoomProfileRepository, val contacts: RoomContactRepository)
}
