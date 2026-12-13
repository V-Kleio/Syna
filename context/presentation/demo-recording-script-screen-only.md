# Syna Screen-Only Recorded Demo Script

Target length: **3:55 screen recording**, followed by an optional **30 second live proof**.
Total presentation slot: **8 minutes**, so the demo block should stay under four minutes.

This version uses **screen recordings only**. Do not record a camera, hands, faces or an overhead shot of the phones. Record Phone A and Phone B separately, then combine them in editing. Do not use the debug mock chat for the recorded demo.

Exact message copy and search queries: `context/presentation/demo-chat-copy.md`.

## 1. Pre-record setup

### Devices

- Use two physical Android phones.
- Install the same debug or release APK on both.
- Keep both phones unlocked and awake during recording.
- Disable notification popups and Do Not Disturb interruptions.
- Set media volume high enough for the voice note playback.
- Keep Wi-Fi on.
- Keep internet on for the map tiles.
- Preload the map area before recording.
- Keep Bluetooth on for the normal flow. For the Bluetooth-prompt scene, start with Bluetooth off and turn it back on during the recording.

### Accounts and data

- Start from a clean profile on both phones so onboarding can be shown.
- Use simple demo names, for example `Ahsan` and `Andrew`.
- Do not use a real personal password on screen.
- Register a fingerprint on Phone A before recording. Use a demo finger or a dedicated demo device, not a personal biometric.
- Keep the password fallback available. Fingerprint is a local convenience, not a replacement for the identity key.
- Prepare one neutral photo or PDF and one short voice-note script.

### Recording method

Use only the built-in Android screen recorder or `adb shell screenrecord`. No camera.

- Record Phone A and Phone B separately at the same resolution and orientation.
- Disable microphone capture in the screen recorder; add the voiceover in editing.
- Use full-screen recordings for single-phone actions.
- Use split-screen in editing for pairing, chat and the closing shot.
- Keep both screen recordings running through each action so no state transition is lost.
- Edit only dead waiting time. Do not fake any screen or delivery state.

Optional capture commands:

```bash
# Terminal 1: record Phone A. Stop with Ctrl+C.
adb -s <phone-A-serial> shell screenrecord --bit-rate 20M --time-limit 0 /sdcard/syna-demo-A.mp4

# Terminal 2: record Phone B at the same time. Stop with Ctrl+C.
adb -s <phone-B-serial> shell screenrecord --bit-rate 20M --time-limit 0 /sdcard/syna-demo-B.mp4

# After both recordings are stopped, pull the files.
adb -s <phone-A-serial> pull /sdcard/syna-demo-A.mp4 .
adb -s <phone-B-serial> pull /sdcard/syna-demo-B.mp4 .
```

## 2. Demo structure

| Time | Visual | Action | Purpose |
|---|---|---|---|
| 0:00-0:08 | Title card, then both app screens split | Show both screen recordings side by side | Establish that this is a real two-device demo |
| 0:08-0:38 | Phone A onboarding and Bluetooth prompt | Allow permission, Turn off wifi and data, Create identity, show the Bluetooth-off prompt, turn Bluetooth on | Show local account creation and radio readiness |
| 0:38-1:08 | Both phones, split screen | Show QR on A, scan on B, accept on A | Show explicit mutual pairing |
| 1:08-1:28 | Phone A fingerprint offer and unlock | Enable fingerprint, lock the profile, unlock with fingerprint | Show convenient local unlock |
| 1:28-1:58 | Chat on A and B, split screen | Send text, show delivery ticks, swipe to reply, show the quote | Show real delivery and message replies |
| 1:58-2:23 | Home search and in-chat search | Search from Home, open the match, then search inside the chat and highlight a result | Show that long conversations are searchable |
| 2:23-2:48 | Chat on A and B, split screen | Send a photo or document and show it arrive | Show attachment transport |
| 2:48-3:13 | Chat on A and B, split screen | Record, send and play a voice note | Show audio attachment |
| 3:13-3:33 | Map on A, full screen | Show distance, accuracy and tracking state | Show location sharing |
| 3:33-3:48 | Chat on B, full screen | Remove the contact and confirm | Show local removal behavior |
| 3:48-3:55 | Both Home screens split | Closing shot | Re-state the local-first design |

## 3. Full voiceover script

### 0:00-0:08: Opening

**Visual:** Title card: `Syna - two phones, one nearby connection`. Cut to the two app screen recordings side by side.

**Voiceover:**

