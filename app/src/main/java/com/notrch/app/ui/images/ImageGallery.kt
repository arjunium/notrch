package com.notrch.app.ui.images

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.notrch.app.R
import com.notrch.app.data.NoteImage
import com.notrch.app.ui.ActionIcon
import java.io.File

@Composable
private fun Photo(image: NoteImage, index: Int, modifier: Modifier, fit: Boolean = false) {
    var failed by remember(image.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val file = remember(image.filePath) { File(context.filesDir, image.filePath) }
    // AsyncImage uses the measured constraints for downsampling and the shared Coil memory cache.
    Box(modifier, contentAlignment = Alignment.Center) {
        AsyncImage(
            model = file,
            contentDescription = stringResource(R.string.open_image, index + 1),
            contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            onError = { failed = true },
            onSuccess = { failed = false },
        )
        if (failed) Text(stringResource(R.string.image_unavailable), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun ImagePreview(images: List<NoteImage>) {
    if (images.isEmpty()) return
    val first = images.first()
    val ratio = if (images.size == 1) (first.width.toFloat() / first.height).coerceIn(0.7f, 2.2f) else 1.35f
    Row(
        Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(8.dp)),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Photo(first, 0, Modifier.weight(1f).fillMaxHeight())
        if (images.size > 1) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Photo(images[1], 1, Modifier.weight(1f).fillMaxWidth())
                if (images.size > 2) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Photo(images[2], 2, Modifier.fillMaxSize())
                        if (images.size > 3) {
                            Box(Modifier.matchParentSize().background(Color.Black.copy(0.48f)))
                            Text(stringResource(R.string.more_images, images.size - 3), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageGallery(images: List<NoteImage>, readOnly: Boolean, onDraw: (String) -> Unit, onRemove: (NoteImage) -> Unit) {
    if (images.isEmpty()) return
    val pager = rememberPagerState { images.size }
    var viewing by rememberSaveable { mutableStateOf(false) }
    val page = pager.currentPage.coerceIn(images.indices)
    val window = LocalWindowInfo.current.containerSize
    val height = with(LocalDensity.current) { (window.height.toDp() - 310.dp).coerceIn(64.dp, 180.dp) }
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(height)
            .clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(0.18f)),
    ) {
        HorizontalPager(state = pager, key = { images[it].id }) { index ->
            Photo(images[index], index, Modifier.fillMaxSize().clickable { viewing = true }, fit = true)
        }
        if (images.size > 1) {
            Text(
                stringResource(R.string.image_count, page + 1, images.size),
                Modifier.align(Alignment.BottomCenter).padding(8.dp).background(Color.Black.copy(0.65f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = Color.White, style = MaterialTheme.typography.labelSmall,
            )
        }
        if (!readOnly) {
            Surface(Modifier.align(Alignment.TopStart).padding(6.dp), CircleShape, Color.Black.copy(0.65f), Color.White) {
                DrawAction(images[page], onDraw)
            }
            Surface(Modifier.align(Alignment.TopEnd).padding(6.dp), CircleShape, Color.Black.copy(0.65f), Color.White) {
                ActionIcon(R.drawable.trash, R.string.remove_image) { onRemove(images[page]) }
            }
        }
    }
    if (viewing) {
        val full = rememberPagerState(initialPage = page) { images.size }
        LaunchedEffect(full.currentPage) { pager.scrollToPage(full.currentPage) }
        Dialog(
            onDismissRequest = { viewing = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
                Box {
                    HorizontalPager(full, key = { images[it].id }) { index ->
                        ZoomPhoto(images[index], index, index == full.currentPage)
                    }
                    Row(Modifier.safeDrawingPadding().fillMaxWidth().background(Color.Black.copy(0.45f)),
                        verticalAlignment = Alignment.CenterVertically) {
                        ActionIcon(R.drawable.back, R.string.back) { viewing = false }
                        Text(stringResource(R.string.image_count, full.currentPage + 1, images.size))
                        Spacer(Modifier.weight(1f))
                        if (!readOnly) DrawAction(images[full.currentPage]) {
                            viewing = false
                            onDraw(it)
                        }
                        if (!readOnly) ActionIcon(R.drawable.trash, R.string.remove_image) {
                            viewing = false
                            onRemove(images[full.currentPage])
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawAction(image: NoteImage, onDraw: (String) -> Unit) {
    val label = if (image.photoPath() == null) R.string.edit_drawing else R.string.draw_photo
    ActionIcon(R.drawable.edit, label) { onDraw(image.id) }
}

@Composable
private fun ZoomPhoto(image: NoteImage, index: Int, active: Boolean) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(active, size) { scale = 1f; offset = Offset.Zero }
    val transform = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 5f)
        val fit = minOf(size.width.toFloat() / image.width, size.height.toFloat() / image.height)
        val dx = (image.width * fit * scale - size.width).coerceAtLeast(0f) / 2
        val dy = (image.height * fit * scale - size.height).coerceAtLeast(0f) / 2
        offset = Offset((offset.x + pan.x).coerceIn(-dx, dx), (offset.y + pan.y).coerceIn(-dy, dy))
    }
    Box(Modifier.fillMaxSize().clip(androidx.compose.ui.graphics.RectangleShape)
        .onSizeChanged { size = it }
        .transformable(transform, canPan = { scale > 1f })
        .pointerInput(Unit) {
            detectTapGestures(onDoubleTap = {
                scale = if (scale > 1f) 1f else 2.5f
                offset = Offset.Zero
            })
        }) {
        Photo(image, index, Modifier.fillMaxSize().graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y
        }, fit = true)
    }
}
