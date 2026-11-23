package com.lgtm.core.network.crypto

import androidx.test.ext.junit.runners.AndroidJUnit4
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
    fun qrRoundTripWithKeystoreKey() = runBlocking {
        val manager = KeystoreIdentityManager(store)
        val me = manager.createIdentity(accountId)

        val invite = manager.parseQr(manager.qrPayload(accountId, "Phone test")).getOrThrow()

        assertEquals(me, invite.identity)
    }
}
