# Syna follow-up polish plan

Status: proposal only. No code changes yet.

This plan covers the 14 items in the order they were listed, but it groups them by dependency so we do not build UI around behavior that the core layer does not support.

## Rules for this pass

- One concern per commit, English conventional commits.
- UI-only work stays in `:app`. Anything that changes persistence, transport or trust is a separate `:core:*` change and must be reviewed by Andrew or Rafael before merge.
- No fake capability. If mutual pairing, location messages or voice recording need a real protocol or permission, we add it; we do not simulate success.
- Build, unit tests, lint and the relevant repository/instrumentation tests must stay green.
- Device-only behavior (bearing, microphone, Nearby) must be marked as unverified until tested on a phone.

## Recommended phase order

1. **Phase 0, low-risk UI and copy:** items 1, 5, 6, 7, 10, 11, 14.
2. **Phase 1, chat correctness:** items 12, 13, 9.
3. **Phase 2, voice notes:** item 3.
4. **Phase 3, bearing and sensors:** item 4.
5. **Phase 4, pairing and location defaults:** items 2 and 8.

Items 9 and 2 are the two that are not just polish. Item 9 needs a real location-event model, and item 2 needs a reciprocal trust decision. They should be approved separately.

---

## 1. Swipable QR

**Current behavior**

`PairScreen` uses one scrollable column and a bottom `PairModeSwitch` with `Show QR` and `Scan QR`. `PairingPanel` branches on `PairMode`; the camera and show card are not pages.

**Proposed change**

- Replace the single content area with a two-page `HorizontalPager`:
  - page 0: `SHOW`
  - page 1: `SCAN`
- Keep the bottom segmented chip as the page indicator and state control. Tapping it scrolls the pager; swiping updates the chip.
- Keep the camera preview's own vertical layout scrollable, but do not put a vertical scroll container around the pager.
- On the full-screen `PairScreen` only. The onboarding `Dialog` stays button-driven because a swipe inside a dialog is easy to trigger by accident.
- When a scan succeeds, stay on the scan page and show the existing add result; do not jump back to Show.
- `Enter code instead` remains inside the scan page and swaps the scanner for the paste form.

**Files:** `PairScreen.kt`, possibly `PairingPanel.kt` only if the pager needs to own the mode content.

**Acceptance:** swipe left/right changes Show and Scan, the bottom chip follows, QR remains scannable, camera preview does not steal horizontal swipes, and the page state survives configuration changes with `rememberSaveable`.

**Decision:** confirmed. Swipe between the Show and Scan pages, not a QR carousel.

---

## 2. Multistep registration so there is no unmutual connection

**Current behavior**

Registration is already two screens: identity, then pair. But `ContactRepository.addFromQr()` stores a contact locally as soon as one person scans the other person's invite. The other phone does not know yet. `SecureSynaNetwork` later reports `PeerState.NOT_MUTUAL` when the other side does not trust us. There is no pair-request/pair-accept wire message.

**Important constraint**

Adding more onboarding screens does not make the connection mutual. Only a reciprocal trust exchange or a network-level pair handshake can do that. The current UI can honestly show `NOT_MUTUAL`, but it cannot prevent a one-sided local contact without a core/network change.

**Decision for this pass**

- Keep `Skip for now`. A user who wants to look around before adding a friend is not forced into a pairing flow.
- Remove the implication that a one-sided scan is a finished connection. After A scans B, A stores B as `PENDING`/`Connecting`, not `Connected`, until the two phones actually complete a mutual exchange.
- Keep the current `PeerState.NOT_MUTUAL` as an honest fallback, but do not use "Added" as the final success message for a one-sided scan.

**What a pair request/accept protocol would mean**

1. A scans B's QR and stores B as pending. A's QR proves B's public key; A's signed request proves A's key.
2. A opens a temporary pairing session to B. B does not trust A yet, so this requires a pairing-mode transport path that accepts an unknown endpoint. The request carries A's public key, a nonce and an expiry.
3. B sees "A wants to pair" and accepts. B stores A and returns a signed accept containing the same nonce. A verifies it and marks both sides mutual.
4. If B never accepts, A remains pending. No messages or location are treated as connected.
5. Security: the QR binds the peer key, the request/accept are signed, the nonce prevents replay, and the request expires.

This is the correct long-term design, but it is a `:core:network` change because the current transport only dials endpoints that are already in the trust store.

**Lower-risk alternative, not selected now**

