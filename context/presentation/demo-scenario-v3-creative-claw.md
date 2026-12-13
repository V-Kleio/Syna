# Syna Demo Scenario v3: Creative Claw Cut

**Working title:** Two phones. No server.
**Format:** 16:9, 1920x1080, 30 fps, 75-90 seconds.
**Purpose:** A polished presentation demo for Syna. Real app footage only. No camera, no invented UI, no fake states.

This version is built for a Creative Claw finishing session. Creative Claw should handle the title cards, pacing, captions, voiceover and transitions around real screen recordings. It should not generate the app UI or the message states.

## 1. The video to provide

Do not give Creative Claw the full 3:30 raw screen recording. Give it a short, clean master.

### Primary input

**File:** `syna-v3-master-30s.mp4`

| Property | Requirement |
|---|---|
| Length | 28-30 seconds |
| Resolution | 1920x1080 |
| Frame rate | 30 fps |
| Codec | H.264 MP4 |
| Audio | None. Add voiceover in Creative Claw. |
| Camera | None |
| Content | Two phone screen recordings composed side by side on a dark background |
| UI | Real app only. No debug gallery, mock chat, password or notification visible. |
| Stability | Each action starts after 0.5 seconds of stable screen and ends with 1 second of stable screen. |

The master should contain the strongest moments in this order:

1. QR shown on one phone and scanned by the other.
2. Pairing accepted and both phones show a secure state.
3. A text message delivered with two ticks.
4. A swipe reply and the quoted message.
5. One photo, one voice note and the photo viewer.
6. The map with distance and accuracy.
7. Local removal, then both phones on Home.

This is a trailer cut, not the full walkthrough. It gives Creative Claw enough real material without asking it to invent a product screen.

### If the session accepts multiple inputs

Provide these four silent clips instead of the single master. They use the same footage, cut at scene boundaries:

| File | Length | Content |
|---|---:|---|
| `syna-v3-01-pairing.mp4` | 10-12 s | QR, scan, accept, secure state |
| `syna-v3-02-chat.mp4` | 12-15 s | Send text, delivery ticks, swipe reply, quote |
| `syna-v3-03-media.mp4` | 12-15 s | Photo, viewer, voice note |
| `syna-v3-04-map-removal.mp4` | 10-12 s | Map distance, local removal, Home |

Each clip must be between 4 and 30 seconds. Keep every clip silent and under 30 seconds. If Creative Claw asks for references, label them `Video 1` to `Video 4` and say they are the only visual source.

### Optional stills

Provide these as separate PNG or JPG files:

- Syna app icon or wordmark on transparent or dark background.
- One clean screenshot of each phone for the opening title card.
- A dark end-card background. The text can be generated.

Do not provide screenshots with a real name, password, notification or personal message.

## 2. Scenario

| Time | Visual | Voiceover |
|---|---|---|
| 0:00-0:08 | Dark title card: `Two phones. No server.` Then two phone screens appear. | Every messaging app asks you to trust a server. Syna does not have one. |
| 0:08-0:22 | Split screen: QR on Phone A, scan on Phone B, accept on A. End on the secure state. | Two people pair directly. Each phone signs the request, and the other person accepts it explicitly. Nothing is trusted until both sides agree. |
| 0:22-0:40 | Split screen chat. Send a message. Show delivery ticks. Swipe right to reply. Show the quoted reply. | Messages are signed on the device and delivered over the nearby link. One tick means the frame left the phone. Two ticks mean the other phone acknowledged it. Replies stay attached to the message they answer. |
| 0:40-0:58 | Photo sent, viewer opened. Voice note recorded and played. | Photos, documents and voice notes use the same transport. Files are split into chunks, checked with SHA-256, and only marked complete when the receiver has them. |
| 0:58-1:12 | Map showing distance and accuracy. Then Phone B removes the contact. | Location is shared only with a paired contact. The map shows the last shared fix, the distance and the reported accuracy. Removing a contact is local. The other phone is not notified. |
| 1:12-1:20 | Both phones on Home. End card: `Nearby. Private. Serverless.` | Syna keeps the connection, the messages and the files between the two devices. |

## 3. Creative Claw session prompt

Use this as the first message in the session:

```text
Use the attached screen recordings as the only visual source. Build a 75-90 second, 16:9, 1920x1080, 30 fps product demo called "Two phones. No server."

Do not generate or replace any app UI. Do not invent messages, contacts, delivery states, QR codes or map values. Keep every screen and state from the supplied footage. You may crop, reframe, place the phone footage on a dark background, add a subtle device frame, add lower-third captions, and add transitions and a title/end card.

Style: modern, quiet, technical confidence. Dark background, off-white type, one teal accent. No stock footage, no people, no camera footage, no exaggerated claims. Keep motion restrained and readable.

Structure:
0:00-0:08 hook and title
0:08-0:22 QR pairing
0:22-0:40 messaging, delivery ticks and reply
0:40-0:58 photo, photo viewer and voice note
0:58-1:12 map distance and local removal
1:12-1:20 end card

Voiceover: use the supplied script. Add captions from the voiceover, but do not cover the app UI. Ask me for the voiceover file if it is not attached. Show the plan and credit estimate before rendering.
```

## 4. Voiceover

> Every messaging app asks you to trust a server. Syna does not have one.
>
> Two people pair directly. Each phone signs the request, and the other person accepts it explicitly. Nothing is trusted until both sides agree.
>
> Messages are signed on the device and delivered over the nearby link. One tick means the frame left the phone. Two ticks mean the other phone acknowledged it. Replies stay attached to the message they answer.
>
> Photos, documents and voice notes use the same transport. Files are split into chunks, checked with SHA-256, and only marked complete when the receiver has them.
>
> Location is shared only with a paired contact. The map shows the last shared fix, the distance and the reported accuracy. Removing a contact is local. The other phone is not notified.
>
> Syna keeps the connection, the messages and the files between the two devices.

Target delivery: calm, 135-150 words per minute. Do not rush the pairing and delivery-tick lines.

## 5. Recording checklist

- Record each phone separately with the Android screen recorder.
- Disable microphone capture. Record silent video and add the voiceover separately.
- Use two physical phones. Do not use the emulator or the debug mock chat for the final footage.
- Keep both phones unlocked and awake.
- Disable notifications and Do Not Disturb interruptions.
- Keep Bluetooth and Wi-Fi on. Preload the map area.
- Start from a clean profile if onboarding footage is needed.
- Use demo names only. Never show a real password.
- Record 1080p or higher. Keep the phone portrait; compose the 16:9 master later.
- For the split-screen shots, record both phones at the same time so the timing matches.
- Keep one stable second before and after every action.
- Do not include the fingerprint offer, debug gallery, mock chat or live troubleshooting.

## 6. Do not include

- Camera footage, hands, faces or overhead shots.
- Generated app screens or generated message states.
- Fake loading, fake progress, fake ticks or invented map values.
- The full 3:30 walkthrough as the only input to Creative Claw. It is too long and contains dead time.
- Passwords, personal names, notifications or real chat content.
- Claims such as "unhackable", "anonymous" or "works everywhere".

## 7. Deliverables

- `syna-v3-master-30s.mp4` for the Creative Claw session.
- `syna-v3-voiceover.wav` or `.mp3`, recorded separately.
- Optional: four scene clips `syna-v3-01` to `syna-v3-04`.
- Final export: `syna-demo-v3.mp4`, 1920x1080, 30 fps, H.264, with voiceover and captions.
