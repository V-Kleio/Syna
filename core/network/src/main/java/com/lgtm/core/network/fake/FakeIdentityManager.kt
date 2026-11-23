package com.lgtm.core.network.fake

import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.crypto.KeystoreIdentityManager
import com.lgtm.core.network.crypto.SoftwareIdentityKeyStore

/**
 * IdentityManager for previews and tests: the real logic, real P-256 keys and the real v1 QR format,
 * but the keys live in memory instead of the Android Keystore. A code made here parses with the real
 * KeystoreIdentityManager and vice versa. Same rules as the real one: one identity per accountId.
 */
class FakeIdentityManager : IdentityManager by KeystoreIdentityManager(SoftwareIdentityKeyStore())
