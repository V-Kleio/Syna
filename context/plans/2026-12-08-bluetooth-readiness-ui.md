# Bluetooth readiness and status UI

## What the current app does

The network layer already refuses to start when Bluetooth is off:

```text
SecureSynaNetwork.begin()
  -> NetworkStatus.BluetoothOff
```

The UI only reacts after the fact:

- Home shows `HomeStatusBanner` with a warning icon, a long message, a `Review` button, and a close button.
- Pairing has no Bluetooth gate. `PairingCoordinator.scan()` can store a pending contact and show the waiting modal even when the radio is off.
- The pairing screen can therefore look like it is waiting for another phone when nothing can be sent.

The Bluetooth state should be visible before the user starts an action, and the action should be blocked only when it cannot work.

## UX rule

Use three levels, not one global block:

1. **Passive state** everywhere: a small Bluetooth indicator in the Home header.
2. **Inline notice** only when the radio has a problem: one compact row. It opens the modal.
3. **Blocking modal** only when the user starts an action that cannot work: pairing or going online.

Local features stay available: saved chats, search, profile, settings, cached map areas, and permissions screens.

Do not show a blocking modal at app launch. Do not block the whole app.

## Bluetooth indicator

Add `SynaGlyphKind.Bluetooth` and place a 44 dp touch target in the Home header, before the search button.

State mapping:

| State | Icon | Dot | Content description |
|---|---|---|---|
| Bluetooth off | Bluetooth glyph at 35 percent white | none | `Bluetooth is off` |
| Missing nearby permission | Bluetooth glyph at 35 percent white | amber 8 dp dot | `Nearby permission is missing` |
| Bluetooth on, no secured peer | Bluetooth glyph in `SynaTextHi` | none | `Bluetooth is on` |
| Bluetooth on, at least one secured peer | Bluetooth glyph in `SynaTextHi` | teal 8 dp dot | `Bluetooth is on and connected` |

Use a dot, not a check mark. A check mark already means pairing success in this app. A dot reads as presence and does not conflict with the success animation.

The dot sits at the bottom-right of the glyph with a small ring in the header background colour so it stays visible. The icon is not a toggle; tapping it opens the same minimal status modal.

The icon must be driven by a live `RadioStatus`, not only by `NetworkStatus`. Bluetooth can be switched off from Quick Settings while the app is in the foreground. Add a `RadioStatus` class that:

- reads `BluetoothAdapter.isEnabled`;
- registers for `BluetoothAdapter.ACTION_STATE_CHANGED` while the app is started;
- re-checks on `ON_RESUME`;
- exposes `StateFlow<RadioState>`;
- catches `SecurityException` and reports missing permission rather than crashing.

`RadioState`:

```text
Ready
BluetoothOff
MissingPermissions
Unavailable
```

`Unavailable` is for a device with no Bluetooth adapter. It should not be treated as an ordinary off state.

## Inline status row

Replace `HomeStatusBanner` with a one-line status row when there is a problem. The row is not a chip and has no inline Review or close buttons.

```text
[dim Bluetooth] Bluetooth is off                         >
```

- Height: 44 dp minimum.
- Horizontal padding: 20 dp.
- Text: one line, ellipsis if long.
- No background card and no shadow; a hairline divider above or below is enough.
- The whole row is clickable and opens the same modal.
- No `Review` button. No `X`. The modal owns the detail and the dismissal.
- Show it only for `BluetoothOff`, `MissingPermissions`, or `Unavailable`.
- When the problem is fixed, remove the row and update the header icon.
- If the user dismisses the modal, the row stays. Do not repeatedly reopen the modal.

This removes the current problem where a long message competes with two small actions on the same row.

### Alternatives considered

**A. Header icon plus one-line status row (recommended).**

The icon is always visible; the row appears only when something is wrong. Long copy lives in the modal. This has the least visual noise and still makes the problem discoverable.

**B. Header icon only.**

Cleanest, but a dim icon is easy to miss. A user may tap pairing and only then discover the problem. Use this only if the pairing action always opens the modal.

**C. Inline expandable card.**

A card shows the full explanation and a full-width button without cramped rows. It is clearer, but permanently uses two or three rows of the chat list and feels heavier than the rest of the app. Use it only on the pairing screen, where Bluetooth is essential.

**D. Floating status chip above the nav pill.**

This is similar to the pairing waiting chip. It is compact, but the user already dislikes chip-like stacking, and it competes with the navigation pill and the pairing chip.

## Minimal status modal

Use one `RadioIssueDialog` with content from `RadioState`.

Bluetooth off:

```text
Bluetooth is off
Turn it on to find and pair with people nearby.
Your saved chats still work.

[ Turn on Bluetooth ]
[ Not now ]
```

Missing permission:

```text
Nearby access is off
Allow nearby access so Syna can find other phones.

[ Allow access ]
[ Not now ]
```

Visual rules:

- Width: about 320 dp maximum; centered.
- Shape: 24 dp radius.
- Background: `SynaSurface`.
- Padding: 24 dp.
- One small 20 dp glyph at the top, tinted `SynaTextLo` or amber.
- Title 17 sp semibold; body 13 sp, two or three lines.
- One full-width 50 dp primary button.
- `Not now` is a neutral text button below, not a second filled button.
- No close X, no illustration, no long permission lecture.
- Outside tap and back behave like `Not now`.

