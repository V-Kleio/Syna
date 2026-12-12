package com.lgtm.core.network.protocol

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.protocol.WireCodec.Decoded
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WireCodecTest {

    private val id = "6f1c2b4e-8f0a-4c1d-9b7e-3a2d1c0b9a88"

    private fun decode(json: String) = WireCodec.decode(json.encodeToByteArray())
    private fun roundTrip(message: WireMessage) = WireCodec.decode(WireCodec.encode(message))

    @Test
    fun `every kind round-trips`() {
        for (message in listOf(
            WireMessage.Chat(id, 1_762_650_000_000, "Where are you? 어디야? 🏔️"),
            WireMessage.Location(37.5665, 126.978, 8.5f, 1_762_650_000_000),
            WireMessage.PairRequest("alice", "a".repeat(32), 1_762_650_000_000),
            WireMessage.PairAccept("a".repeat(32)),
            WireMessage.PairDecline("a".repeat(32)),
            WireMessage.Ack(id),
            WireMessage.Ping,
        )) {
            assertEquals(Decoded.Ok(message), roundTrip(message))
        }
    }

    @Test
    fun `JSON uses the short keys from the plan`() {
        val chat = Json.parseToJsonElement(WireCodec.encode(WireMessage.Chat(id, 5, "hi")).decodeToString()).jsonObject
        assertEquals(setOf("k", "id", "t", "text"), chat.keys)
        val loc = Json.parseToJsonElement(WireCodec.encode(WireMessage.Location(1.0, 2.0, 3f, 4)).decodeToString()).jsonObject
        assertEquals(setOf("k", "lat", "lon", "acc", "t"), loc.keys)
        assertEquals("""{"k":"ping"}""", WireCodec.encode(WireMessage.Ping).decodeToString())
    }

    @Test
    fun `parses the examples written in the plan`() {
        assertEquals(Decoded.Ok(WireMessage.Chat(id, 1762650000000, "Where are you?")),
            decode("""{ "k": "chat", "id": "$id", "t": 1762650000000, "text": "Where are you?" }"""))
        assertEquals(Decoded.Ok(WireMessage.Location(37.5665, 126.9780, 8.5f, 1762650000000)),
            decode("""{ "k": "loc",  "lat": 37.5665, "lon": 126.9780, "acc": 8.5, "t": 1762650000000 }"""))
        assertEquals(Decoded.Ok(WireMessage.Ack(id)), decode("""{ "k": "ack",  "id": "$id" }"""))
        assertEquals(Decoded.Ok(WireMessage.Ping), decode("""{ "k": "ping" }"""))
    }

    @Test
    fun `unknown kinds and unknown fields are ignored`() {
        assertEquals(Decoded.UnknownKind("typing"), decode("""{"k":"typing","on":true}"""))
        assertEquals(Decoded.Ok(WireMessage.Ack(id)), decode("""{"k":"ack","id":"$id","read":true}"""))
    }

    @Test
    fun `malformed input never throws`() {
        for (bad in listOf(
            "", "not json", "[]", "42", """"chat"""", "{}",
            """{"k":5}""", """{"k":null}""",
            """{"k":"chat","id":"$id","text":"no time"}""",
            """{"k":"chat","id":"$id","t":"yesterday","text":"x"}""",
            """{"k":"loc","lat":1,"lon":2,"t":3}""",
            """{"k":"ack"}""",
        )) {
            assertEquals(bad, Decoded.Malformed, decode(bad))
        }
        assertEquals(Decoded.Malformed, WireCodec.decode(byteArrayOf(-1, -2, -3)))
    }

    @Test
    fun `values outside the rules are rejected both ways`() {
        val tooLong = WireMessage.Chat(id, 1, "x".repeat(Outgoing.Chat.MAX_CHAT_CHARS + 1))
        val badLat = WireMessage.Location(91.0, 0.0, 1f, 1)
        val badAcc = WireMessage.Location(0.0, 0.0, -1f, 1)
        val blankId = WireMessage.Ack(" ")
        val longId = WireMessage.Ack("x".repeat(WireCodec.MAX_ID_CHARS + 1))
        for (message in listOf(tooLong, badLat, badAcc, blankId, longId)) {
            assertThrows(IllegalArgumentException::class.java) { WireCodec.encode(message) }
        }
        assertEquals(Decoded.Malformed, decode("""{"k":"loc","lat":91,"lon":0,"acc":1,"t":1}"""))
        assertEquals(Decoded.Malformed, decode("""{"k":"chat","id":"","t":1,"text":"x"}"""))
        assertEquals(Decoded.Malformed, decode("""{"k":"chat","id":"$id","t":1,"text":"${"x".repeat(4_001)}"}"""))
    }

    @Test
    fun `attachment chunks round-trip with their bytes`() {
        val data = ByteArray(64) { (it * 7).toByte() }
        val message = WireMessage.Attachment(
            id, "7f1c2b4e-8f0a-4c1d-9b7e-3a2d1c0b9a88", "report.pdf", "application/pdf",
            4_096, "a".repeat(64), 1, 2, data, 1_762_650_000_000,
        )
        val decoded = (roundTrip(message) as Decoded.Ok).message as WireMessage.Attachment
        assertEquals(message.attachmentId, decoded.attachmentId)
        assertEquals(message.messageId, decoded.messageId)
        assertEquals(message.fileName, decoded.fileName)
        assertEquals(message.mimeType, decoded.mimeType)
        assertEquals(message.byteSize, decoded.byteSize)
        assertEquals(message.sha256, decoded.sha256)
        assertEquals(message.index, decoded.index)
        assertEquals(message.count, decoded.count)
        assertEquals(message.sentAt, decoded.sentAt)
        org.junit.Assert.assertArrayEquals(data, decoded.data)
    }

    @Test
    fun `attachment payload uses short keys and survives the public mapping`() {
        val data = "hello".encodeToByteArray()
        val outgoing = Outgoing.Attachment(
            id, "7f1c2b4e-8f0a-4c1d-9b7e-3a2d1c0b9a88", "a.txt", "text/plain",
            data.size.toLong(), "b".repeat(64), 0, 1, data, 5,
        )
        val wire = outgoing.toWire()
        val json = Json.parseToJsonElement(WireCodec.encode(wire).decodeToString()).jsonObject
        assertEquals(setOf("k", "aid", "mid", "name", "mime", "size", "sha", "index", "count", "data", "t"), json.keys)

        val from = PeerId("ba7816bf8f01cfea414140de5dae2223")
        val incoming = (roundTrip(wire) as Decoded.Ok).message.toIncoming(from) as Incoming.Attachment
        assertEquals(outgoing.attachmentId, incoming.attachmentId)
        assertEquals(outgoing.messageId, incoming.messageId)
        org.junit.Assert.assertArrayEquals(data, incoming.data)
    }

    @Test
    fun `invalid attachment fields are rejected`() {
        val base = WireMessage.Attachment(
            id, id, "a.txt", "text/plain", 10, "a".repeat(64), 0, 1,
            "hello".encodeToByteArray(), 5,
        )
        assertThrows(IllegalArgumentException::class.java) { WireCodec.encode(base.copy(attachmentId = " ")) }
        assertThrows(IllegalArgumentException::class.java) { WireCodec.encode(base.copy(fileName = " ")) }
        assertThrows(IllegalArgumentException::class.java) { WireCodec.encode(base.copy(index = 1)) }
        assertThrows(IllegalArgumentException::class.java) { WireCodec.encode(base.copy(count = 0)) }
        assertThrows(IllegalArgumentException::class.java) {
            WireCodec.encode(base.copy(data = ByteArray(Outgoing.Attachment.MAX_CHUNK_BYTES + 1)))
        }
        assertThrows(IllegalArgumentException::class.java) { WireCodec.encode(base.copy(sha256 = "zz")) }
    }

    @Test
    fun `the longest attachment chunk stays below Nearby's payload limit`() {
        val data = ByteArray(Outgoing.Attachment.MAX_CHUNK_BYTES) { 1 }
        val message = WireMessage.Attachment(
            id, id, "a.pdf", "application/pdf", Outgoing.Attachment.MAX_ATTACHMENT_BYTES,
            "a".repeat(64), 0, Outgoing.Attachment.MAX_CHUNKS, data, 5,
        )
        val frame = SecureChannel(ByteArray(32) { 1 }, ByteArray(32) { 2 }).seal(WireCodec.encode(message))
        assertTrue("frame is ${frame.size} bytes", frame.size < 64 * 1024)
    }

    @Test
    fun `attachment receipts round-trip`() {
        for (receipt in listOf(
            WireMessage.AttachmentReceipt(id, id, ok = true),
            WireMessage.AttachmentReceipt(id, id, ok = false, reason = "File integrity check failed"),
        )) {
            assertEquals(Decoded.Ok(receipt), roundTrip(receipt))
        }
        assertEquals(
            setOf("k", "aid", "mid", "ok", "err"),
            Json.parseToJsonElement(
                WireCodec.encode(WireMessage.AttachmentReceipt(id, id, false, "bad")).decodeToString(),
            ).jsonObject.keys,
        )
        assertThrows(IllegalArgumentException::class.java) {
            WireCodec.encode(WireMessage.AttachmentReceipt(" ", id, true))
        }
        assertThrows(IllegalArgumentException::class.java) {
            WireCodec.encode(WireMessage.AttachmentReceipt(id, id, true, "x".repeat(201)))
        }
    }

    @Test
    fun `the longest chat stays far below Nearby's payload limit`() {
        // Worst case for size: control characters, each escaped as \u0001 (6 bytes) in JSON.
        val chat = WireMessage.Chat(id, Long.MAX_VALUE, "\u0001".repeat(Outgoing.Chat.MAX_CHAT_CHARS))
        val frame = SecureChannel(ByteArray(32) { 1 }, ByteArray(32) { 2 }).seal(WireCodec.encode(chat))
        assertTrue("frame is ${frame.size} bytes", frame.size < 32 * 1024)
    }

    @Test
    fun `reply ids round-trip and remain optional`() {
        val replyId = "7f1c2b4e-8f0a-4c1d-9b7e-3a2d1c0b9a88"
        val message = WireMessage.Chat(id, 5, "reply", replyId)
        assertEquals(Decoded.Ok(message), roundTrip(message))

        val encoded = Json.parseToJsonElement(WireCodec.encode(message).decodeToString()).jsonObject
        assertEquals(replyId, encoded["rto"]?.toString()?.trim('"'))

        assertEquals(
            Decoded.Ok(WireMessage.Chat(id, 5, "plain")),
            decode("""{"k":"chat","id":"$id","t":5,"text":"plain"}"""),
        )
    }

    @Test
    fun `maps to and from the public API`() {
        val from = PeerId("ba7816bf8f01cfea414140de5dae2223")
        val chat = Outgoing.Chat(id, "hi", 5)
        val received = (roundTrip(chat.toWire()) as Decoded.Ok).message.toIncoming(from)
        assertEquals(Incoming.Chat(from, id, "hi", 5), received)

        val loc = Outgoing.Location(1.0, 2.0, 3f, 4)
        assertEquals(Incoming.Location(from, 1.0, 2.0, 3f, 4), loc.toWire().toIncoming(from))

        assertNull(WireMessage.Ack(id).toIncoming(from))
        assertNull(WireMessage.Ping.toIncoming(from))
        assertNull(WireMessage.PairRequest("alice", "a".repeat(32), 1).toIncoming(from))
        assertNull(WireMessage.PairAccept("a".repeat(32)).toIncoming(from))
    }
}