Reciprocal QR remains a fallback if the network work is too large for this pass: A shows a QR, B scans it, B shows a return QR, A scans it. It avoids opening the transport to unknown devices, but costs two scans and a small pairing-token store.

**Decision: full pair request/accept protocol.**

This is the selected path. It needs a real pairing state machine, not just more onboarding screens:

- `PENDING_OUT`: A has scanned B and is waiting for B.
- `PENDING_IN`: B has received A's request and can accept or decline.
- `MUTUAL`: both signatures and the token have been verified.
- A contact is not shown as connected until `MUTUAL`.
- `Skip for now` remains. It leaves no contact and no pending request.

Implementation requirements:

- A signed `PairRequest` containing A's public key, B's peer ID, a nonce, a short expiry, and a display name.
- A signed `PairAccept` containing the same nonce.
- A temporary pairing transport path that allows an unknown endpoint to complete enough of the handshake to deliver a request, without granting message or location access.
- A `pairing` table and contact `pairing_state`; schema 7.
- Rate limit requests per endpoint, expire stale requests, and allow decline.
- B must see A's callsign and explicitly accept. Auto-accept is not allowed for an unknown peer.
- A pending request may need a retry when B is not nearby. The UI must say "Waiting for B" rather than spin forever.
- Once accepted, both sides add each other to the trust store and return to normal secure handshake.

**Files:** `OnboardingScreen.kt`, `PairDevicesScreen.kt`, `ProfileRepository.kt`, `ContactRepository.kt`, `FriendEntity`/schema, `core/network` protocol, trust store, `PairingPanel`, tests. This is a core/network project, not a UI-only task.

---

## 3. Voice note not working

**Current behavior**

The send button swaps to a microphone icon when the text is empty. It is not clickable in that state and its semantics say "Voice message unavailable". There is no `RECORD_AUDIO` permission and no recorder. Audio attachments exist only through the file picker.

**Proposed change**

- Add `RECORD_AUDIO` to `:app` manifest and request it only when the user starts a voice note.
- Use `MediaRecorder` with AAC in MPEG-4. Output `.m4a`/`audio/mp4`, which already passes `AttachmentPolicy` magic-byte validation and the 20 MB audio limit.
- Composer interaction:
  - the button shows a microphone only when the text field is empty;
  - press and hold the microphone to record, release to stop and send;
  - slide or tap a visible cancel action to discard;
  - when the text field has any text, the same button becomes the normal Send button.
- Recording state shows elapsed time, a stop/cancel affordance, and a real failure if the recorder cannot start.
- Cap at 60 seconds or 20 MB, whichever comes first.
- On stop, read the file into bytes and call `AttachmentRepository.enqueueAttachment(friendId, "voice-....m4a", "audio/mp4", bytes)`. Do not create a second transport path.
- Incoming and outgoing audio bubbles get an inline play/pause control and a real duration/progress. Do not draw a fake waveform from random bars; either use MediaPlayer progress or omit the waveform.
- Keep the paperclip for picked files and the mic for recorded voice; do not overload one button.

**Files:** `ChatScreen.kt`, `ChatBubble.kt`, `ChatViewModel.kt`, `AndroidManifest.xml`, possibly `AttachmentPolicy` tests.

**Acceptance:** permission denial leaves a clear state; recording can be cancelled without sending; audio sends through the existing chunk transport; a received voice note plays inline; 20 MB and duration limits are enforced.

**Decision needed:** tap-to-record or press-and-hold? I recommend tap-to-record with an explicit timer and cancel button for reliability.

---

## 4. Bearing not working

**Current behavior**

`FriendDirections.calculate()` returns `bearingDeg = null` when either fix has accuracy worse than 50 m, or when the two accuracy circles overlap. `MapTrackMode` then treats `arrowRotationDeg == null` as no fix. `arrowRotationDeg` also requires a compass heading, so a phone without a rotation-vector sensor or held upright shows "Waiting for a live location fix" even when distance and absolute bearing exist. `YouPin` falls back to a hardcoded 42 degrees when heading is 0.

**Plan**

1. Add a small diagnostic readout in track mode or the debug gallery: local accuracy, peer accuracy, distance, bearing, heading availability, and why the arrow is null.
2. Separate three states:
   - no usable fix,
   - usable absolute bearing but no heading,
   - usable relative arrow.
