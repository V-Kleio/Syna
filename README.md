# Syna

![Android CI](https://github.com/V-Kleio/Syna/actions/workflows/ci.yml/badge.svg)

Syna is a local-first Android mesh messenger for people who are physically near each other. Two phones pair by scanning a QR code, then exchange messages, files and location over Google Nearby Connections without an application server or cloud relay.

The project is an Android client built with Kotlin and Jetpack Compose. It is a student project, not a production messenger, so the limitations below are part of the design.

## Download

The latest installable APK is attached to the repository's GitHub Releases:

```text
https://github.com/V-Kleio/Syna/releases/latest
```

The release APK is a non-debuggable build. The debug state gallery and debug chat are not reachable in release builds.

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/chat.png" width="320" alt="Chat timeline with delivery state"><br><sub>Chat, replies and delivery state</sub></td>
    <td align="center"><img src="docs/screenshots/profile.png" width="320" alt="Local profile and QR pairing entry"><br><sub>Local profile and QR pairing</sub></td>
  </tr>
</table>

The screenshots use demo data. The profile ID is redacted.

## Features

- **Local identity.** Each install creates a P-256 identity key in the Android Keystore. The account is unlocked with a password, and the QR code carries the public key plus a display name. An optional fingerprint prompt can unlock the screen on this device.
- **Mutual QR pairing.** A scan creates a pending contact and sends a signed pairing request. The contact becomes usable only after the other phone explicitly accepts; a one-sided scan never appears as connected.
- **Nearby map.** Friends' last known locations appear on a MapLibre map with distance and reported accuracy. The selected-friend sheet offers `Ping` and `Chat`; there is no unreliable heading or track mode.
- **Direct chat.** Messages are stored in Room and retried while a friend is disconnected. Delivery state is honest: `PENDING`, `SENT` after the peer acknowledges, and `DELIVERED` only after the receiver confirms the message or file. The composer supports multiline text, separate file attach and tap-to-record voice notes.
- **Full-history and per-chat search.** Search runs over all locally stored messages, groups hits by chat, and opens the chat at the matched message. Results load 30 at a time while scrolling. Each conversation also has a local search field. A search result lands directly on the matched message and highlights it.
- **File attachments.** Photos, audio and documents can be attached to a message. JPEG photos larger than 600 KB are resized to at most 2048 px and re-encoded at quality 82 before chunking. Files are sent in 32 KiB chunks, checked with SHA-256, and confirmed with a receiver receipt. Up to five files can share one message.
- **Location on the map.** Location sharing is the single source of live location. The map shows distance and accuracy, never an invented bearing. The chat keeps no fixed location card and no separate one-shot broadcast action.
- **Offline awareness.** The map shows an offline indicator that explains cached areas. There is no fake cache size and no bulk map download.
- **Dark, minimal UI.** Compose Material 3, Inter for interface text, IBM Plex Mono for technical values, and a flat dark surface system.

## How it works

```text
Compose UI
   |
   v
Repositories (Room, profile, contacts, chat, delivery, attachments)
   |
   v
ChatConnection / FriendFinder / LocationSharing
   |
   v
SynaNetwork
   |
   v
Secure channel (Keystore identity, handshake, sealed frames)
   |
   v
NearbyTransport -> Google Nearby Connections
```

There is no Syna backend. Nearby Connections handles discovery and the radio link. Syna adds its own friend trust check, session handshake, sealed frames, message ACKs, file chunk ACKs and receiver receipts.

The map uses online OpenStreetMap raster tiles through MapLibre. MapLibre's disk cache keeps areas that have already been viewed, so those areas still render without a connection. Syna does not pre-download map regions because the OSM tile policy does not allow bulk scraping.

## Modules

| Module | Responsibility |
| --- | --- |
| `:app` | Compose UI, navigation, ViewModels, permissions, notifications, app wiring |
| `:core:data` | Room database, repositories, chat connection, friend finder, attachment storage and receipts |
| `:core:network` | Nearby transport, QR identity, handshake, secure channel, wire protocol, delivery reports |
| `:core:sensors` | Fused location and rotation-vector heading sources |
| `:core:model` | Shared value types such as peer IDs, location fixes and headings |

Room schema versions and migrations live in `core/data/schemas/`. The current schema includes friends with pairing state, conversations, messages, delivery rows, friend locations, attachments and attachment chunks.

## Requirements

- Android Studio with Android SDK Platform 37
- JDK 17 or newer
- Android 12 (API 31) or newer on the device
- Google Play services for Nearby Connections
- Two physical devices for a real pairing test

An emulator is enough for UI, database and most unit work. It is not a reliable substitute for two phones when testing Nearby, Bluetooth, Wi-Fi, GPS and notifications.

## Build

Open the repository root in Android Studio and let it create `local.properties`. Then build the debug APK:

```bash
./gradlew :app:assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Release build:

```bash
./gradlew :app:assembleRelease
```

The release APK is written to:

```text
app/build/outputs/apk/release/app-release.apk
```

Release signing reads `SYNA_RELEASE_STORE_FILE`, `SYNA_RELEASE_STORE_PASSWORD`, `SYNA_RELEASE_KEY_ALIAS` and `SYNA_RELEASE_KEY_PASSWORD` from `local.properties`. The keystore and credentials are intentionally not committed. If those values are absent, the release build falls back to the debug signing key so it remains installable for local testing.

Install it on a connected device or emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For pairing diagnostics, use Android Studio Logcat or:

```bash
adb logcat -s SynaPairing:D SynaNetwork:D
```

The `SynaPairing` lines show whether the request was queued or sent, and whether the peer accepted, declined or cancelled. A missing `pairing request received` line on the other phone means the request did not reach its transport, not that the dialog failed.

For a command-line build outside Android Studio, set `ANDROID_HOME` or create `local.properties` with:

```properties
sdk.dir=/path/to/Android/Sdk
```

## Tests

Unit tests and lint:

```bash
./gradlew \
  :app:assembleDebug \
  :app:testDebugUnitTest \
  :app:lintDebug \
  :core:model:testDebugUnitTest \
  :core:data:testDebugUnitTest \
  :core:network:testDebugUnitTest \
  :core:sensors:testDebugUnitTest
```

Compile the instrumentation tests without running them:

```bash
./gradlew :app:compileDebugAndroidTestKotlin :core:data:compileDebugAndroidTestKotlin
```

Run the Room and attachment instrumentation tests on a connected device:

```bash
./gradlew :core:data:connectedDebugAndroidTest
```

Run the Android Keystore instrumentation test:

```bash
./gradlew :core:network:connectedDebugAndroidTest
```

The attachment tests cover chunk storage, byte-for-byte reassembly, SHA-256 verification, receiver receipts, and several files on one message.

## CI

`.github/workflows/ci.yml` runs on every pull request and on pushes to `main`:

- assemble the debug APK
- compile the instrumentation test sources
- run JVM unit tests for all modules
- run Android lint for the app
- upload test and lint reports

The emulator job is manual because a hardware-accelerated emulator run is slower and more fragile than the JVM checks. To run it, open **Actions > Android CI > Run workflow**. That job runs the Room and Keystore instrumentation tests on an API 35 emulator.

## Permissions

Syna asks for permissions only when the related screen needs them.

| Permission | Why |
| --- | --- |
| Nearby devices (`BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `NEARBY_WIFI_DEVICES`) | Discover and connect to friends through Nearby Connections |
| Precise and approximate location | Show the user and friends on the map and compute distance and accuracy |
| Notifications | Show incoming messages and the location-sharing foreground service |
| Camera | Scan a pairing QR code and take a photo from the chat composer. Optional; the rest of the app works without it |
| Microphone | Record tap-to-record voice notes. Requested only when the microphone button is used |
| Biometrics (`USE_BIOMETRIC`) | Optional local screen unlock. Password remains the fallback |

