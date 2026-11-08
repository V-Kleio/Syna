package com.lgtm.core.model

/**
 * Stable identity of a device/person: the first 16 bytes of SHA-256(identity public key),
 * written as 32 lowercase hex characters.
 *
 * Everything above :core:network addresses friends by PeerId, never by Nearby endpoint IDs,
 * which are random per session.
 */
@JvmInline
value class PeerId(val value: String) : Comparable<PeerId> {

    init {
        require(value.isNotBlank()) { "PeerId must not be blank" }
    }

    val hint: String get() = value.take(HINT_LENGTH)

    override fun compareTo(other: PeerId): Int = value.compareTo(other.value)

    override fun toString(): String = value

    companion object {
        const val HINT_LENGTH = 8
    }
}
