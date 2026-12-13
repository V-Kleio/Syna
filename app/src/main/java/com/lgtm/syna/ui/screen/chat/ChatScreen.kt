package com.lgtm.syna.ui.screen.chat

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.data.model.Attachment
import com.lgtm.core.data.model.AttachmentKind
import com.lgtm.core.data.model.AttachmentPolicy
import com.lgtm.core.data.model.AttachmentStatus
import com.lgtm.core.data.model.AttachmentUpload
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.CameraCaptureDialog
import com.lgtm.syna.ui.components.ChatBubble
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.PresenceDot
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.SynaState
import com.lgtm.syna.ui.components.SynaStateKind
import com.lgtm.syna.ui.components.replyAuthorName
import com.lgtm.syna.ui.components.replyPreviewText
import com.lgtm.syna.ui.media.AttachmentImageLoader
import com.lgtm.syna.ui.media.MediaViewer
import com.lgtm.syna.ui.media.MediaViewerItem
import com.lgtm.syna.ui.media.PhotoCompressor
import com.lgtm.syna.ui.media.PhotoDownloader
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealSend
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.Haptics
import com.lgtm.syna.ui.util.peerStateColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID

@Composable
fun ChatScreen(
    container: AppContainer,
    friendId: UUID,
    initialMessageId: String? = null,
    onBack: () -> Unit,
    onOpenPeerDetails: (PeerId) -> Unit = {},
) {
    val vm: ChatViewModel = viewModel(key = "chat-$friendId") {
        ChatViewModel(
            container.contacts,
            container.chat,
            container.attachments,
            container.deliveries,
            container.network,
            friendId,
        )
    }
    ChatScreenContent(
        vm = vm,
        friendId = friendId,
        initialMessageId = initialMessageId,
        onBack = onBack,
        onOpenPeerDetails = onOpenPeerDetails,
    )
}

/**
 * The real chat UI with an already-created view model. Production uses [ChatScreen];
 * the debug mock chat supplies in-memory repositories through this entry point.
 */
