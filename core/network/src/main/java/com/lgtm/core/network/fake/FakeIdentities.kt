package com.lgtm.core.network.fake

import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.crypto.peerIdFor
import com.lgtm.core.network.crypto.sha256

/**
 * A deterministic identity for scripted fake friends, so previews look the same every time.
 * The "key" is 32 bytes derived from [seed], not a real P-256 key: never feed it to parseQr.
 */
internal fun fakeIdentity(seed: String): PublicIdentity {
    val key = sha256("syna-fake-key:$seed".encodeToByteArray())
    return PublicIdentity(peerIdFor(key), key)
}
