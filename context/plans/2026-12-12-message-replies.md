# Message Replies Plan

Status: implementation on `feat/message-replies`.

## Scope

Add a WhatsApp-style reply action to direct chat. A reply is a normal text message with
an optional reference to an earlier message. The reference must survive app restarts,
travel over the existing chat wire frame, and render as a quote in the chat bubble.

This is a full end-to-end change touching `:core:data`, `:core:network` and `:app`.
It is a transport/data contract change, so Andrew and Rafael should review before merge.

## Product rules

- Long-press a message to choose `Reply` or `Copy`.
- Reply preview sits above the composer with the original author and snippet.
- Sending a reply clears the composer reply state.
- A bubble with a reply shows one compact quote block above its content.
- Tapping the quote scrolls to and briefly highlights the original message.
- If the original is no longer in the local timeline, show `Original message unavailable`.
- Reply to a text message first. Photo and document messages can be reply targets.
- A reply to an attachment is represented by a short kind label (`Photo`, `Voice note`,
  or the file name), not a second image preview.
- No edit/delete threading, no reaction summary, no nested replies.

## Data contract

- Add nullable `reply_to_message_id TEXT` to `messages` in Room schema 10.
- Add `replyToMessageId: UUID? = null` to `Message`.
- Add optional reply id to `ChatRepository.enqueueDirectMessage`.
- Incoming chat persists a validated reply id only when the target belongs to the same
  conversation; cross-chat references are discarded.
- `Outgoing.Chat` and `Incoming.Chat` gain optional `replyTo` ids.
- Wire chat gets an optional short field `rto`, ignored by older versions.
- Unknown/missing `rto` is valid, so old peers remain compatible.

## UI

- `ChatBubble` accepts a resolved reply message and renders a compact quote block.
- Long-press opens a small dark action dialog with the message preview, `Reply`,
  `Copy` when text exists, and `Cancel`.
- `ChatComposer` accepts the current reply target and shows a removable preview above
  the input.
- Tapping the quote calls a scroll/highlight action in `ChatScreen`.
- Keep the existing search highlight and delivery footer behavior.

## Tests

- Wire codec round-trips a reply id and accepts a missing `rto`.
- Repository outgoing reply persists the id; incoming reply persists it; cross-chat
  references are rejected.
- Room migration 9 -> 10 is exported and compiles with Android tests.
- App build, unit tests, lint and AndroidTest Kotlin compilation pass.
- Emulator check: long-press, reply preview, send, quote render, tap-to-scroll.

## Rollout

1. Data model and migration.
2. Wire protocol and chat connection.
3. Repository validation.
4. Chat UI and composer.
5. Tests and emulator verification.
6. PR, CI, merge.

## Follow-up UX and camera

- Swipe a bubble to the right to start a reply; keep the long-press dialog as the second path.
- Move the bubble with the finger while swiping and spring it back if the threshold is not reached.
- Move the reply preview inside the composer surface instead of a separate floating card.
- Keep the rounded input background ending before the send/mic button.
- Keep the text field ending before the attach and camera controls, with the reply close button at the input's top right.
- Add a CameraX photo capture sheet with flash and front/back camera controls.
- Feed captured JPEG bytes through the existing attachment pipeline.

## Verification notes

- Wire codec tests cover a reply id and the backward-compatible missing field.
- ChatRepository instrumentation covers outgoing and incoming reply ids plus an unknown target.
- Emulator mock chat verified long-press actions, reply preview, sent quote block and author.
- Emulator verified swipe-right reply, inline composer preview, camera preview, flash toggle, flip and capture.
- Full app build, unit tests, lint and AndroidTest compilation pass.
- Room schema 10 exported with `messages.reply_to_message_id`.