@Composable
internal fun ChatScreenContent(
    vm: ChatViewModel,
    friendId: UUID,
    initialMessageId: String? = null,
    onBack: () -> Unit,
    onOpenPeerDetails: (PeerId) -> Unit = {},
) {
    val messages by vm.messages.collectAsStateWithLifecycle()
    val threadLoaded by vm.threadLoaded.collectAsStateWithLifecycle()
    val deliveries by vm.deliveries.collectAsStateWithLifecycle()
    val friend by vm.friend.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val sendError by vm.sendError.collectAsStateWithLifecycle()
    val removeError by vm.removeError.collectAsStateWithLifecycle()

    val contact = friend
    val peer = contact?.activePeerId
    val state = peer?.let { peers[it] } ?: PeerState.LOST
    val name = contact?.friend?.displayName ?: vm.nameOf()

    val listState = rememberLazyListState()
    val haptics = Haptics.remember()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copiedAt by remember { mutableLongStateOf(0L) }
    var highlightId by remember(initialMessageId) { mutableStateOf(initialMessageId) }
    var didInitialScroll by remember(initialMessageId) { mutableStateOf(false) }
    var attachmentError by remember { mutableStateOf<String?>(null) }
    var audioPlayingId by remember { mutableStateOf<UUID?>(null) }
    var audioIsPlaying by remember { mutableStateOf(false) }
    var audioProgress by remember { mutableFloatStateOf(0f) }
    var audioPositionMs by remember { mutableLongStateOf(0L) }
    var audioDurationMs by remember { mutableLongStateOf(0L) }
    var audioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var chatSearchOpen by rememberSaveable { mutableStateOf(false) }
    var removeConfirmOpen by rememberSaveable { mutableStateOf(false) }
    var chatQuery by rememberSaveable { mutableStateOf("") }
    var chatMatch by rememberSaveable { mutableIntStateOf(0) }
    var viewerPhotoId by remember { mutableStateOf<UUID?>(null) }
    var replyingTo by remember { mutableStateOf<Message?>(null) }
    var actionMessage by remember { mutableStateOf<Message?>(null) }
    var cameraOpen by remember { mutableStateOf(false) }
    val messagesById = remember(messages) { messages.associateBy { it.messageId } }
    val imageLoader = remember(vm) {
        AttachmentImageLoader(readBytes = { attachmentId -> vm.attachmentBytes(attachmentId) })
    }
    DisposableEffect(imageLoader) {
        onDispose { imageLoader.clear() }
    }
    val viewerPhotos = remember(messages) {
        messages.flatMap { message ->
            message.attachments.mapNotNull { attachment ->
                if (attachment.kind == AttachmentKind.PHOTO &&
                    (attachment.status == AttachmentStatus.SENT ||
                        attachment.status == AttachmentStatus.DELIVERED ||
                        attachment.status == AttachmentStatus.RECEIVED)
                ) {
                    MediaViewerItem(attachment = attachment, sentAtMs = message.sentAtMs)
                } else {
                    null
                }
            }
        }
    }
    val visibleMessages = if (chatSearchOpen && chatQuery.isNotBlank()) {
        messages.filter { it.bodyText.contains(chatQuery.trim(), ignoreCase = true) }
    } else {
        messages
    }
    val currentMatchId = if (chatSearchOpen && chatQuery.isNotBlank()) {
        visibleMessages.getOrNull(chatMatch)?.messageId
    } else {
        null
    }

    LaunchedEffect(chatQuery, visibleMessages.size) {
        chatMatch = if (visibleMessages.isEmpty()) 0 else chatMatch.coerceIn(0, visibleMessages.lastIndex)
    }
    LaunchedEffect(chatSearchOpen, chatQuery) {
        if (chatSearchOpen && chatQuery.isNotBlank() && visibleMessages.isNotEmpty()) {
            chatMatch = 0
            listState.scrollToItem(0)
        }
    }

    fun moveMatch(delta: Int) {
        val last = visibleMessages.lastIndex
        if (last < 0) return
        val next = (chatMatch + delta).coerceIn(0, last)
        if (next == chatMatch) return
        chatMatch = next
        scope.launch { listState.animateScrollToItem(next) }
    }

    fun focusMessage(messageId: UUID) {
        val list = if (chatSearchOpen && chatQuery.isNotBlank()) visibleMessages else messages
        val index = list.indexOfFirst { it.messageId == messageId }
        if (index < 0) return
        highlightId = messageId.toString()
        scope.launch { listState.scrollToItem(index) }
        scope.launch {
            delay(1_800)
            if (highlightId == messageId.toString()) highlightId = null
        }
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            cameraOpen = true
        } else {
            attachmentError = "Camera permission is needed to take a photo"
        }
    }

    fun openCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            cameraOpen = true
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                attachmentError = null
                withContext(Dispatchers.IO) {
                    runCatching {
                        require(uris.size <= AttachmentPolicy.MAX_FILES_PER_MESSAGE) {
                            "Attach at most ${AttachmentPolicy.MAX_FILES_PER_MESSAGE} files per message"
                        }
                        val picked = uris.map { uri -> readPickedFile(context, uri).getOrThrow() }
                        require(picked.sumOf { it.bytes.size.toLong() } <= AttachmentPolicy.MAX_TOTAL_BYTES_PER_MESSAGE) {
                            "The selected files are too large together"
                        }
                        picked
                    }
                }.fold(
                    onSuccess = { picked ->
                        vm.attachMany(picked.map { AttachmentUpload(it.name, it.mimeType, it.bytes) })
                    },
                    onFailure = { failure ->
                        attachmentError = failure.message?.takeIf { it.isNotBlank() }
                            ?: "Could not read those files"
                    },
                )
            }
        }
    }

    fun openAttachment(attachment: Attachment) {
        scope.launch {
            attachmentError = null
            val bytes = withContext(Dispatchers.IO) { vm.attachmentBytes(attachment.id) }
            if (bytes == null) {
                attachmentError = "File is not complete yet"
                return@launch
            }
            runCatching {
                withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "attachments").apply { mkdirs() }
                    val safeName = attachment.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    val file = File(dir, "${attachment.id}_$safeName").apply { writeBytes(bytes) }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    val intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, attachment.mimeType)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(Intent.createChooser(intent, "Open file"))
                }
            }.onFailure { failure ->
                attachmentError = if (failure is ActivityNotFoundException) {
                    "No app can open this file"
                } else {
                    failure.message?.takeIf { it.isNotBlank() } ?: "Could not open file"
                }
            }
        }
    }

    fun toggleAudio(attachment: Attachment) {
        val current = audioPlayer
        if (audioPlayingId == attachment.id && current != null) {
            if (current.isPlaying) {
                current.pause()
                audioIsPlaying = false
                audioPositionMs = current.currentPosition.toLong()
            } else {
                current.start()
                audioIsPlaying = true
            }
            return
        }
        current?.release()
        audioPlayer = null
        audioPlayingId = null
        audioIsPlaying = false
        audioProgress = 0f
        audioPositionMs = 0L
        audioDurationMs = 0L
        scope.launch {
            attachmentError = null
            val bytes = withContext(Dispatchers.IO) { vm.attachmentBytes(attachment.id) }
            if (bytes == null) {
                attachmentError = "File is not complete yet"
                return@launch
            }
            runCatching {
                withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "voice").apply { mkdirs() }
                    val file = File(dir, "${attachment.id}.m4a").apply { writeBytes(bytes) }
                    val player = MediaPlayer()
                    player.setDataSource(file.absolutePath)
                    player.prepare()
                    player
                }
            }.fold(
                onSuccess = { player ->
                    player.setOnCompletionListener {
                        audioIsPlaying = false
                        audioPositionMs = 0L
                        audioDurationMs = 0L
                        it.release()
                        if (audioPlayer === it) {
                            audioPlayer = null
                            audioPlayingId = null
                            audioProgress = 0f
                        }
                    }
                    player.setOnErrorListener { it, _, _ ->
                        audioIsPlaying = false
                        audioPositionMs = 0L
                        audioDurationMs = 0L
                        it.release()
                        if (audioPlayer === it) {
                            audioPlayer = null
                            audioPlayingId = null
                            audioProgress = 0f
                        }
                        attachmentError = "Could not play this voice note"
                        true
                    }
                    audioPlayer = player
                    audioPlayingId = attachment.id
                    audioIsPlaying = true
                    audioProgress = 0f
                    audioPositionMs = 0L
                    audioDurationMs = player.duration.toLong().coerceAtLeast(0L)
                    player.start()
                },
                onFailure = { failure ->
                    attachmentError = failure.message?.takeIf { it.isNotBlank() }
                        ?: "Could not play this voice note"
                },
            )
        }
    }

    fun seekAudio(fraction: Float) {
        val player = audioPlayer ?: return
        val duration = player.duration
        if (duration <= 0) return
        val clamped = fraction.coerceIn(0f, 1f)
        player.seekTo((duration * clamped).toInt())
        audioProgress = clamped
        audioPositionMs = player.currentPosition.toLong()
    }

    LaunchedEffect(audioPlayingId) {
        while (audioPlayingId != null) {
            val player = audioPlayer ?: break
            val duration = player.duration
            if (duration > 0) {
                audioProgress = player.currentPosition.toFloat() / duration
                audioPositionMs = player.currentPosition.toLong()
                audioDurationMs = duration.toLong()
            }
            delay(200)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioPlayer?.release()
            audioPlayer = null
        }
    }

    LaunchedEffect(messages, initialMessageId, threadLoaded) {
        if (didInitialScroll || initialMessageId == null || !threadLoaded) return@LaunchedEffect
        val index = messages.indexOfFirst { it.messageId.toString() == initialMessageId }
        if (index < 0) {
            // The matched message is gone; open the thread at the latest message.
            if (messages.isNotEmpty()) {
                listState.scrollToItem(messages.lastIndex)
                didInitialScroll = true
            }
            return@LaunchedEffect
        }
        // Land directly on the match. A long animated scroll makes a search result
        // feel like it is running away before the highlighted message appears.
        listState.scrollToItem(index)
        didInitialScroll = true
        delay(1_800)
        highlightId = null
    }

    LaunchedEffect(copiedAt) {
        if (copiedAt != 0L) {
            delay(1600)
            copiedAt = 0L
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        ChatHeader(
            name = name,
            state = state,
            searchOpen = chatSearchOpen,
            onBack = onBack,
            onSearch = {
                chatSearchOpen = !chatSearchOpen
                chatMatch = 0
                if (!chatSearchOpen) chatQuery = ""
            },
            onOpenPeerDetails = { peer?.let(onOpenPeerDetails) },
            onRemove = { removeConfirmOpen = true },
        )

        if (chatSearchOpen) {
            val queryActive = chatQuery.isNotBlank()
            ChatSearchBar(
                query = chatQuery,
                current = if (!queryActive || visibleMessages.isEmpty()) 0 else chatMatch + 1,
                total = if (queryActive) visibleMessages.size else 0,
                onQueryChange = {
                    chatQuery = it
                    chatMatch = 0
                },
                onPrevious = { moveMatch(-1) },
                onNext = { moveMatch(1) },
                onClose = {
                    chatSearchOpen = false
                    chatQuery = ""
                    chatMatch = 0
                },
            )
        }

        if (chatSearchOpen && chatQuery.isNotBlank()) {
            Text(
                text = when {
                    visibleMessages.isEmpty() -> "No messages matched"
                    visibleMessages.size == 1 -> "1 message matched"
                    else -> "${visibleMessages.size} messages matched"
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                style = SynaType.Caption,
                color = SynaTextLo,
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!threadLoaded) {
                    // Room has not emitted yet; keep the first frame blank instead of flashing empty.
                } else if (messages.isEmpty()) {
                    item(key = "empty-timeline") {
                        SynaState(
                            kind = SynaStateKind.Empty,
                            title = "No messages yet",
                            body = "Messages you exchange with this node stay on this device.",
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                } else if (chatSearchOpen && chatQuery.isNotBlank() && visibleMessages.isEmpty()) {
                    item(key = "empty-search") {
                        SynaState(
                            kind = SynaStateKind.Empty,
                            title = "No matches",
                            body = "No message in this chat contains “${chatQuery.trim()}”.",
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }

                items(visibleMessages, key = { it.messageId }) { message ->
                    val fromMe = message.direction == MessageDirection.OUT
                    ChatBubble(
                        text = if (message.attachments.isEmpty()) message.bodyText else "",
                        fromMe = fromMe,
                        deliveryStatus = deliveryStatusFor(message, deliveries),
                        timeLabel = Format.clockTime(message.createdAtMs),
                        attachments = message.attachments,
                        imageLoader = imageLoader,
                        onPhotoClick = { attachment -> viewerPhotoId = attachment.id },
                        replyToMessageId = message.replyToMessageId,
                        replyToMessage = message.replyToMessageId?.let(messagesById::get),
                        peerName = name,
                        onReplyClick = {
                            message.replyToMessageId?.let(::focusMessage)
                        },
                        onSwipeReply = {
                            replyingTo = message
                            haptics.tap()
                        },
                        audioPlayingId = audioPlayingId,
                        audioIsPlaying = audioIsPlaying,
                        audioProgress = audioProgress,
                        audioPositionMs = audioPositionMs,
                        audioDurationMs = audioDurationMs,
                        onAudioSeek = { fraction -> seekAudio(fraction) },
                        onAudioToggle = { toggleAudio(it) },
                        onAttachmentClick = { attachment ->
                            if (attachment.status == AttachmentStatus.SENT ||
                                attachment.status == AttachmentStatus.DELIVERED ||
                                attachment.status == AttachmentStatus.RECEIVED
                            ) {
                                openAttachment(attachment)
                            }
                        },
                        onLongPress = {
                            actionMessage = message
                            haptics.tap()
                        },
                        highlighted = message.messageId.toString() == highlightId ||
                            message.messageId == currentMatchId,
                    )
                }
            }

            val showJump by remember(listState) {
                derivedStateOf {
                    val info = listState.layoutInfo
                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                    info.totalItemsCount > 0 && lastVisible < info.totalItemsCount - 1
                }
            }
            if (showJump) {
                ScrollToBottomButton(
                    onClick = {
                        scope.launch {
                            val last = listState.layoutInfo.totalItemsCount - 1
                            if (last >= 0) {
                                listState.animateScrollToItem(last)
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp),
                )
            }
            if (copiedAt != 0L) {
                CopiedChip(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                )
            }
        }

        val visibleError = attachmentError ?: sendError
        if (visibleError != null) {
            Text(
                text = visibleError,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                style = SynaType.Caption,
                color = SynaDanger,
            )
        }

        ChatComposer(
            replyTo = replyingTo,
            peerName = name,
            onCancelReply = { replyingTo = null },
            onSend = { text, replyToId ->
                haptics.tap()
                vm.send(text, replyToId)
                replyingTo = null
            },
            onPickAttachment = { picker.launch(AttachmentPolicy.acceptedMimeTypes.toTypedArray()) },
            onOpenCamera = { openCamera() },
            onVoice = { bytes, _ ->
                replyingTo = null
                vm.attach("Voice note.m4a", "audio/mp4", bytes)
            },
        )
    }

    LaunchedEffect(messages.size, initialMessageId) {
        // A search result must stay on the matched message. The initial-focus effect
        // handles that case; this bottom-follow effect is only for a normal chat open.
        if (messages.isEmpty() || initialMessageId != null) return@LaunchedEffect
        listState.animateScrollToItem(messages.lastIndex)
    }

    if (removeConfirmOpen) {
        AlertDialog(
            onDismissRequest = { removeConfirmOpen = false },
            modifier = Modifier.width(340.dp),
            containerColor = SynaSurfaceHigh,
            title = { Text("Remove ${name}?", style = SynaType.Title, color = SynaTextHi) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This removes ${name} from this device. They won't be notified. " +
                            "They can still send messages, but you won't receive them. " +
                            "Your local chat history with them will be deleted.",
                        style = SynaType.Body,
                        color = SynaTextLo,
                    )
                    removeError?.let { message ->
                        Text(message, style = SynaType.Caption, color = SynaDanger)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        audioPlayer?.release()
                        audioPlayer = null
                        audioPlayingId = null
                        audioIsPlaying = false
                        audioProgress = 0f
                        audioPositionMs = 0L
                        audioDurationMs = 0L
                        vm.removeFriend { onBack() }
                    },
                ) {
                    Text("Remove", color = SynaDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeConfirmOpen = false }) {
                    Text("Cancel", color = SynaTextLo)
                }
            },
        )
    }

    if (cameraOpen) {
        CameraCaptureDialog(
            onDismiss = { cameraOpen = false },
            onCaptured = { bytes ->
                cameraOpen = false
                replyingTo = null
                scope.launch {
                    val compressed = withContext(Dispatchers.IO) {
                        PhotoCompressor.compressJpeg(bytes)?.takeIf { it.size < bytes.size } ?: bytes
                    }
                    vm.attach("Photo ${System.currentTimeMillis()}.jpg", "image/jpeg", compressed)
                }
            },
        )
    }

    actionMessage?.let { message ->
        MessageActionsDialog(
            message = message,
            peerName = name,
            onReply = {
                replyingTo = message
                actionMessage = null
            },
            onCopy = {
                clipboard.setText(AnnotatedString(message.bodyText))
                copiedAt = System.currentTimeMillis()
                actionMessage = null
            },
            onDismiss = { actionMessage = null },
        )
    }

    LaunchedEffect(viewerPhotoId, viewerPhotos) {
        val selected = viewerPhotoId
        if (selected != null && viewerPhotos.none { it.attachment.id == selected }) {
            viewerPhotoId = null
        }
    }
    viewerPhotoId?.let { selectedId ->
        if (viewerPhotos.any { it.attachment.id == selectedId }) {
            MediaViewer(
                images = viewerPhotos,
                initialId = selectedId,
                loader = imageLoader,
                onDownload = { item ->
                    val bytes = withContext(Dispatchers.IO) {
                        vm.attachmentBytes(item.attachment.id)
                    }
                    if (bytes == null) {
                        "Photo is not complete yet"
                    } else {
                        PhotoDownloader.save(
                            context = context,
                            fileName = item.attachment.fileName,
                            mimeType = item.attachment.mimeType,
                            bytes = bytes,
                        ).fold(
                            onSuccess = { null },
                            onFailure = { failure ->
                                failure.message?.takeIf { it.isNotBlank() } ?: "Could not save photo"
                            },
                        )
                    }
                },
                onClose = { viewerPhotoId = null },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun ChatHeader(
    name: String,
    state: PeerState,
    searchOpen: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenPeerDetails: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(
                kind = SynaGlyphKind.ArrowBack,
                label = "Back",
                onClick = onBack,
            )
            Spacer(Modifier.width(4.dp))
            Box {
                InitialsAvatar(
                    name = name,
                    size = 40.dp,
                    background = SynaSurfaceHigh,
                    contentColor = SynaTextHi,
                    ring = SynaHairlineSoft,
                    ringWidth = 1.dp,
                )
                PresenceDot(
                    state = state,
                    modifier = Modifier.align(Alignment.BottomEnd),
                    size = 10.dp,
                    shape = CircleShape,
                    color = peerStateColor(state),
                    ring = SynaBg,
                    ringWidth = 2.dp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenPeerDetails)
                    .padding(vertical = 4.dp)
                    .semantics { contentDescription = "Open peer details" },
            ) {
                Text(
                    text = name,
                    style = SynaType.Title.copy(fontSize = 18.sp, lineHeight = 22.sp),
                    color = SynaTextHi,
                    maxLines = 1,
                )
            }
            if (!searchOpen) {
                Box {
                    CircleIconButton(
                        kind = SynaGlyphKind.Search,
                        label = "Search this chat",
                        onClick = onSearch,
                    )
                }
            }
            Box {
                CircleIconButton(
                    kind = SynaGlyphKind.MoreVert,
                    label = "Thread settings",
                    onClick = { menuOpen = true },
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.width(192.dp),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = SynaSurfaceHigh,
                    tonalElevation = 0.dp,
                    shadowElevation = 8.dp,
                ) {
                    MenuRow(
                        label = "Peer details",
                        kind = SynaGlyphKind.User,
                        tint = SynaTextHi,
                        onClick = {
                            menuOpen = false
                            onOpenPeerDetails()
                        },
                    )
                    MenuRow(
                        label = "Remove contact",
                        kind = SynaGlyphKind.DeleteSweep,
                        tint = SynaDanger,
                        textColor = SynaDanger,
                        onClick = {
                            menuOpen = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatSearchBar(
    query: String,
    current: Int,
    total: Int,
    onQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SynaSurface)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SynaGlyph(SynaGlyphKind.Search, size = 16.dp, tint = SynaTextLo)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search this chat",
                        style = SynaType.Body,
                        color = SynaTextLo.copy(alpha = 0.55f),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = SynaType.Body.copy(color = SynaTextHi),
                    cursorBrush = SolidColor(SynaGlowBright),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                )
            }
            if (total > 0) {
                Text(
                    text = "$current/$total",
                    style = SynaType.MonoMeta,
                    color = SynaTextLo,
                    maxLines = 1,
                )
                ChatSearchArrow(
                    up = true,
                    enabled = current > 1,
                    description = "Previous match",
                    onClick = onPrevious,
                )
                ChatSearchArrow(
                    up = false,
                    enabled = current < total,
                    description = "Next match",
                    onClick = onNext,
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") }
                        .semantics { contentDescription = "Clear search" },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.Close, size = 14.dp, tint = SynaTextLo)
                }
            }
        }
        TextButton(
            onClick = onClose,
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.semantics { contentDescription = "Close chat search" },
        ) {
            Text("Cancel", style = SynaType.Label, color = SynaTextHi)
        }
    }
}

@Composable
private fun ChatSearchArrow(
    up: Boolean,
    enabled: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(
            kind = SynaGlyphKind.ArrowForward,
            size = 15.dp,
            tint = if (enabled) SynaTextHi else SynaTextLo.copy(alpha = 0.35f),
            modifier = Modifier.rotate(if (up) -90f else 90f),
        )
    }
}

@Composable
private fun MenuRow(
    label: String,
    kind: SynaGlyphKind,
    tint: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    textColor: Color = SynaTextHi,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = SynaType.Body,
                color = if (enabled) textColor else textColor.copy(alpha = 0.45f),
            )
        },
        onClick = onClick,
        enabled = enabled,
        leadingIcon = {
            SynaGlyph(
                kind = kind,
                size = 18.dp,
                tint = if (enabled) tint else tint.copy(alpha = 0.45f),
            )
        },
    )
}

@Composable
private fun CircleIconButton(
    kind: SynaGlyphKind,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(kind, size = 20.dp, tint = SynaTextHi)
    }
}

// ---------------------------------------------------------------------------
// File picking
// ---------------------------------------------------------------------------

private data class PickedFile(val name: String, val mimeType: String, val bytes: ByteArray)

private fun readPickedFile(context: Context, uri: Uri): Result<PickedFile> = runCatching {
    val resolver = context.contentResolver
    var name: String? = null
    var declaredSize: Long? = null
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) name = cursor.getString(nameIndex)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) declaredSize = cursor.getLong(sizeIndex)
            }
        }
    val displayName = name?.takeIf { it.isNotBlank() } ?: "attachment"
    val mime = resolver.getType(uri)?.substringBefore(';')?.lowercase()
        ?: MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(displayName.substringAfterLast('.', "").lowercase())
        ?: throw IllegalArgumentException("Unsupported file type")
    val limit = AttachmentPolicy.limitFor(mime)
        ?: throw IllegalArgumentException("Unsupported file type")
    if (declaredSize != null && declaredSize > limit) {
        throw IllegalArgumentException(
            "File is too large. The limit for this type is ${limit / (1024 * 1024)} MB.",
        )
    }
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) {
                throw IllegalArgumentException(
                    "File is too large. The limit for this type is ${limit / (1024 * 1024)} MB.",
                )
            }
            output.write(buffer, 0, read)
        }
        output.toByteArray()
    } ?: throw IllegalArgumentException("Could not read that file")
    val compressed = if (mime == "image/jpeg") {
        PhotoCompressor.compressJpeg(bytes)?.takeIf { it.size < bytes.size }
    } else {
        null
    }
    val finalBytes = compressed ?: bytes
    AttachmentPolicy.requireValid(displayName, mime, finalBytes)
    PickedFile(displayName, mime, finalBytes)
}

