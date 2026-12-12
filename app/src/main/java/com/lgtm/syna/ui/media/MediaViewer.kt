package com.lgtm.syna.ui.media

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lgtm.core.data.model.Attachment
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface PhotoState {
    data object Loading : PhotoState
    data class Ready(val image: ImageBitmap) : PhotoState
    data object Failed : PhotoState
}

internal data class MediaViewerItem(
    val attachment: Attachment,
    val sentAtMs: Long,
)

/**
 * Full-screen image viewer for completed photo attachments in one chat.
 *
 * Swipe horizontally between photos. Double tap toggles zoom; drag pans while
 * zoomed. The pager is disabled while zoomed so a pan does not change pages.
 */
@Composable
internal fun MediaViewer(
    images: List<MediaViewerItem>,
    initialId: UUID,
    loader: AttachmentImageLoader,
    onDownload: suspend (MediaViewerItem) -> String?,
    onClose: () -> Unit,
) {
    if (images.isEmpty()) return
    val initialPage = images.indexOfFirst { it.attachment.id == initialId }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = initialPage) { images.size }
    val scope = rememberCoroutineScope()
    var zoomed by remember(pager.currentPage) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var downloadMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pager.currentPage) { downloadMessage = null }
    LaunchedEffect(downloadMessage) {
        if (downloadMessage != null) {
            delay(2_200)
            downloadMessage = null
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pager,
                userScrollEnabled = !zoomed,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val item = images[page]
                ZoomablePhoto(
                    attachment = item.attachment,
                    loader = loader,
                    onZoomChanged = { value ->
                        if (page == pager.currentPage) zoomed = value
                    },
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
            ) {
                ViewerIconButton(
                    description = "Back from photo",
                    modifier = Modifier.align(Alignment.CenterStart),
                    icon = SynaGlyphKind.ArrowBack,
                    onClick = onClose,
                )
                Text(
                    text = Format.mediaDate(images[pager.currentPage].sentAtMs),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp),
                    style = SynaType.Caption,
                    color = SynaTextLo,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
            ) {
                Text(
                    text = downloadMessage
                        ?: "${pager.currentPage + 1} / ${images.size}",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp),
                    style = SynaType.Caption,
                    color = SynaTextLo,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ViewerIconButton(
                    description = "Save photo",
                    modifier = Modifier.align(Alignment.CenterEnd),
                    icon = SynaGlyphKind.Download,
                    loading = saving,
                    onClick = {
                        if (!saving) {
                            scope.launch {
                                saving = true
                                val error = onDownload(images[pager.currentPage])
                                saving = false
                                downloadMessage = error ?: "Saved to Pictures/Syna"
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ZoomablePhoto(
    attachment: Attachment,
    loader: AttachmentImageLoader,
    onZoomChanged: (Boolean) -> Unit,
) {
    var state by remember(attachment.id) { mutableStateOf<PhotoState>(PhotoState.Loading) }
    var scale by remember(attachment.id) { mutableFloatStateOf(1f) }
    var offset by remember(attachment.id) { mutableStateOf(Offset.Zero) }
    var viewport by remember(attachment.id) { mutableStateOf(IntSize.Zero) }
    val zoomed = scale > 1.01f

    LaunchedEffect(attachment.id) {
        state = runCatching { loader.full(attachment.id) }
            .fold(
                onSuccess = { image -> if (image == null) PhotoState.Failed else PhotoState.Ready(image) },
                onFailure = { PhotoState.Failed },
            )
    }
    LaunchedEffect(zoomed) { onZoomChanged(zoomed) }

    fun resetZoom() {
        scale = 1f
        offset = Offset.Zero
    }

    fun zoomIn() {
        scale = 2.5f
        offset = Offset.Zero
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it }
            .pointerInput(attachment.id, zoomed) {
                detectTapGestures(
                    onDoubleTap = {
                        if (zoomed) resetZoom() else zoomIn()
                    },
                )
            }
            .then(
                if (zoomed) {
                    Modifier.pointerInput(attachment.id, zoomed) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            if (nextScale <= 1.01f) {
                                offset = Offset.Zero
                                return@detectTransformGestures
                            }
                            val maxX = (viewport.width * (nextScale - 1f) / 2f).coerceAtLeast(0f)
                            val maxY = (viewport.height * (nextScale - 1f) / 2f).coerceAtLeast(0f)
                            offset = Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        }
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        when (val current = state) {
            PhotoState.Loading -> CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = SynaGlowBright,
            )

            PhotoState.Failed -> Text(
                text = "Photo unavailable",
                style = SynaType.Caption,
                color = SynaTextLo,
            )

            is PhotoState.Ready -> Image(
                bitmap = current.image,
                contentDescription = attachment.fileName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        }
    }
}

@Composable
private fun ViewerIconButton(
    description: String,
    modifier: Modifier = Modifier,
    icon: SynaGlyphKind = SynaGlyphKind.Close,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = !loading, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = SynaTextHi,
            )
        } else {
            SynaGlyph(
                kind = icon,
                size = 18.dp,
                tint = SynaTextHi,
            )
        }
    }
}
