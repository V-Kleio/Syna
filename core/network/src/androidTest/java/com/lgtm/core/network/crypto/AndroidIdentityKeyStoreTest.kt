package com.lgtm.core.network.crypto

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.fake.FakeTrustStore
import com.lgtm.core.network.protocol.HandshakeStep
import com.lgtm.core.network.protocol.InitiatorHandshake
import com.lgtm.core.network.protocol.ResponderHandshake
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Layer 2 (plan 10.2): the real Android Keystore on one phone.
 * Run: ./gradlew :core:network:connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class AndroidIdentityKeyStoreTest {

    private val accountId = "test_${UUID.randomUUID()}"
    private val store = AndroidIdentityKeyStore()

    @After
    fun cleanUp() = store.delete(accountId)

    @Test
    fun createsP256KeyAndDeletesIt() {
        assertFalse(store.has(accountId))

        val publicKey = store.create(accountId)

        assertEquals(P256.ENCODED_LENGTH, publicKey.size)
        P256.decodePublicKey(publicKey)                      // valid point on P-256
        assertTrue(store.has(accountId))
        assertTrue(publicKey.contentEquals(store.publicKey(accountId)))

        store.delete(accountId)
        assertFalse(store.has(accountId))
        assertNull(store.publicKey(accountId))
    }

    @Test
    fun keystoreSignatureVerifiesWithThePublicKey() {
        val publicKey = P256.decodePublicKey(store.create(accountId))
        val data = "syna-v1-R test".encodeToByteArray()

        val signature = store.sign(accountId, data)

        assertTrue(P256.verify(publicKey, data, signature))
        assertFalse(P256.verify(publicKey, data + 1, signature))
    }

    /** Plan 10.2 asks for signing while the screen is locked: run this test once with the phone locked. */
    @Test
    fun handshakeWithKeystoreKeyOnOneSide() = runBlocking {
        store.create(accountId)
        val alice = StoreSigner(store, accountId)
        val bobStore = SoftwareIdentityKeyStore().also { it.create("bob") }
        val bob = StoreSigner(bobStore, "bob")
        fun identity(signer: IdentitySigner) = PublicIdentity(peerIdFor(signer.publicKey), signer.publicKey)

        val i = InitiatorHandshake(alice, FakeTrustStore(identity(bob)))
        val r = ResponderHandshake(bob, FakeTrustStore(identity(alice)))
        val hs2 = (r.onFrame(i.start()) as HandshakeStep.Send).bytes
        val hs3 = (i.onFrame(hs2) as HandshakeStep.Secured).bytes!!

        assertTrue(r.onFrame(hs3) is HandshakeStep.Secured)
    }

    @Test
    fun qrRoundTripWithKeystoreKey() = runBlocking {
        val manager = KeystoreIdentityManager(store)
        val me = manager.createIdentity(accountId)

        val invite = manager.parseQr(manager.qrPayload(accountId, "Phone test")).getOrThrow()

        assertEquals(me, invite.identity)
    }
}