// ---------------------------------------------------------------------------
// Stream pieces
// ---------------------------------------------------------------------------

@Composable
private fun ScrollToBottomButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(SynaSurfaceHigh)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Scroll to latest message" },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(
            kind = SynaGlyphKind.ChevronRight,
            size = 20.dp,
            tint = SynaTextHi,
            modifier = Modifier.rotate(90f),
        )
    }
}

@Composable
private fun CopiedChip(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SynaSurfaceHigh)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SynaGlyph(SynaGlyphKind.CheckCircle, size = 14.dp, tint = SynaGlowBright)
        Text(
            text = "Copied",
            style = SynaType.Caption,
            color = SynaTextHi,
        )
    }
}

// ---------------------------------------------------------------------------
// Composer
// ---------------------------------------------------------------------------

@Composable
private fun ChatComposer(
    replyTo: Message?,
    peerName: String,
    onCancelReply: () -> Unit,
    onSend: (String, UUID?) -> Unit,
    onPickAttachment: () -> Unit,
    onOpenCamera: () -> Unit,
    onVoice: (ByteArray, Long) -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val recorder = remember { VoiceRecorder(context) }
    var text by rememberSaveable { mutableStateOf("") }
    var recording by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var recordingMs by remember { mutableLongStateOf(0L) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val canSend = text.isNotBlank()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        micGranted = granted
        if (!granted) voiceError = "Microphone permission is needed for voice notes"
    }

    DisposableEffect(Unit) {
        onDispose { recorder.cancel() }
    }

    fun submit() {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        onSend(trimmed, replyTo?.messageId)
        text = ""
    }

    fun startRecording() {
        if (recording) return
        voiceError = null
        if (!micGranted || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        recorder.start().fold(
            onSuccess = {
                focusManager.clearFocus()
                recording = true
                paused = false
                recordingMs = 0L
            },
            onFailure = { voiceError = it.message ?: "Could not start recording" },
        )
    }

    fun finishRecording(send: Boolean) {
        if (!recording) return
        recording = false
        paused = false
        if (!send) {
            recorder.cancel()
            recordingMs = 0L
            return
        }
        recorder.stop().fold(
            onSuccess = { clip -> onVoice(clip.bytes, clip.durationMs) },
            onFailure = { voiceError = it.message ?: "Could not save the voice note" },
        )
        recordingMs = 0L
    }

    fun togglePause() {
        if (!recording) return
        if (paused) {
            recorder.resume().fold(
                onSuccess = { paused = false },
                onFailure = { voiceError = it.message ?: "Could not resume recording" },
            )
        } else {
            recorder.pause().fold(
                onSuccess = {
                    recordingMs = recorder.elapsedMs()
                    paused = true
                },
                onFailure = { voiceError = it.message ?: "Could not pause recording" },
            )
        }
    }

    LaunchedEffect(recording, paused) {
        if (!recording || paused) return@LaunchedEffect
        while (recording) {
            recordingMs = recorder.elapsedMs()
            if (recordingMs >= 60_000L) {
                finishRecording(send = true)
                break
            }
            delay(100)
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg.copy(alpha = 0.95f)),
    ) {
        voiceError?.let { message ->
            Text(
                text = message,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                style = SynaType.Caption,
                color = SynaDanger,
            )
        }

        if (recording) {
            val pulse = rememberInfiniteTransition(label = "recordingPulse")
            val animatedScale by pulse.animateFloat(
                initialValue = 1f,
                targetValue = 1.18f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "recordingDotScale",
            )
            val animatedAlpha by pulse.animateFloat(
                initialValue = 0.65f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "recordingDotAlpha",
            )
            val dotScale = if (paused) 1f else animatedScale
            val dotAlpha = if (paused) 0.6f else animatedAlpha
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                                alpha = dotAlpha
                            }
                            .background(if (paused) SynaTextLo else SynaDanger, CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (paused) "Paused" else "Recording",
                        modifier = Modifier.weight(1f),
                        style = SynaType.Caption,
                        color = if (paused) SynaTextLo else SynaTextHi,
                    )
                    Text(
                        text = "${recordingClock(recordingMs)} / 01:00",
                        style = SynaType.Caption,
                        color = SynaTextLo,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(SynaHairlineSoft),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth((recordingMs / 60_000f).coerceIn(0f, 1f))
                            .height(2.dp)
                            .background(if (paused) SynaTextLo else SynaGlowBright),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(SynaSurface)
                        .padding(start = 6.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { finishRecording(send = false) }
                            .semantics { contentDescription = "Discard voice note" },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Box(
                            Modifier.size(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SynaGlyph(
                                kind = SynaGlyphKind.DeleteSweep,
                                size = 19.dp,
                                tint = SynaTextLo,
                            )
                        }
                    }
                    Box(
                        Modifier
                            .weight(3f)
                            .fillMaxHeight()
                            .clickable(onClick = ::togglePause)
                            .semantics {
                                contentDescription = if (paused) "Resume recording" else "Pause recording"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            SynaGlyph(
                                kind = if (paused) SynaGlyphKind.Play else SynaGlyphKind.Pause,
                                size = 18.dp,
                                tint = SynaGlowBright,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (paused) "Resume" else "Pause",
                                style = SynaType.Label,
                                color = SynaTextHi,
                            )
                        }
                    }
                    Box(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SynaTealSend)
                                .clickable { finishRecording(send = true) }
                                .semantics { contentDescription = "Send voice note" },
                            contentAlignment = Alignment.Center,
                        ) {
                            SynaGlyph(
                                kind = SynaGlyphKind.SendUp,
                                size = 18.dp,
                                tint = SynaOnGlow,
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp, max = 190.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(SynaSurface)
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    if (replyTo != null) {
                        ComposerReplyPreview(
                            message = replyTo,
                            peerName = peerName,
                            onCancel = onCancelReply,
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp),
                        ) {
                            if (text.isEmpty()) {
                                Text(
                                    text = "Message",
                                    style = SynaType.Body,
                                    color = SynaTextLo.copy(alpha = 0.5f),
                                )
                            }
                            BasicTextField(
                                value = text,
                                onValueChange = { text = it.take(Outgoing.Chat.MAX_CHAT_CHARS) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = SynaType.Body.copy(color = SynaTextHi),
                                cursorBrush = SolidColor(SynaGlowBright),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onPickAttachment)
                                .semantics { contentDescription = "Attach a file" },
                            contentAlignment = Alignment.Center,
                        ) {
                            SynaGlyph(SynaGlyphKind.Attach, size = 20.dp, tint = SynaTextLo)
                        }
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenCamera)
                                .semantics { contentDescription = "Take a photo" },
                            contentAlignment = Alignment.Center,
                        ) {
                            SynaGlyph(SynaGlyphKind.Camera, size = 20.dp, tint = SynaTextLo)
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Box(Modifier.padding(bottom = 6.dp)) {
                    ComposerAction(
                        canSend = canSend,
                        onSend = { submit() },
                        onStartVoice = { startRecording() },
                    )
                }
            }
        }
    }
}

@Composable
private fun ComposerReplyPreview(
    message: Message,
    peerName: String,
    onCancel: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, top = 2.dp, bottom = 2.dp, end = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(2.dp)
                .height(30.dp)
                .background(SynaGlowBright, RoundedCornerShape(1.dp)),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = replyAuthorName(message, peerName, fromMe = false),
                style = SynaType.Label,
                color = SynaGlowBright,
                maxLines = 1,
            )
            Text(
                text = replyPreviewText(message),
                style = SynaType.Caption,
                color = SynaTextLo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = onCancel)
                .semantics { contentDescription = "Cancel reply" },
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(SynaGlyphKind.Close, size = 15.dp, tint = SynaTextLo)
        }
    }
}

@Composable
private fun ComposerAction(
    canSend: Boolean,
    onSend: () -> Unit,
    onStartVoice: () -> Unit,
) {
    val action = if (canSend) onSend else onStartVoice
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(SynaTealSend)
            .clickable(onClick = action)
            .semantics {
                contentDescription = if (canSend) "Send message" else "Record a voice note"
            },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(
            kind = if (canSend) SynaGlyphKind.SendUp else SynaGlyphKind.Mic,
            size = 18.dp,
            tint = SynaOnGlow,
        )
    }
}

private fun recordingClock(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", seconds / 60L, seconds % 60L)
}