3. When heading is unavailable, still show the absolute bearing and render a north-up compass/glow; only the relative arrow should be hidden.
4. Keep the overlap rule for the arrow, but show a "Too close to resolve direction" state instead of "Waiting for a live location fix".
5. Remove the fake 42 degree map fallback. If heading is absent, draw the map marker without a direction or use a neutral dot.
6. Optional fallback: add `courseDeg` from Android `Location.bearing` to `GeoFix` and use it when the rotation sensor is unavailable. This touches `:core:model`, `:core:sensors` and the location transport payload, so it needs a separate review.

**GPS course offline feasibility**

Yes, GPS course works offline. `Location.bearing` comes from the GNSS chip, not the internet, and Fused Location Provider exposes it when the device has a usable fix. It is the direction of travel, not the direction the phone is facing.

- It is usable while walking or driving above a small speed threshold.
- It is unavailable or stale when standing still, indoors, or without sky view.
- When it is unavailable, the UI must fall back to absolute bearing or a neutral marker, not a guessed direction.
- Do not use GPS course to claim "you are facing north"; it only means "you are moving north."

Implementation: add `courseDeg: Float?` and possibly `speedMps` to `GeoFix`, populate them in `FusedLocationSource`, and expose a `HeadingSource` fallback that prefers the rotation vector and uses course only when the device is moving. Keep the absolute bearing visible in track mode regardless.

**Status:** implemented on `feat/gps-course-fallback`. `GeoFix` carries course and speed, `FusedLocationSource` fills them, `RotationHeadingSource` falls back to course when there is no rotation-vector sensor, and the map pin is neutral instead of using a fake 42° heading. Unit tests cover moving, stationary, missing and negative course values.

**Acceptance:** with a known distance and no compass, track shows distance and absolute bearing; with a fresh compass, the arrow points correctly; close/coarse fixes explain the limitation; unit tests cover each branch; phone test is still required for true heading.

**Decision needed:** do we add GPS course as a fallback, or only fix the existing UI states?

---

## 5. Attachment and tracking UI

### Attachment row

**Current behavior:** `AttachmentRow` uses `SynaHairlineSoft.copy(alpha = 0.45f)` as its background. That is a light translucent overlay inside a dark bubble, which is why it reads as a light card that does not belong.

**Proposed change**

- Use dark, layered surfaces instead of a white alpha wash:
  - incoming bubble: `SynaSurfaceHigh` or `SynaSurface`
  - outgoing bubble: a slightly lighter `SynaBubbleMine` variant or `SynaSurface`
  - file icon tile: `SynaSurface`/`SynaSurfaceHighest` with teal glyph
- Keep a subtle 1 dp hairline only on the incoming file card if needed for separation; no large light fill.
- Keep the file name, one caption line (`Photo · 2.1 MB · delivered`), progress bar and chevron.
- For multiple files, keep 4-6 dp spacing and do not nest the file rows in another card.

**Files:** `ChatBubble.kt`, theme tokens if a new bubble variant is needed.

### Tracking screen

**Current behavior**

- `TrackHeader` has a Chat icon, and `TrackActions` repeats Chat + Ping.
- The header shows `Tracking · P2P`, while the page also says the same thing through the status and readouts.
- `Back to map` is a text action below the main actions even though the header already has a back arrow.
- The compass, guidance, readouts, last-fix text, ping status and two action rows are stacked with little hierarchy.

**Proposed layout**

1. Header: back arrow, name, connection state. No duplicate Chat action in the header.
2. Hero: compass/glow.
3. One guidance line: "Face northeast" or "Too close to resolve direction" or "Waiting for a live fix".
4. Two readouts: Distance and Bearing/Absolute direction.
5. One action row: `Chat` (primary) and `Ping` (secondary).
6. Last-fix text only when the peer is lost or the fix is stale.
7. Remove `Back to map` text; the header back arrow is the navigation.
8. Keep 96 dp bottom clearance for the nav pill.

**Acceptance:** one Chat affordance, one back affordance, one primary CTA, no duplicated status sentence, and the screen still fits on a 360 dp-wide phone with large text.

---

## 6. Person modal overlapping the map navbar

**Current behavior**

`SelectedPeerDrawer` uses `bottom = 84.dp`. The floating nav pill is 60 dp tall, has 12 dp bottom margin and additionally uses `navigationBarsPadding()`. On a 3-button navigation device the pill top is roughly 96-120 dp above the screen bottom, so the drawer overlaps it.

**Proposed change**

