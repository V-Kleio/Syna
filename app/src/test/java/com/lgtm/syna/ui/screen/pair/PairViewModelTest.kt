package com.lgtm.syna.ui.screen.pair

import com.lgtm.core.data.model.Friend
import com.lgtm.syna.FakeContactRepository
import com.lgtm.syna.FakeProfileRepository
import com.lgtm.core.network.fake.FakeSynaNetwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PairViewModelTest {

    private val profile = FakeProfileRepository()
    private val contacts = FakeContactRepository()
    private val network = FakeSynaNetwork(CoroutineScope(SupervisorJob()))
    private val eventScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Test
    fun myPayloadComesFromTheUnlockedProfile() = runBlocking {
        val vm = PairViewModel(profile, contacts, network, eventScope)

        assertEquals("syna://v1/test", vm.myPayload())
    }

    @Test
    fun addFriendTrimsThePayloadAndReturnsTheSavedFriend() = runBlocking {
        val saved = Friend(
            friendId = UUID.randomUUID(),
            displayName = "Mina",
            addedAtMs = 0L,
        )
        contacts.friendToReturn = saved
        val vm = PairViewModel(profile, contacts, network, eventScope)

        val result = vm.addFriend("  syna://v1/friend  \n")

        assertTrue(result.isSuccess)
        assertEquals(saved, result.getOrThrow())
        assertEquals("syna://v1/friend", contacts.addedFromQr)
    }

    @Test
    fun addFriendReturnsTheRepositoryFailure() = runBlocking {
        contacts.addFailure = IllegalArgumentException("You cannot add your own invitation")
        val vm = PairViewModel(profile, contacts, network, eventScope)

        val result = vm.addFriend("syna://v1/self")

        assertTrue(result.isFailure)
        assertEquals(
            "You cannot add your own invitation",
            result.exceptionOrNull()?.message,
        )
    }
}
