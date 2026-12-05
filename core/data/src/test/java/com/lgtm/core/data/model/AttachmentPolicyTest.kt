package com.lgtm.core.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class AttachmentPolicyTest {
    @Test
    fun acceptsSupportedTypesWithinTheirLimits() {
        AttachmentPolicy.requireValid("photo.jpg", "image/jpeg", jpeg(16))
        AttachmentPolicy.requireValid("note.txt", "text/plain", "hello".encodeToByteArray())
        AttachmentPolicy.requireValid("doc.pdf", "application/pdf", "%PDF-1.7\n".encodeToByteArray())
    }

    @Test
    fun rejectsOversizedPhotos() {
        val bytes = jpeg(AttachmentPolicy.PHOTO_LIMIT.toInt() + 1)
        assertThrows(IllegalArgumentException::class.java) {
            AttachmentPolicy.requireValid("photo.jpg", "image/jpeg", bytes)
        }
    }

    @Test
    fun rejectsContentThatDoesNotMatchTheMimeType() {
        assertThrows(IllegalArgumentException::class.java) {
            AttachmentPolicy.requireValid("fake.jpg", "image/jpeg", "not a jpeg".encodeToByteArray())
        }
        assertThrows(IllegalArgumentException::class.java) {
            AttachmentPolicy.requireValid("fake.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "not a zip".encodeToByteArray())
        }
    }

    @Test
    fun rejectsExecutablesAndUnknownTypes() {
        assertThrows(IllegalArgumentException::class.java) {
            AttachmentPolicy.requireValid("run.exe", "application/x-msdownload", byteArrayOf(0x4D, 0x5A))
        }
    }

    @Test
    fun chunkCountAndProgressAreDerivedFromRealBytes() {
        assertEquals(0, AttachmentPolicy.chunkCount(0))
        assertEquals(1, AttachmentPolicy.chunkCount(1))
        assertEquals(2, AttachmentPolicy.chunkCount(AttachmentPolicy.CHUNK_BYTES + 1L))
        val attachment = Attachment(
            UUID.randomUUID(), UUID.randomUUID(), "a.txt", "text/plain", 100, "0".repeat(64),
            AttachmentKind.DOCUMENT, AttachmentStatus.PENDING, 1, AttachmentPolicy.CHUNK_BYTES, 40,
        )
        assertEquals(0.4f, attachment.progress, 0.0001f)
        assertFalse(attachment.progress > 1f)
    }

    @Test
    fun hashesAreStableAndHex() {
        val hash = AttachmentPolicy.sha256("abc".encodeToByteArray())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash)
        assertTrue(hash.matches(Regex("[0-9a-f]{64}")))
    }

    @Test
    fun everyHashStaysAt64CharactersForHighBytes() {
        val hash = AttachmentPolicy.sha256(ByteArray(256) { it.toByte() })
        assertEquals(64, hash.length)
        assertTrue(hash.matches(Regex("[0-9a-f]{64}")))
    }

    private fun jpeg(size: Int): ByteArray = ByteArray(size) { index ->
        when (index) {
            0 -> 0xFF.toByte()
            1 -> 0xD8.toByte()
            2 -> 0xFF.toByte()
            else -> 0
        }
    }
}