- Put the drawer above the actual nav inset:
  `navigationBarsPadding().padding(bottom = 84.dp)`, or a computed `bottom = 84.dp + navigationBarsInset`.
- Keep the recenter button at its current 200 dp when the drawer is open, then verify it still clears both the drawer and the nav pill.
- Add a small `WindowInsets.navigationBars` readout in the debug gallery, or test on both gesture and 3-button navigation.

**Acceptance:** drawer bottom edge is above the nav pill on both navigation modes; no content is hidden by the gesture bar.

---

## 7. Offline-map status should be an icon, not a chip

**Current behavior**

`OfflineMapChip` is a separate top-right chip with an amber dot and the label `Offline · cached areas`. `NearbyChip` is top-left. They read as two competing filter chips, and on a narrow screen they can collide.

**Proposed change**

- Remove the standalone `OfflineMapChip` label from the map overlay.
- Replace it with a compact 40-44 dp icon button at the top-right:
  - use a new `SynaGlyphKind.Offline` (cloud/wifi with a slash) or `SynaGlyphKind.Info` plus an amber status dot;
  - content description: `Offline map, cached areas only`;
  - only visible when the validated network is offline.
- Tapping the icon opens the existing explanation dialog:
  `Only areas you have already viewed are cached on this device. Syna does not pre-download map packs.`
- Keep the nearby/empty/pairing indicator on the left. The offline icon is a separate quiet control, not a filter chip.
- Do not show a text label on the map unless the user opens the dialog.

**Acceptance:** no second filter-like chip on the map; one offline icon appears on disconnect; tapping it opens the dialog; it disappears on reconnect; the top-left nearby chip keeps its current behavior.

---

## 8. Sharing location automatic on

**Current behavior**

`DeviceProfile.locationSharingEnabled` defaults to `false`; `LocationSharing` only starts when the unlocked profile has it enabled and the network is running. Registration inserts the entity default, so every new account starts opted out.

**Proposed change**

- For **new accounts only**, insert `locationSharingEnabled = true` at registration. Do not change the Room column default, so no migration is needed and existing profiles keep their choice.
- Add one explicit onboarding explanation before pairing: "While Syna is open, your secured friends can see your location. You can turn this off in Settings." Do not make it a hidden default.
- Keep the Settings toggle and the foreground-service notification unchanged.
- Add an onboarding checkbox or a permission step only if you want informed opt-in. If the product decision is "on by default", the explanation still needs to be visible.
- Do not auto-enable it for existing accounts unless you explicitly want a data-migration change that flips every saved profile.

**Acceptance:** a newly registered account shares after unlock and radio start; toggling it off stops broadcasts; existing accounts remain unchanged; no location is sent without `SECURED` peers.

**Decision:** new accounts only. Existing profiles keep their current choice; no bulk migration.

---

## 9. Location belongs on the map, not fixed at the top of chat

**Current behavior**

`ChatScreen` inserts `WaypointCard` as the first `LazyColumn` item before all messages. It is driven by the friend's latest known fix, not by a chat event. It floats above the conversation and is not ordered by timestamp.

`ChatViewModel.broadcastLocation()` also sends a one-shot location through the same automatic-sharing API. That overlaps with `LocationSharing`, which already broadcasts while the setting is on.

**Recommended decision: map-only location**

- Remove `Broadcast Location` from the chat composer.
- Remove the `WaypointCard` insertion and `ChatViewModel.broadcastLocation()`.
- Keep automatic location sharing as the single source of live location, covering the map, track mode and peer drawer.
- On the map, show the friend's last known location with its age. If their sharing is off, show `Location sharing off` or a stale `Last seen` label instead of implying a live fix.
- Do not add a location event table for now. This avoids schema 7 and removes the confusion between a live setting and a one-shot chat pin.

**Why this is cleaner**

If location sharing is off, a chat button that still sends a location contradicts the setting. If sharing is on, automatic updates already keep the map current; a manual broadcast in chat is duplicate behavior. Map-only makes the privacy model easy to understand: the sharing setting controls location, and the map is where location lives.

**Optional future feature, not this pass**

If you later want a one-shot "send this pin to this friend" separate from live sharing, it needs:
- a separate explicit action and permission language;
- a `LocationEvent` message with its own timestamp;
- a wire flag so automatic updates do not create chat rows;
- schema 7 and Andrew's review.

