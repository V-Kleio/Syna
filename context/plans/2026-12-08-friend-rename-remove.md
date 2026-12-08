# Friend rename and remove plan

Date: 2026-12-08

## Goal

1. Let the user rename a saved contact locally from Peer Details.
2. Let the user restore the contact's original name.
3. Add a `Remove contact` action to the chat three-dot menu with a clear, simple confirmation.
4. Make the Peer Details menu item work in the interactive mock chat.

## Current state

### Rename

- `ContactRepository.renameFriend(friendId, displayName)` exists.
- `RoomContactRepository` updates only `friends.display_name`.
- No production screen calls `renameFriend`.
- `ProfileRepository.renameDisplayName` is separate: it changes the user's own callsign.
- `FriendEntity` stores one name only. There is no original name to restore.

### Remove

- `ContactRepository.deleteFriend(friendId)` exists.
- It deletes the `friends` row.
- Room foreign keys cascade to messages, attachments, delivery rows, and last location.
- `RoomContactRepository` is also the `TrustStore`, so deleting the row also removes trust.
- `SecureSynaNetwork` observes the friend set, closes the active session, and drops later chat, location, and attachment frames from that peer.
- There is no unfriend wire message. The other phone is not notified.
- No production UI calls `deleteFriend`. It is only used to clean up pending pairing requests.

### Mock chat

- `MockChatScreen` calls `ChatScreenContent(..., onOpenPeerDetails = {})`.
- The menu item is visible but does nothing.
- There is no mock Peer Details route or panel.

## Product decisions

### Rename

- Call it `Contact name`, not callsign. The callsign belongs to the remote user; this is a local alias.
- Save the original name when the contact is first created.
- Renaming changes only the local alias.
- Show `Restore original` only when the alias differs from the original.
- Do not send a rename message. The other person is not notified.
- The chat header and message sender name update immediately because both read `FriendContact`.

### Remove

- Call it `Remove contact`, not `Block`.
- It is a local removal. It does not block re-pairing.
- Confirmation copy must state the important consequences in simple language:

  > This removes {name} from this device. They won't be notified. They can still send messages, but you won't receive them. Your local chat history with them will be deleted.

- On success, leave the chat for Home.
- Do not add a remote unfriend protocol in this change.
- Do not add a blocklist in this change. Add one only if the product needs "never allow this peer again".

## Backend changes

### 1. Persist the original contact name

Add `original_display_name` to the `friends` table.

- `FriendEntity`:
  - `@ColumnInfo(name = "original_display_name") val originalDisplayName: String`
- `Friend`:
  - `val originalDisplayName: String`
- `FriendContact` continues to expose `Friend`, so the UI gets both names.

Set the original name on every contact creation path:

- `addFromQr` for a new row
- `addIncomingRequest` for a new row

For existing rows, the migration backfills the original with the current display name.

When an existing mutual contact is seen again, keep the local alias and original. Do not overwrite the alias from a new QR unless the contact is being created.

### 2. Database migration

- Bump Room version from 7 to 8.
- Add migration `7 -> 8`:

  ```sql
  ALTER TABLE friends
    ADD COLUMN original_display_name TEXT NOT NULL DEFAULT '';

  UPDATE friends
    SET original_display_name = display_name
    WHERE original_display_name = '';
  ```

- Export the new schema.
- Update all `FriendEntity` constructors and test fixtures.

### 3. Repository methods

Add to `ContactRepository`:

```kotlin
suspend fun restoreFriendName(friendId: UUID)
```

Implementation:

- `renameFriend`: validate and trim, update `display_name` only.
- `restoreFriendName`: update `display_name` from `original_display_name`.
- `deleteFriend`: unchanged. It already cascades correctly.

DAO:

```sql
UPDATE friends
SET display_name = :name
WHERE friend_id = :friendId

UPDATE friends
SET display_name = original_display_name
WHERE friend_id = :friendId
```

Return the updated row count and throw the existing `Contact does not exist` error when zero.

### 4. Delete result behavior

No network changes are required.

Deleting the friend row already:

1. Removes the trust entry because `RoomContactRepository` implements `TrustStore`.
2. Emits a new friend set.
3. Makes `SecureSynaNetwork` close the active session.
4. Drops later frames from that peer.
5. Cascades local messages, attachments, delivery rows, and last location.

## UI changes

### A. Peer Details rename

`PeerDetailsViewModel`

- Store `ContactRepository` as a private field.
- Add `rename(name: String)`.
- Add `restoreOriginalName()`.
- Expose a small error state for validation or repository failures.
- Use `viewModelScope`.

`PeerDetailsScreen`