> This is Syna. Two phones, one nearby connection, and no application server between them. Messages, files, voice notes and location stay local to the devices.

### 0:08-0:38: Onboarding and Bluetooth

**Visual:** Phone A screen recording, full screen. Create the identity and password. Toggle Bluetooth off, show Syna's Bluetooth-off prompt, then turn Bluetooth on.

**Voiceover:**

> We start from a clean install. Each person creates a local identity. The signing key is generated inside Android Keystore. The password unlocks the local profile, and the QR code carries the public identity and display name.
>
> Before it searches, Syna checks the radio. If Bluetooth is off, it stops and asks you to turn it on instead of showing an empty discovery screen.

**Action:**

- Enter a demo name.
- Enter a demo password.
- Continue until the app is ready.
- Turn Bluetooth off from Quick Settings.
- Show the Syna Bluetooth-off prompt.
- Turn Bluetooth back on and let Syna reach the radio-ready state.

### 0:38-1:08: Pairing

**Visual:** Split screen from the two screen recordings. Phone A shows its QR. Phone B scans it. Phone A receives the request and explicitly accepts it.

**Voiceover:**

> Phone A shows its QR code. Phone B scans it. The request is signed and tied to a nonce with a short expiry. Nothing is trusted yet. Phone A has to accept the request explicitly before the contact becomes usable.

**Action:**

- Phone A: `Show my QR`.
- Phone B: `Scan their QR`.
- Phone A: tap `Accept`.
- Show the success state on both phones.

### 1:08-1:28: Fingerprint unlock

**Visual:** Phone A screen recording, full screen. After pairing, the Home screen shows the `Unlock with fingerprint?` offer. Tap `Enable` and complete the Android fingerprint prompt. Open Profile, tap `Lock profile`, show the `Welcome back` screen and unlock with the registered fingerprint.

**Voiceover:**

> After pairing, Syna offers fingerprint unlock once. It is a local convenience, not a replacement for the identity key; the password remains the fallback. Locking the profile brings back the unlock screen, and a registered fingerprint restores the session.

**Action:**

- On Home, wait for `Unlock with fingerprint?`.
- Tap `Enable`.
- Complete the Android fingerprint prompt.
- Open Profile and tap `Lock profile`.
- Show the `Welcome back` unlock screen.
- Unlock with the registered fingerprint.
- Optionally show that the password still works as the fallback.

### 1:28-1:58: Text, delivery and reply

**Visual:** Both chats open, split screen from the two screen recordings. Phone A sends the first text and Phone B replies. Show the delivery state change on A and the message on B. Swipe Phone B's message to the right, show the reply preview and send the reply from Phone A. Show the quote block. Long-press another message to show the Reply and Copy actions.

**Voiceover:**

> Now the phones are paired. Phone A sends a normal message. One tick means the encrypted frame was handed to the radio. Two ticks mean the receiver acknowledged the message.
>
> Swipe a message to the right, or long-press it, to reply. The quoted message stays attached to the reply, and tapping the quote jumps back to the original message.

**Action:**

- Phone A sends: `I'm at the north gate. Are you close?`
- Phone B replies: `Five minutes away. I'll wait by the ticket booth.`
- Wait for both messages to appear on the other phone.
- Show the delivery tick on A.
- Swipe Phone B's message right and send: `I'll meet you at the ticket booth.`
- Show the quote block.
- Long-press another message to show the Reply and Copy dialog.
- Tap the quote block and show the original message highlighted.

### 1:58-2:23: Search

**Visual:** Start on Home. Open search, type `ticket booth`, show the results, and open the latest match. Then open a chat, use the in-chat search for `north`, open the first match and move to the second. Show the highlighted message. Use split screen after the match opens.

**Voiceover:**

> Search works from Home and inside a conversation. Results open the chat at the matched message and highlight it, so a long thread does not become a dead end.

**Action:**

- Home: tap Search.
- Type `ticket booth`.
- Open the latest match, `I'll meet you at the ticket booth.`
- Show the matched message highlighted.
- In the chat: tap Search.
- Type `north`.
- Open the first match, then move to the second match.
- Show the highlight move.
- Return to the conversation.

### 2:23-2:48: Photo or file

**Visual:** Phone A screen recording opens the attachment picker and sends a prepared photo or PDF. Show the file row on A and the received file on B.

**Voiceover:**

> Syna also sends files. This is a real transfer, split into chunks, checked with SHA-256, and confirmed by the receiver. The progress and status reflect the actual transfer, not a simulated animation.

**Action:**

