# Pairing, onboarding, home copy and voice fixes

## Verification findings

There is no application backend. Pairing runs over `NearbyTransport` and the encrypted session in `:core:network`; the "backend" is the P2P transport plus the Room trust store.

I re-ran the targeted network test:

```text
./gradlew :core:network:testDebugUnitTest \
  --tests 'com.lgtm.core.network.session.SecureSynaNetworkTest.a pairing request waits for an explicit accept' \
  --rerun-tasks
```

Result: `BUILD SUCCESSFUL`.

That test is not proof that the phone flow works. It starts both networks, waits 11 seconds for the link, then calls `requestPairing`. The real app does not wait.

The likely reasons the request never appears on the other phone:

1. `PairViewModel.addFriend()` calls `network.requestPairing()` immediately after the QR is stored. `SecureSynaNetwork.beginPairing()` needs an already secured link. If the link is not up yet it returns `NotConnected`, and nothing retries the request.
2. `pairingActive` is true only while the pairing screen's `PairViewModel` exists. If the other phone is on Home, the unknown pairing handshake is rejected, so no request can arrive.
3. The waiting state is local to `PairingPanel` / `PairViewModel`. Leaving the pair screen or closing the dialog loses the state, so the process looks finished when it is not.
4. There is no cancel frame. `PairDecline` exists for the recipient, but the sender cannot cancel a pending request and tell the other phone.

The voice failure has a separate cause:

- `ComposerAction` uses `detectTapGestures(onPress)` and calls `finishRecording(send = true)` when the finger lifts.
- A quick tap can stop `MediaRecorder` before it produces a valid file, so `stop()` fails and the note is silently discarded.
- While recording, the same button ignores presses (`if (recording) return`), so tapping the apparent stop control does nothing.
- The gesture is neither clearly "tap to start/stop" nor "hold to record"; it is a mixture, which is why both attempts felt inconsistent.

## Pairing state and UI

### One persistent pairing session

Add a `PairingSessionStore` (or `PairingCoordinator`) owned by `AppContainer`, not by a screen. It owns the current operation:

```text
Idle
WaitingForLink(name, contact)
WaitingForAccept(name, contact, nonce)
Incoming(request)
Accepted(contact)
Declined(name)
Cancelled(name)
Expired(name)
Error(message)
```

It should:

- keep the pending contact and nonce across navigation;
- collect `network.pairingEvents` once;
- observe `network.peers` and send the request when the contact becomes reachable;
- expire the request after two minutes;
- remove or mark the pending contact on cancel, decline and expiry;
- expose one `StateFlow` consumed by both the pair route and a global overlay.

### Request delivery

Change `requestPairing` from fire-once to queued delivery:

- store `pendingOutgoing` by `PeerId` with nonce and expiry;
- send immediately if a secured link is ready;
- otherwise send when `peers[peer]` becomes `CONNECTING` or `SECURED`;
- retry with backoff while the request is still valid;
- do not create a second request for the same peer and nonce.

The network still needs a pairing-listening window. For the first version, keep `pairingActive` on while the app is foreground and unlocked, not only while the pair screen is visible. Unknown sessions may carry only pairing frames, never chat, location or attachments. Rate limiting and the two-minute expiry stay.

This is the security-sensitive part. It needs Rafael's review.

### The modal

Use one reusable `PairingStatusDialog` with content selected by the state:

- `WaitingForLink`: "Looking for [name] nearby"; spinner; `Cancel request`; close.
- `WaitingForAccept`: "[name] needs to accept"; spinner; `Cancel request`; close.
- `Incoming`: "[name] wants to pair"; `Accept` / `Decline`.
- `Accepted`: "Paired with [name]"; primary `Chat with [name]`; text `Go to Home`.
- `Declined`: "[name] declined"; `Try again` / `Close`.
- `Cancelled`: "Pairing cancelled"; `Close`.
- `Expired`: "No response"; `Try again` / `Close`.

Closing the dialog does not cancel the operation. When dismissed while waiting, show a small floating status button above or beside the nav pill:

```text
[ spinner ] Waiting for [name]
```

Tapping it reopens the same modal. The button disappears on accepted, declined, cancelled or expired. This also replaces the awkward inline "Waiting for..." line under the paste field.

Add a `PairCancel` wire message. The sender marks the request cancelled, clears the pending contact and sends `PairCancel`; the receiver dismisses the incoming request. Keep `PairDecline` for the receiver. Remove the pending contact on decline and cancel so a stale row cannot linger.

## Onboarding step 2

The current screen duplicates information: it shows the QR inline and also has `Scan their QR` and `Show my QR` buttons. The step should have one primary job.

Recommended:

- Title: `Pair your first friend`; subtitle `Scan their code, or show yours`.
- Start on a full-screen scanner. The scanner is the default mode, not the only mode.
- Put a compact `Scan | Show` switch above the scanner. The Show page contains the QR card; there is no inline QR on the Scan page.
- Remove the separate `Scan their QR` and `Show my QR` buttons.
- Keep `Skip for now`.
- After a scan, open the same pairing status modal. If the user closes it, keep a waiting chip above the Skip action until the request is accepted, declined or cancelled.
- On success, `Chat with [name]` and `Go to Home` work from the onboarding surface too.