- Add an edit button next to the contact name in `IdentityBlock`.
- Add a helper line when renamed:

  ```text
  Saved on this device
  Original: {originalName}   Restore
  ```

- The edit button opens a dialog with:
  - Title: `Contact name`
  - Text field prefilled with the current alias
  - Helper: `This name is saved on this device only.`
  - `Save` and `Cancel`
- Validate 1 to 64 characters using the same rule as contact creation.
- If the saved name equals the original, show no restore action.
- `Restore` updates the name immediately after confirmation or directly if the action is already explicit.

Component reuse:

- Extract the existing profile `EditCallsignDialog` into a shared dialog component, or add a separate `EditContactNameDialog`.
- Prefer a shared `NameEditDialog` with a `title` and `helper` parameter so the two screens do not drift.

### B. Chat three-dot menu

`ChatHeader`

- Add a third menu item: `Remove contact`.
- Use a danger tint and `SynaGlyphKind.DeleteSweep`.
- Keep `Track on map` and `Peer details`.
- Only show `Peer details` when the callback is available.

`ChatViewModel`

- Store `ContactRepository` as a private field.
- Add:

  ```kotlin
  fun removeFriend(onDone: () -> Unit)
  ```

- Run `contacts.deleteFriend(friendId)` in `viewModelScope`.
- Expose a `removeError` state for failures.
- On success call `onDone`.

`ChatScreen`

- Add state for the remove confirmation dialog.
- On confirm:
  1. Stop and release the audio player.
  2. Reset audio state.
  3. Call `vm.removeFriend { onBack() }`.
- Keep the chat screen visible until the repository call succeeds.
- Show the repository error inside the dialog if it fails.

Confirmation dialog:

```text
Remove {name}?

This removes {name} from this device. They won't be notified.
They can still send messages, but you won't receive them.
Your local chat history with them will be deleted.
```

Buttons:

- `Remove` in danger color
- `Cancel`

Do not use the word block. Do not imply the other phone is changed.

### C. Mock chat Peer Details

Root cause: `MockChatScreen` passes an empty callback, so the existing menu item is a no-op.

Preferred fix:

- Add a debug-only `MockPeerDetailsDialog` or `MockPeerDetailsScreen` driven by `DebugFixtures.mina`.
- Show:
  - Name
  - Short peer ID
  - Mock presence
  - Note: `Debug mock contact. No network or Room data is used.`
- In `MockChatScreen`, set `onOpenPeerDetails = { showMockPeerDetails = true }`.

Alternative if the mock detail screen is not worth the code:

- Pass a nullable callback and hide `Peer details` in mock mode.
- This is worse because it removes a visible menu item the user is trying to test.

## Delete edge cases to state in the UI or tests

- The other person keeps their account, contact row, and message history.
- Their messages after removal are dropped locally without an acknowledgement.
- Their app may keep retrying or show the peer as unavailable.
- The removed person can scan the QR again and pair again. Removal is not a block.
- Removing while the peer is connected closes the session through the trust flow.
- Removing while offline has the same local result; the other side learns nothing.
- Re-pairing creates a fresh contact and does not restore deleted local history.
- The removal must not delete the local user's own profile or identity.

## Tests

### Core data

- Migration 7 to 8 backfills `original_display_name`.
- New contacts store original and display names.
- `renameFriend` changes only the alias.
- `restoreFriendName` restores the original.
- Invalid or blank names are rejected.
- Deleting a friend removes messages, attachments, delivery rows, and location rows through cascade.

### UI and view models

- `PeerDetailsViewModel.rename` updates the contact name.
- `PeerDetailsViewModel.restoreOriginalName` updates the name and clears the restore state.
- `ChatViewModel.removeFriend` calls the repository and invokes `onDone`.
- Remove failure keeps the screen open and shows an error.

### Manual

- Rename a contact, check the chat header and sender label.
- Restore the original name.
- Remove a contact from the chat menu.
- Confirm the app returns Home and the chat is gone from Chats.
- Verify the other phone is not notified and messages stop arriving.
- Open Peer Details in the mock chat and confirm the debug detail appears.

## Out of scope

- Remote `Unfriend` or `Block` wire messages.
- A local blocklist.
- Deleting a contact from Peer Details. The requested entry point is the chat three-dot menu.
- Renaming a contact from the contact list. The requested entry point is Peer Details.

## Implementation order

1. Schema migration and `Friend` / `FriendEntity` model changes.
2. Repository rename and restore methods plus tests.
3. Peer Details edit and restore UI.
4. Chat menu removal action and confirmation.
5. Mock chat Peer Details.
6. Full build, unit tests, lint, and two-device/manual checks.