**Files:** `ChatScreen.kt`, `ChatViewModel.kt`, `WaypointCard.kt` (remove call site, keep file if reused), `MapScreen.kt` for stale/off labels, tests.

**Acceptance:** no location card at the top of chat; no location action in the chat composer; map and track update only while sharing is on; a friend with sharing off is shown as stale/off, not live.

---

## 10. Change the `Nearby` status to `Connecting`

**Current behavior**

`PeerState.DISCOVERED` is displayed as `Nearby` in several places: `Format.peerState`, `MapScreen.stateLabel`, the chat filter label, and indirectly in presence/color mappings.

**Proposed change**

- Add one shared mapping function for user-facing `PeerState` labels. `DISCOVERED -> "Connecting"`, `CONNECTING -> "Connecting"`? No, keep `CONNECTING -> "Connecting"` and `DISCOVERED -> "Connecting"` may collapse two states. Better:
  - `DISCOVERED -> "Connecting"` (transport found, handshake not complete)
  - `CONNECTING -> "Connecting"` (handshake in progress)
  - use the same label deliberately; the two internal states differ but the user does not need to know.
- If we want to preserve the distinction, use `DISCOVERED -> "Found"` and `CONNECTING -> "Connecting"`; but the user explicitly asked for Connecting, so use `Connecting`.
- Rename the Chat filter `NEARBY` to `CONNECTING` and update its label and dot color (amber).
- Keep the map chip `Nearby · N` if it means proximity, or change it to `Nearby · N` only for the count; do not use it as a peer-state label.
- Update debug fixtures and previews.

**Acceptance:** no visible peer state says `Nearby` where it means a connection state; grep for `DISCOVERED`/`Nearby` in user-facing strings; tests cover `Format.peerState`.

---

## 11. Multiline chat input and a separated attachment control

**Current behavior**

`ChatComposer` is one 48 dp pill containing:
- a three-dot overflow button that opens Send a file / Broadcast Location,
- a `BasicTextField` with `singleLine = true`,
- a send button.

The text field has no border of its own; the attachment action is hidden behind a generic overflow menu.

**Proposed layout**

- One horizontal composer row with three clear zones:
  1. `Attach` button (paperclip), 44-48 dp, separate rounded surface.
  2. Text field, its own 1 dp `SynaHairlineSoft` border and 14-16 dp radius, `SynaSurface`, minimum 48 dp, `maxLines = 5`, vertical scroll after five lines.
  3. `Send` / `Mic` button, 44-48 dp, separate.
- Move `Broadcast Location` out of the paperclip menu into the thread overflow menu or a separate location action. Do not hide the file action behind the same menu if the user wants a clear attach icon.
- `KeyboardOptions(imeAction = ImeAction.Default)` and allow Enter to create a newline; the send button is the submit action. If the user presses the IME send action, submit only when `imeAction == Send`; for a multiline field, default to newline.
- Keep `imePadding()` on the chat root and let the field grow.
- Clear the draft after send; preserve it on rotation.

**Files:** `ChatScreen.kt` composer section, maybe a small `ChatComposer.kt` if it grows.

**Acceptance:** five-line text does not get clipped, the field has a visible border, paperclip and send are independent targets, keyboard send inserts a newline, and the composer stays above the keyboard.

---

## 12. Inconsistent chat ordering

**What local receipt time means**

`MessageEntity` has two different timestamps:

- `created_at_ms` is written by the phone that stores the row. For an incoming message, it is the moment this phone received it. For an outgoing message, it is the moment this phone created it.
- `sent_at_ms` is the sender's clock, sent inside the message.

The two can differ. If A's clock is five minutes fast, an incoming message can be stamped 12:00 while B receives it at 11:56. Sorting by `sent_at_ms` would make B's chat jump backward or reorder against local replies.

**Recommended contract:** use `created_at_ms` for ordering and for the visible message time. It is stable, monotonic relative to this device, and matches what the user experienced. Keep `sent_at_ms` as payload metadata for future diagnostics; do not use it as the primary sort key. If a "sent at" label is needed later, show it only when it differs by a small, understood amount.

**Current behavior**

- `ChatDao.observeLatest()` selects the latest message per conversation but has no `ORDER BY`, so the returned map/list order is not guaranteed.
- `observeTimeline()` orders by `created_at_ms` and `message_id`.
- The bubble time label currently uses `sentAtMs` when it is greater than zero, otherwise `createdAtMs`.

**Proposed change**

