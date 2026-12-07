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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.data.model.Attachment
import com.lgtm.core.data.model.AttachmentPolicy
import com.lgtm.core.data.model.AttachmentStatus
import com.lgtm.core.data.model.AttachmentUpload
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.ChatBubble
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.PresenceDot
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.SynaState
import com.lgtm.syna.ui.components.SynaStateKind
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
import java.util.UUID

@Composable
fun ChatScreen(
    container: AppContainer,
    friendId: UUID,
    initialMessageId: String? = null,
    onBack: () -> Unit,
    onTrack: (UUID) -> Unit,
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
    val messages by vm.messages.collectAsStateWithLifecycle()
    val deliveries by vm.deliveries.collectAsStateWithLifecycle()
    val friend by vm.friend.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val sendError by vm.sendError.collectAsStateWithLifecycle()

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
    var audioProgress by remember { mutableFloatStateOf(0f) }
    var audioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var chatSearchOpen by rememberSaveable { mutableStateOf(false) }
    var chatQuery by rememberSaveable { mutableStateOf("") }
    val visibleMessages = if (chatSearchOpen && chatQuery.isNotBlank()) {
        messages.filter { it.bodyText.contains(chatQuery.trim(), ignoreCase = true) }
    } else {
        messages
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
            current.release()
            audioPlayer = null
            audioPlayingId = null
            audioProgress = 0f
            return
        }
        current?.release()
        audioPlayer = null
        audioPlayingId = null
        audioProgress = 0f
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
                        it.release()
                        if (audioPlayer === it) {
                            audioPlayer = null
                            audioPlayingId = null
                            audioProgress = 0f
                        }
                    }
                    player.setOnErrorListener { it, _, _ ->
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
                    player.start()
                },
                onFailure = { failure ->
                    attachmentError = failure.message?.takeIf { it.isNotBlank() }
                        ?: "Could not play this voice note"
                },
            )
        }
    }

    LaunchedEffect(audioPlayingId) {
        while (audioPlayingId != null) {
            val player = audioPlayer ?: break
            val duration = player.duration
            if (duration > 0) audioProgress = player.currentPosition.toFloat() / duration
            delay(200)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioPlayer?.release()
            audioPlayer = null
        }
    }

    LaunchedEffect(messages, initialMessageId) {
        if (didInitialScroll || initialMessageId == null) return@LaunchedEffect
        val index = messages.indexOfFirst { it.messageId.toString() == initialMessageId }
        if (index < 0) {
            // The matched message is gone; open the thread at the latest message.
            if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
            didInitialScroll = true
            return@LaunchedEffect
        }
        listState.animateScrollToItem(index)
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
            onBack = onBack,
            onSearch = {
                chatSearchOpen = !chatSearchOpen
                if (!chatSearchOpen) chatQuery = ""
            },
            onTrack = { onTrack(friendId) },
            onOpenPeerDetails = { peer?.let(onOpenPeerDetails) },
        )

        if (chatSearchOpen) {
            ChatSearchBar(
                query = chatQuery,
                onQueryChange = { chatQuery = it },
                onClose = {
                    chatSearchOpen = false
                    chatQuery = ""
                },
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (messages.isEmpty()) {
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
                        senderName = if (fromMe) null else vm.nameOf(),
                        deliveryStatus = deliveryStatusFor(message, deliveries),
                        timeLabel = Format.clockTime(message.createdAtMs),
                        attachments = message.attachments,
                        audioPlayingId = audioPlayingId,
                        audioProgress = audioProgress,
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
                            clipboard.setText(AnnotatedString(message.bodyText))
                            copiedAt = System.currentTimeMillis()
                            haptics.tap()
                        },
                        highlighted = message.messageId.toString() == highlightId ||
                            (chatSearchOpen && chatQuery.isNotBlank()),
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
            onSend = { text ->
                haptics.tap()
                vm.send(text)
            },
            onPickAttachment = { picker.launch(AttachmentPolicy.acceptedMimeTypes.toTypedArray()) },
            onVoice = { bytes, _ -> vm.attach("Voice note.m4a", "audio/mp4", bytes) },
        )
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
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
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onTrack: () -> Unit,
    onOpenPeerDetails: () -> Unit,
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
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = SynaType.Title.copy(fontSize = 18.sp, lineHeight = 22.sp),
                    color = SynaTextHi,
                    maxLines = 1,
                )
            }
            Box {
                CircleIconButton(
                    kind = SynaGlyphKind.Search,
                    label = "Search this chat",
                    onClick = onSearch,
                )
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
                        label = "Track on map",
                        kind = SynaGlyphKind.Compass,
                        tint = SynaGlowBright,
                        onClick = {
                            menuOpen = false
                            onTrack()
                        },
                    )
                    MenuRow(
                        label = "Peer details",
                        kind = SynaGlyphKind.User,
                        tint = SynaTextHi,
                        onClick = {
                            menuOpen = false
                            onOpenPeerDetails()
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
    onQueryChange: (String) -> Unit,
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
                .border(1.dp, SynaHairlineSoft, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SynaGlyph(SynaGlyphKind.Search, size = 16.dp, tint = SynaTextLo)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search this chat",
                        style = SynaType.Body,
                        color = SynaTextLo.copy(alpha = 0.6f),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = SynaType.Body.copy(color = SynaTextHi),
                    cursorBrush = SolidColor(SynaGlowBright),
                )
            }
        }
        CircleIconButton(
            kind = SynaGlyphKind.Close,
            label = "Close chat search",
            onClick = onClose,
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
    AttachmentPolicy.requireValid(displayName, mime, bytes)
    PickedFile(displayName, mime, bytes)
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
    onSend: (String) -> Unit,
    onPickAttachment: () -> Unit,
    onVoice: (ByteArray, Long) -> Unit,
) {
    val context = LocalContext.current
    val recorder = remember { VoiceRecorder(context) }
    var text by rememberSaveable { mutableStateOf("") }
    var recording by remember { mutableStateOf(false) }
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
        onSend(trimmed)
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
                recording = true
                recordingMs = 0L
            },
            onFailure = { voiceError = it.message ?: "Could not start recording" },
        )
    }

    fun finishRecording(send: Boolean) {
        if (!recording) return
        recording = false
        recorder.stop().fold(
            onSuccess = { clip -> if (send) onVoice(clip.bytes, clip.durationMs) },
            onFailure = { voiceError = it.message ?: "Could not save the voice note" },
        )
        recordingMs = 0L
    }

    LaunchedEffect(recording) {
        if (!recording) return@LaunchedEffect
        val started = android.os.SystemClock.elapsedRealtime()
        while (recording) {
            recordingMs = android.os.SystemClock.elapsedRealtime() - started
            if (recordingMs >= 60_000L) {
                finishRecording(send = true)
                break
            }
            kotlinx.coroutines.delay(100)
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg.copy(alpha = 0.95f)),
    ) {
        if (recording) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(8.dp).background(SynaDanger, CircleShape))
                Text(
                    text = "Recording ${recordingMs / 1000}s",
                    modifier = Modifier.weight(1f),
                    style = SynaType.Caption,
                    color = SynaTextHi,
                )
                Text(
                    text = "Cancel",
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { finishRecording(send = false) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    style = SynaType.Label,
                    color = SynaDanger,
                )
            }
        }
        voiceError?.let { message ->
            Text(
                text = message,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                style = SynaType.Caption,
                color = SynaDanger,
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPickAttachment)
                    .semantics { contentDescription = "Attach a file" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Attach, size = 20.dp, tint = SynaTextLo)
            }

            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp, max = 132.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SynaSurface)
                    .border(1.dp, SynaHairlineSoft, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (text.isEmpty()) {
                    Text(
                        text = "Message",
                        style = SynaType.Body,
                        color = SynaTextLo.copy(alpha = 0.6f),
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

            ComposerAction(
                canSend = canSend,
                recording = recording,
                onSend = { submit() },
                onPressVoice = { startRecording() },
                onReleaseVoice = { finishRecording(send = it) },
            )
        }
    }
}

@Composable
private fun ComposerAction(
    canSend: Boolean,
    recording: Boolean,
    onSend: () -> Unit,
    onPressVoice: () -> Unit,
    onReleaseVoice: (Boolean) -> Unit,
) {
    val voiceModifier = Modifier.pointerInput(canSend, recording) {
        detectTapGestures(
            onPress = {
                if (canSend || recording) return@detectTapGestures
                onPressVoice()
                val released = tryAwaitRelease()
                onReleaseVoice(released)
            },
        )
    }
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(SynaTealSend)
            .then(if (canSend) Modifier.clickable(onClick = onSend) else voiceModifier)
            .semantics {
                contentDescription = when {
                    canSend -> "Send message"
                    recording -> "Recording voice note, release to send"
                    else -> "Hold to record a voice note"
                }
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
