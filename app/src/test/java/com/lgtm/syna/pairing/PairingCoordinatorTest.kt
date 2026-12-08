package com.lgtm.syna.pairing

import com.lgtm.core.data.model.DeviceProfile
import com.lgtm.core.data.model.PairingState
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.syna.FakeContactRepository
import com.lgtm.syna.FakeProfileRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PairingCoordinatorTest {

    @Test
    fun scanKeepsWaitingAfterTheRequestAndAcceptsWhenThePeerAccepts() = runTest {
        val contacts = FakeContactRepository()
        val network = FakeSynaNetwork(backgroundScope).apply { seedDemo() }
        val coordinator = PairingCoordinator(
            profile = FakeProfileRepository(),
            contacts = contacts,
            network = network,
            scope = backgroundScope,
        )
        coordinator.start()

        val friend = coordinator.scan("syna://v1/test").getOrThrow()
        assertTrue(coordinator.state.value is PairingUiState.Waiting)
        assertEquals(true, (coordinator.state.value as PairingUiState.Waiting).requestSent)

        advanceTimeBy(700)
        runCurrent()

        val accepted = coordinator.state.value as PairingUiState.Accepted
        assertEquals(friend.displayName, accepted.contact.friend.displayName)
        assertEquals(PairingState.MUTUAL, contacts.findByFriendId(friend.friendId)?.friend?.pairingState)
    }

    @Test
    fun scanSendsTheLocalDisplayNameToThePeer() = runTest {
        val contacts = FakeContactRepository()
        val network = FakeSynaNetwork(backgroundScope).apply { seedDemo() }
        val coordinator = PairingCoordinator(
            profile = FakeProfileRepository(
                initialSession = AccountSession.Unlocked(DeviceProfile("Riley", createdAtMs = 0L)),
            ),
            contacts = contacts,
            network = network,
            scope = backgroundScope,
        )
        coordinator.start()

        coordinator.scan("syna://v1/test").getOrThrow()

        assertEquals("Riley", network.lastRequestedName)
    }

    @Test
    fun scanIsRejectedBeforeStoringAContactWhenTheRadioIsOff() = runTest {
        val contacts = FakeContactRepository()
        val network = FakeSynaNetwork(backgroundScope)
        val coordinator = PairingCoordinator(
            profile = FakeProfileRepository(),
            contacts = contacts,
            network = network,
            scope = backgroundScope,
            radioReady = { false },
        )
        coordinator.start()

        val result = coordinator.scan("syna://v1/test")

        assertTrue(result.isFailure)
        assertEquals(null, contacts.findByFriendId(
            java.util.UUID.fromString("00000000-0000-4000-8000-000000000000"),
        ))
        assertEquals(0, contacts.observeContacts().first().size)
    }

    @Test
    fun cancelClearsThePendingContactAndShowsCancelled() = runTest {
        val contacts = FakeContactRepository()
        val network = FakeSynaNetwork(backgroundScope).apply { seedDemo() }
        val coordinator = PairingCoordinator(
            profile = FakeProfileRepository(),
            contacts = contacts,
            network = network,
            scope = backgroundScope,
        )
        coordinator.start()

        val friend = coordinator.scan("syna://v1/test").getOrThrow()
        coordinator.cancel()

        assertTrue(coordinator.state.value is PairingUiState.Cancelled)
        assertEquals(null, contacts.findByFriendId(friend.friendId))
    }

    @Test
    fun aWaitingRequestExpiresAndClearsThePendingContact() = runTest {
        val contacts = FakeContactRepository()
        val network = FakeSynaNetwork(backgroundScope)
        val coordinator = PairingCoordinator(
            profile = FakeProfileRepository(),
            contacts = contacts,
            network = network,
            scope = backgroundScope,
        )
        coordinator.start()

        val friend = coordinator.scan("syna://v1/test").getOrThrow()
        assertEquals(false, (coordinator.state.value as PairingUiState.Waiting).requestSent)

        advanceTimeBy(120_001)
        runCurrent()

        assertTrue(coordinator.state.value is PairingUiState.Expired)
        assertEquals(null, contacts.findByFriendId(friend.friendId))
    }
}