- Use `created_at_ms` for both ordering and the visible message time, following the contract above.
- Add `ORDER BY m.created_at_ms DESC, m.message_id DESC` to `observeLatest()`.
- Keep `observeTimeline()` ordered by `created_at_ms, message_id`.
- Change `ChatScreen`'s time label to `message.createdAtMs` so the label matches the sort key. Keep `sentAtMs` in the model for future use.
- Add an instrumentation test with messages inserted out of order and with equal timestamps.

**Acceptance:** chat rows are newest-first, timelines are oldest-first, and the time label matches the sort key.

**Decision:** local receipt time, confirmed.

## 13. Search inside an individual chat

**Current behavior**

Global search exists in `SearchScreen` and `ChatRepository.searchMessages()`, but `ChatScreen` has no search control.

**Proposed change**

- Add a search icon to `ChatHeader` and an inline search bar below the header when active.
- Add `ChatRepository.searchInChat(friendId, query, offset, pageSize)` and a DAO query scoped to one conversation, with the same `LIKE` escaping as global search.
- Show the same `1 / N` stepper and up/down arrows as global search, but only for that chat.
- Tapping a hit scrolls the timeline to the message and highlights it for about 1.8 seconds. Tapping close restores the full timeline at the same scroll position.
- Keep the existing global search unchanged.
- Empty query shows nothing; no match shows a small inline empty state.
- Use the same `ChatSearchViewModel` for both screens if that can be shared without coupling; otherwise a small `ChatSearchState` inside `ChatViewModel`.

**Files:** `ChatDao.kt`, `ChatRepository.kt`, `RoomChatRepository.kt`, `ChatViewModel.kt`, `ChatScreen.kt`, tests.

**Acceptance:** search only finds messages in the open thread; every match is reachable; scroll/highlight does not lose the draft; results are stable while new messages arrive.

---

## 14. Remove mesh and rotate node key (for now)

**Current behavior**

`ChatHeader` overflow contains two disabled rows:
- `Mesh Channel`
- `Rotate Node Key`

There are also user-facing uses of "mesh" in empty states and onboarding copy. `SynaMeshLine` is an internal color token used by map pins, not a user-facing label.

**Proposed change**

- Delete `Mesh Channel` and `Rotate Node Key` menu rows and their imports.
- Replace user-facing "mesh" copy with:
  - "Syna network"
  - "nearby"
  - "peer-to-peer"
  - "on this device"
- Keep internal names such as `SynaMeshLine` for now; they are not visible. Rename them only if the team wants a broader terminology cleanup.
- Update `README.md` if it uses mesh language.
- Do not add a disabled key-rotation affordance until the key rotation protocol exists.

**Acceptance:** no user-facing "mesh" or "rotate node key" string remains; the overflow menu contains only actions that work; debug/preview copy is updated where it is visible.

---

## Decisions confirmed

- **Swipe QR:** Show/Scan pages.
- **Skip for now:** keep it in first onboarding. A skipped pairing leaves no contact and does not pretend to be connected.
- **Mutual pairing:** full pair request/accept protocol, with `PENDING_OUT`, `PENDING_IN` and `MUTUAL`.
- **Automatic location sharing:** new accounts only.
- **Chat ordering:** local receipt time (`created_at_ms`).
- **Voice note:** press and hold to record; button becomes Send when the field has text.
- **Offline map:** compact offline/info icon that opens the explanation dialog; no text chip.
- **Location broadcast:** map-only for now. Remove the chat broadcast and the fixed top card.
- **Bearing fallback:** GPS course is implemented as the no-compass fallback, with a movement threshold and LOW accuracy. Absolute bearing remains visible when no heading is available.

## Suggested commit split

1. `feat(pairing): swipe between show and scan`
2. `feat(profile): add mutual pair request and accept`
3. `feat(chat): record and play voice notes`
4. `fix(track): separate bearing from compass heading`
5. `fix(chat): use dark attachment cards`
6. `refactor(track): remove duplicate actions`
7. `fix(map): clear the nav pill in the peer drawer`
8. `fix(map): replace the offline chip with a status icon`
9. `feat(profile): default new accounts to location sharing`
10. `refactor(chat): keep location on the map only`
11. `fix(chat): sort chats and timelines consistently`
12. `feat(chat): search inside one conversation`
13. `fix(chat): separate the attachment and composer controls`
14. `chore(copy): remove mesh and node-key affordances`

Items marked core changes should be separate commits and separate PRs if the team wants review isolation.