Why this is better: the current step asks the user to show a code and scan a code at the same time. The user cannot do both. One mode should be active. A compact switch still makes the other mode one tap away, which matters when both people are on step 2 and one must show a code.

Alternative, if you want the absolute minimum controls: use a quiet `Show my code instead` text link instead of the switch. It is cleaner, but the person who needs to show a code must discover the link. I would use the switch during onboarding.

Do not title the step `Scan QR code` if the Show mode remains available; that makes the title contradict the screen. Keep the neutral step title and let the mode control say what is active.

## Home copy

With no contacts, the body should say only:

```text
Pair with someone nearby to start a private chat.
```

Remove `Messages and location stay peer-to-peer.` Keep the `Scan their QR` primary action and `Show my QR` secondary action.

## Voice interaction

I recommend changing the interaction from an ambiguous hold gesture to explicit tap-to-record:

1. Tap the microphone when the input is empty. Recording starts.
2. The microphone becomes a stop control and a recording bar appears with a timer, red dot, `Stop and send` and `Cancel`.
3. Tap stop to send. Tap cancel to discard.
4. With text in the field, the same control is Send.

Implementation details:

- Keep the microphone only when the input is empty.
- Enforce a minimum recording length, about 400 ms. If the file is too short, show an error, keep the old draft and do not silently discard.
- Make `VoiceRecorder.stop()` return a real error when `MediaRecorder.stop()` fails, and never delete a file without telling the UI.
- Remove `setMaxDuration`; enforce the 60-second limit in the UI timer and stop once.
- Keep the 20 MB guard and use the existing `AttachmentRepository` audio path.
- Show the recording state in one place, not as a transient text line.
- Playback stays inline with play/pause and progress.

If you insist on press-and-hold, the button must use a dedicated hold gesture and a full-screen recording overlay; a tap must not start a recording. I recommend tap-to-record because it removes the current ambiguity.

## Debugging the connection

Android Studio is not required while using the app. Use Logcat or ADB:

```bash
adb devices
adb -s <serial> logcat -s SynaPairing:D SynaNetwork:D SynaLocationSharing:D
```

Add debug-only pairing diagnostics:

- current pairing state;
- local peer ID and the peer target;
- link state (`DISCOVERED`, `CONNECTING`, `SECURED`, `NOT_MUTUAL`);
- last outgoing/incoming nonce and expiry;
- whether the request was queued, sent, accepted, declined or cancelled;
- the last transport error.

Expose this from the existing debug gallery or a debug-only Settings row. Log request lifecycle, not message bodies or keys.

Useful checks:

- Both phones show `Running` and the correct permissions.
- The sender reaches `CONNECTING`/`SECURED` before the request is sent.
- The receiver is in pairing listening mode and logs `PairRequest`.
- A missing `PairRequest` log points to transport or pairing mode, not the modal.

## Test plan

Add tests before or with the implementation:

1. `PairingCoordinator`: request queued while disconnected, sent once on `SECURED`, retried after reconnect, not duplicated.
2. Request expires after the TTL and clears the pending contact.
3. Sender cancel sends `PairCancel`, clears the local pending contact and closes the receiver dialog.
4. Receiver decline sends `PairDecline`; sender sees `Declined`.
5. Accept sends `PairAccept`; both contacts become `MUTUAL`; chat action opens the correct friend.
6. B off the pairing screen: request waits or is rejected honestly, never shows `Connected`.
7. Voice: tap start, tap stop, cancel, too-short recording, 60-second stop, and playback state.
8. Existing Loopback tests still pass.

Real-device checks remain:

- two phones, both on the pairing screen, scan and accept;
- one phone leaves the pair screen while the other waits;
- cancel and decline from both sides;
- microphone recording and playback.

## Files

- `app/src/main/java/com/lgtm/syna/ui/screen/pair/PairViewModel.kt`
- `app/src/main/java/com/lgtm/syna/ui/screen/pair/PairScreen.kt`
- `app/src/main/java/com/lgtm/syna/ui/components/PairingPanel.kt`
- new `app/src/main/java/com/lgtm/syna/ui/components/PairingStatusDialog.kt`
- new `app/src/main/java/com/lgtm/syna/ui/components/PairingStatusChip.kt`
- `app/src/main/java/com/lgtm/syna/AppContainer.kt`
- `app/src/main/java/com/lgtm/syna/SynaApp.kt` or the Home overlay
- `app/src/main/java/com/lgtm/syna/ui/screen/onboarding/PairDevicesScreen.kt`
- `app/src/main/java/com/lgtm/syna/ui/screen/home/HomeScreen.kt`
- `app/src/main/java/com/lgtm/syna/ui/screen/chat/ChatScreen.kt`
- `app/src/main/java/com/lgtm/syna/ui/screen/chat/VoiceRecorder.kt`
- `core/network/src/main/java/com/lgtm/core/network/api/SynaNetwork.kt`
- `core/network/src/main/java/com/lgtm/core/network/api/Types.kt`
- `core/network/src/main/java/com/lgtm/core/network/protocol/WireMessage.kt`
- `core/network/src/main/java/com/lgtm/core/network/session/SecureSynaNetwork.kt`
- `core/data/src/main/java/com/lgtm/core/data/repository/RoomContactRepository.kt`