## Limits and known gaps

- **Attachments:** photos are JPEG, PNG or WebP up to 10 MB; audio is MP3, M4A or OGG up to 20 MB; documents are PDF, TXT or DOCX up to 25 MB. JPEG photos larger than 600 KB are compressed before sending. A message can hold at most five files and 25 MB in total. Video and executables are rejected.
- **Delivery is not a guarantee.** `SENT` means the peer acknowledged every chunk. `DELIVERED` means the receiver verified the whole file and returned a receipt. If the link drops before the receipt, the sender stays at `SENT` instead of pretending the file arrived.
- **Files are chunked in Room.** There is no blob column on the message row. A transfer in progress can be resumed from the stored chunks, but a reinstall deletes local attachments with the rest of the database.
- **Offline maps are partial.** Only map areas previously viewed on that device are cached.
- **Chat is direct only.** There are no group conversations or server-side history.
- **Search uses SQLite `LIKE`.** It is sufficient for the current message volume; FTS would be the next step if history grows to tens of thousands of messages.
- **Mutual pairing has been exercised on two phones.** The signed request, accept, decline and cancel frames are covered by local tests and `LoopbackTransport`; the real two-phone flow has been exercised for pairing, chat, attachments and removal. The temporary unknown-endpoint path is active while the unlocked app is open, so a request can arrive off the pairing screen; unknown sessions still accept pairing frames only.
- **Voice notes need a real microphone.** The recorder writes m4a/`audio/mp4` through the existing attachment pipeline. Recording, playback and the 60 s limit have been exercised on a physical device.
- **Location is map-only.** A friend with sharing off is shown as stale or off, not as a live fix. There is no chat location event model.
- **Fingerprint unlock is a screen gate.** It does not bind the identity key to biometric authentication; the password remains the fallback.
- **Chat ordering uses local receipt time.** `created_at_ms` is the sort key and the visible time; the sender clock is retained only as metadata.
- **More two-phone passes are still required.** QR pairing, delivery ticks, photo transfer, search and removal have been exercised on two phones. Re-pairing after removal, long Bluetooth-only transfers and longer sessions still need regression coverage.
- **Release signing uses a local keystore.** The keystore and credentials are not committed. The published APK is a non-debuggable release build; a clone without signing properties falls back to the debug key for local testing.

## Design notes

- Navigation uses Navigation Compose with string routes.
- The app uses a single dark theme with no light variant.
- Surfaces are flat and mostly borderless. Teal is reserved for state and action, not decoration.
- Touch targets and the floating navigation pill are sized for one-handed use.
- The debug build exposes a state gallery for UI review; release builds do not show the entry point.
- The debug gallery also has an interactive mock chat with one in-memory contact, seeded messages and simulated delivery ticks. It does not use Room, Bluetooth or a second phone.
