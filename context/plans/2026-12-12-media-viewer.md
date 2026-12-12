# Media Viewer Plan

Status: implementation on `feat/media-viewer`.

## Scope

Add inline photo previews to chat bubbles and a full-screen image viewer with swipe, zoom and pan.
Keep the work inside `:app`; do not change `core/data`, `core/network` or the Room schema.

## Product rules

- Photos are previewed only after the attachment is complete:
  `SENT`, `DELIVERED` or `RECEIVED`.
- Pending and receiving photos keep the existing progress row.
- Tapping a completed photo opens the viewer at that image.
- The viewer supports horizontal swiping between all completed photos in the chat.
- Double tap zooms to 2.5x; dragging pans while zoomed. Horizontal swiping is disabled while zoomed.
- Documents and audio keep their existing behaviour.
- No video, no gallery in Peer Details, no new image library.

## Architecture

### 1. `AttachmentImageLoader`

`app/src/main/java/com/lgtm/syna/ui/media/AttachmentImageLoader.kt`

- Reads attachment bytes through the existing `ChatViewModel.attachmentBytes()` path.
- Decodes sampled bitmaps with `BitmapFactory` on `Dispatchers.IO`.
- Thumbnail target: 720 px maximum dimension, 24 MB `LruCache`.
- Full viewer target: 2048 px maximum dimension, 32 MB `LruCache`.
- Pure `sampleSizeFor()` function for JVM testing.
- `clear()` releases both caches when the chat leaves composition.

### 2. `MediaViewer`

`app/src/main/java/com/lgtm/syna/ui/media/MediaViewer.kt`

- Full-screen `Dialog` with `usePlatformDefaultWidth = false`.
- Black canvas, close button, `current / total` counter and filename caption.
- `HorizontalPager` across the completed photo attachments.
- Loads the full-resolution (capped) bitmap through `AttachmentImageLoader`.
- Loading and error states are explicit.
- Double tap toggles zoom; drag pans only while zoomed.

### 3. Chat bubble preview

`ChatBubble.kt`

- Add optional `imageLoader` and `onPhotoClick`.
- Completed photos render a rounded 4:3 preview with `ContentScale.Crop`.
- Pending, receiving and failed photos continue through the existing file row.
- Images stay inside the bubble surface, with no nested card or icon tile.

### 4. Chat wiring

`ChatScreen.kt`

- Create one `AttachmentImageLoader` per chat with `remember(vm)` and clear it on dispose.
- Collect completed photo attachments from the current thread.
- Keep `onAttachmentClick` for documents and audio.
- Add `onPhotoClick` to open `MediaViewer` at the selected attachment.

## Follow-up adjustments

- Viewer top bar shows the message timestamp centered, with the close and
  download controls on opposite sides.
- Viewer bottom filename was removed; the footer only carries the zoom hint or
  a short save confirmation.
- Photo-only messages render as a full image with no chat bubble background or
  inner padding. The timestamp and delivery state remain below the image.
- The viewer downloads the original bytes into `Pictures/Syna` through
  `MediaStore`, without a storage permission on API 31+.

## Tests

- JVM test for `sampleSizeFor()`: exact, double, capped and invalid dimensions.
- Full app unit tests, debug assembly, lint and AndroidTest Kotlin compilation.
- Install on the available emulator and verify the APK starts.
- Do not run a two-phone test as part of this branch.

## Acceptance checklist

- [x] Photo bubbles render a real thumbnail.
- [x] Tapping a photo opens the viewer at that photo.
- [x] Build, lint and unit tests pass.
- [x] Large photos are sampled, not decoded at full resolution.
- [ ] Pending photos still show progress in a real transfer.
- [ ] Viewer swipes across multiple completed photos.
- [ ] Double-tap zoom and pan confirmed on a physical device.
- [ ] Back/close confirmed after the viewer was opened over a live chat.

## Verification notes

- Emulator `Resizable_Experimental` (API 35, 1080 x 2400) installed and launched.
- A generated 1200 x 900 JPEG was sent through the debug mock chat.
- Inline preview rendered as a rounded 4:3 image inside the outgoing bubble.
- Tapping it opened the full-screen viewer with `1 / 1`, filename and close control.
- The viewer uses the real attachment byte path and decoded the JPEG successfully.
- `adb shell input tap` could not reliably inject a double tap; the gesture is implemented but should be confirmed on a physical device.
- Multiple-photo swiping was not exercised because the mock chat had one photo.