- Phone A: attach `side-door.jpg`.
- Send it.
- Show the attachment row on both phones.
- Open the viewer and show the completed photo.

### 2:48-3:13: Voice note

**Visual:** Phone A screen recording records a short voice note. Send it. Phone B plays it.

**Voiceover:**

> Voice notes use the same attachment pipeline. The recording stays local until it is sent, and the receiver plays it inline.

**Action:**

- Phone A: tap the microphone.
- Record: `I'm at the side door. I can see the queue.`
- Stop and send.
- Phone B: play the note.

### 3:13-3:33: Map and tracking

**Visual:** Phone A screen recording opens the Map tab. Show both locations, the distance, and the accuracy circle. Both phones are on the same desk, so the accuracy circles overlap.

**Voiceover:**

> The map shows the last location shared by the peer, the distance and the reported accuracy. Both phones are on the same desk, so the accuracy circles overlap. Syna shows the limit of the fix instead of guessing beyond the data.

**Action:**

- Open `Map`.
- Select the peer.
- Show distance and accuracy.
- Do not show a direction or bearing; that feature has been removed.

### 3:33-3:48: Local removal

**Visual:** Phone B screen recording opens the chat menu, taps `Remove contact`, and confirms. Show the contact disappear on B. Keep Phone A visible in the split screen but do not try to re-pair.

**Voiceover:**

> Removing a contact is a local action. The other phone is not notified. The removed contact cannot send messages that will be received on this device, and the local chat history is deleted. The other side may still have its own copy of the conversation. This demo stops at removal because re-pairing is a separate flow.

**Action:**

- Phone B: open the three-dot menu.
- Tap `Remove contact`.
- Confirm.
- Show the empty chat list on B.

### 3:48-3:55: Closing

**Visual:** Both Home screen recordings side by side. End card: `Syna - nearby, private, serverless`.

**Voiceover:**

> This is Syna: nearby, private and serverless. The connection, the messages and the files stay between the two devices.

## 4. Live proof after the recording

Use **30 seconds maximum**. Use the same two phones, already paired and connected.

**Voiceover:**

> The recording showed the full flow. I will do one live check now.

**Action:**

- Phone A sends: `Live check from the demo.`
- Show the message arriving on Phone B.
- Show the delivery state if it updates quickly.

If the message does not arrive:

> The full verified flow is in the recording. I will continue there.

Do not troubleshoot in front of the audience.

## 5. Editing notes

- Cut only dead waiting time. Keep one transition from `Connecting` to `Connected`.
- Keep the delivery tick change visible.
- Keep the QR acceptance visible.
- Keep the Bluetooth-off prompt, the fingerprint offer and the fingerprint unlock visible.
- Keep the right-swipe reply preview, the sent quote and the long-press dialog visible.
- Keep the search result and the highlighted matched message visible.
- Keep the real attachment and voice-note playback.
- Do not speed up the entire video so much that the UI states become unreadable.
- Add a small caption at the start: `Recorded on two physical Android phones using screen recording`.
- Add a lower-third for each feature, for example `Fingerprint unlock`, `QR pairing`, `Replies`, `Search`, `File transfer`, `Voice note`, `Location`.
- Use only screen recordings; do not include camera footage, hands, faces or overhead device shots.
- Keep the title card, split-screen layout and lower thirds in the edit, not in the recording.
- Do not include the debug gallery or mock chat.

## 6. Do not include

- Any camera footage, hands, faces or overhead shots of the phones.
- Re-pairing after removal, because the full UI flow has not been verified yet.
- A fake Bluetooth-off state, a fake search result or a staged lock screen.
- A real personal fingerprint, or any claim that fingerprint replaces the identity key.
- Passwords or personal notifications visible in the screen recordings.
- Fake loading, fake delivery ticks or the mock chat.
- A direction or bearing overlay. The track bearing feature has been removed.


1. Title card, then both app screens split 
2. Allow permission, Turn off wifi and data, Create identity, show the Bluetooth-off prompt, turn Bluetooth on
3. Show QR on A, scan on B, accept on A
4. Enable fingerprint,
5. Chat hi, hello with reply; rename Andrew CAU
6. Lock

-- Connect wifi buat load map bentar

7.   Map dari jauh, Ping 
8. Chat skenario nanyain di mana | Im on the 2nd floor where are you; Im Near elevator
9. Search home screen (2nd floor), search di personal chat (elevator)
10. Kirim foto (Elevator)
11. Audio notes (On my way)

-- New section

12. Remove contact
13. Reset account
