package com.lgtm.core.network.fake

import com.lgtm.core.network.crypto.KeystoreIdentityManager
import com.lgtm.core.network.crypto.SoftwareIdentityKeyStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeIdentityManagerTest {

    @Test
    fun `fake QR codes parse with the real manager`() = runTest {
        val fake = FakeIdentityManager()
        val me = fake.createIdentity("alice")

        val real = KeystoreIdentityManager(SoftwareIdentityKeyStore())
        val invite = real.parseQr(fake.qrPayload("alice", "Alice")).getOrThrow()

        assertEquals(me, invite.identity)
    }
}