Do not show two modals for Bluetooth and permissions. Resolve the first blocking problem, re-check, then show the next one only if it is still blocking.

## Enabling Bluetooth

Do not call `BluetoothAdapter.enable()`. On modern Android the app must ask the system:

- Bluetooth off: launch `BluetoothAdapter.ACTION_REQUEST_ENABLE`.
- Permission missing: request the missing Nearby permissions.
- Both missing: ask for permissions first, then show the Bluetooth prompt.

Preserve the action that triggered the gate:

```text
pendingAction = Pair(mode = scan | show)
```

After the system dialog or `ON_RESUME`:

- if the radio is ready, continue the pending action automatically;
- if it is still blocked, keep the status row and show the modal again only if the user taps the action;
- if the user chose `Not now`, clear `pendingAction` and do not create a pending contact.

## Pairing gate

The gate belongs before any contact is stored.

- Home `Scan QR` and `Show my QR` actions check `RadioStatus` first.
- Pair screen checks again on entry, so a deep link or a radio change while the screen is open is handled.
- Onboarding step 2 uses the same gate. The step title and switch stay, but when Bluetooth is off, replace the camera/QR area with a clear `Bluetooth is off` panel and `Turn on Bluetooth`. Keep `Skip for now`.
- If the user chooses `Not now`, do not call `PairingCoordinator.scan()`, do not show the waiting modal, and do not create a `PENDING_OUT` contact.
- If the radio becomes ready while the pair screen is open, enable the scanner/QR and let the user continue.
- If Bluetooth turns off while waiting, keep the pending request but show `Bluetooth is off` instead of a spinner. Do not claim the other phone is being contacted. When Bluetooth returns, the queue can retry.

### How the pairing screen shows Bluetooth

Use the same visual language as the Home indicator, but do not copy the Home status row into the pairing screen.

The pair screen has no Home header and only one job, so show the state inside that task:

```text
[back]  Pair with a QR code                         [dim BT] [info]
──────────────────────────────────────────────────────────────────
                         [dim BT]
                    Bluetooth is off
       Turn it on to scan or show a pairing code.

                 [ Turn on Bluetooth ]
                 [ Not now ]
```

- The top-bar Bluetooth icon uses the same dim, white and teal-dot language as Home.
- When off, replace the scanner/QR content with a centered inline state, not a chip.
- The inline state has one full-width primary action and one neutral `Not now`.
- Do not show both the inline panel and a modal when the screen opens.
- If the user taps `Scan` or `Show` while the inline state is visible, open the same minimal modal. The inline state is the explanation; the modal is the action gate.
- On onboarding step 2, the same panel replaces the camera, below the `Scan | Show` switch.
- Chat is different: reading is never blocked. Sending while the radio is off keeps the existing offline/pending state; do not open the Bluetooth modal from the chat screen.

## Files

Likely changes:

- `app/src/main/java/com/lgtm/syna/ui/components/SynaGlyph.kt` — add `Bluetooth`.
- new `app/src/main/java/com/lgtm/syna/radio/RadioStatus.kt` — live adapter state and receiver.
- new `app/src/main/java/com/lgtm/syna/ui/components/RadioIssueDialog.kt` — the minimal modal.
- new `app/src/main/java/com/lgtm/syna/ui/components/RadioStatusRow.kt` — the one-line notice.
- `app/src/main/java/com/lgtm/syna/ui/screen/home/HomeScreen.kt` — header icon, replace `HomeStatusBanner`, gate pair actions.
- `app/src/main/java/com/lgtm/syna/ui/navigation/SynaNav.kt` — pending pair action and resume after enabling.
- `app/src/main/java/com/lgtm/syna/ui/screen/pair/PairScreen.kt` — gate before showing scanner/QR.
- `app/src/main/java/com/lgtm/syna/ui/screen/onboarding/PairDevicesScreen.kt` — same gate on step 2.
- `app/src/main/java/com/lgtm/syna/pairing/PairingCoordinator.kt` — optional defensive check before storing a pending contact.
- `app/src/main/AndroidManifest.xml` — no new permission; `BLUETOOTH_CONNECT` already exists.

## Tests

Unit tests:

- `RadioState` maps Bluetooth off, permission missing, ready, and no adapter correctly.
- Gate returns `BluetoothOff` before `scan()` can create a contact.
- `Not now` clears the pending action.
- A ready state resumes the saved pair mode.
- Turning Bluetooth off while waiting keeps the request and shows the off state.

Compose/instrumentation checks:

- Off state shows the dim icon and one-line row.
- Connected state shows the teal dot and no row.
- Long status text ellipsizes and does not overlap any inline buttons because there are none.
- The modal has one primary action and one neutral action.
- Pair screen does not show the waiting modal when Bluetooth is off.

Manual two-phone check remains separate: enable Bluetooth on both, scan and accept, then turn Bluetooth off on one side and confirm the UI does not claim the link is active.

## Open decision

The only product choice left is the dot versus a check mark for the connected state. I recommend the teal dot, because the check mark is already the pairing success symbol. Everything else above follows the “block only what cannot work” rule.
