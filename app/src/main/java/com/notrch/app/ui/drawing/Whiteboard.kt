package com.notrch.app.ui.drawing

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withTranslation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.notrch.app.R
import com.notrch.app.data.InkStroke
import com.notrch.app.data.Tool
import com.notrch.app.ui.ActionIcon
import com.notrch.app.ui.theme.glass
import com.notrch.app.ui.theme.glassBackground

private val colors = listOf(
    Color(0xff161616), Color(0xffe32b44), Color(0xffff8221), Color(0xffffdc00),
    Color(0xff089957), Color(0xff1464ee), Color(0xff9343de), Color.White,
)
private val names = listOf(R.string.pen, R.string.marker, R.string.highlighter, R.string.eraser)
private val widths = listOf(.002f, .005f, .009f, .016f)

@Composable
fun Whiteboard(model: BoardModel, onClose: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    var tool by rememberSaveable { mutableStateOf(Tool.PEN) }
    var color by rememberSaveable { mutableIntStateOf(0) }
    var width by rememberSaveable { mutableIntStateOf(1) }
    BackHandler { model.save(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.save(false) }
    LaunchedEffect(model.finished) { if (model.finished) onClose() }
    Column(
        Modifier.fillMaxSize().glassBackground().safeDrawingPadding().padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().glass(), verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(R.drawable.back, R.string.back) { model.save(true) }
            TextButton(onClick = model::undo, enabled = model.canUndo && !model.saving) {
                Text(stringResource(R.string.undo))
            }
            TextButton(onClick = model::redo, enabled = model.canRedo && !model.saving) {
                Text(stringResource(R.string.redo))
            }
            Spacer(Modifier.weight(1f))
            ActionIcon(R.drawable.trash, R.string.clear_board) {
                if (!model.saving && model.strokes.isNotEmpty()) confirm = true
            }
            TextButton(onClick = { model.save(true) }) { Text(stringResource(R.string.done)) }
        }
        if (model.failed) {
            Text(stringResource(if (model.ready) R.string.board_save_error else R.string.board_load_error))
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            if (model.ready) {
                val factor = when (tool) {
                    Tool.PEN -> 1f
                    Tool.MARKER -> 3f
                    Tool.HIGHLIGHTER -> 7f
                    Tool.ERASER -> 5f
                }
                Page(model, tool, colors[color].toArgb(), widths[width] * factor)
            }
            if (model.saving || (!model.ready && !model.failed)) CircularProgressIndicator()
        }
        Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Tool.entries.forEach { item ->
                    TextButton(
                        onClick = {
                            tool = item
                            if (item == Tool.HIGHLIGHTER && color == 0) color = 3
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = if (item == tool) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                            contentColor = if (item == tool) MaterialTheme.colorScheme.onSecondaryContainer else LocalContentColor.current,
                        ),
                    ) { Text(stringResource(names[item.ordinal])) }
                }
            }
            val labels = stringResource(R.string.ink_colors).split(',')
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                colors.forEachIndexed { index, ink ->
                    Choice(index == color, labels[index], ink, 24) { color = index }
                }
            }
            Row {
                widths.indices.forEach { index ->
                    Choice(index == width, stringResource(R.string.ink_width, index + 1), LocalContentColor.current, 5 + index * 5) {
                        width = index
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.clear_confirm)) },
        confirmButton = {
            TextButton(onClick = { confirm = false; model.change(emptyList()) }) {
                Text(stringResource(R.string.clear_board))
            }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Choice(selected: Boolean, label: String, color: Color, diameter: Int, select: () -> Unit) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        Modifier.size(42.dp).semantics { contentDescription = label }.selectable(selected, onClick = select)
            .padding(3.dp).border(2.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(diameter.dp).background(color, CircleShape).border(1.dp, Color.Gray.copy(.5f), CircleShape))
    }
}

@Composable
private fun Page(model: BoardModel, tool: Tool, color: Int, width: Float) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var preview by remember { mutableStateOf<List<InkStroke>?>(null) }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val photo = model.photo
    val ratio = photo?.let { it.width.toFloat() / it.height } ?: model.aspect
    val page = if (ratio == null) Modifier.fillMaxSize().onSizeChanged {
        if (it.height > 0) model.fitBoard(it.width.toFloat() / it.height)
    } else Modifier.aspectRatio(ratio)
    val label = stringResource(if (photo == null) R.string.board else R.string.draw_photo)
    Box(page.clipToBounds()) {
        Canvas(Modifier.fillMaxSize().background(Color.White).semantics { contentDescription = label }
            .pointerInput(tool, color, width, model.saving) {
                if (model.saving) return@pointerInput
                try {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val side = maxOf(size.width, size.height).toFloat()
                        val initial = model.strokes
                        val points = mutableListOf<Offset>()
                        var remaining = initial
                        var transforming = false
                        fun sample(pixel: Offset) {
                            val p = (pixel / side - origin) / zoom
                            if (p == points.lastOrNull()) return
                            if (tool == Tool.ERASER) {
                                val prev = points.lastOrNull() ?: p
                                remaining = remaining.filterNot { it.hit(prev, p, width / 2) }
                                preview = remaining
                            } else {
                                preview = initial + InkStroke(tool, color, width, points + p)
                            }
                            points.add(p)
                        }
                        sample(down.position)
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.size > 1) {
                                transforming = true
                                preview = null
                                val center = event.calculateCentroid(useCurrent = false) / side
                                if (center != Offset.Unspecified) {
                                    val next = (zoom * event.calculateZoom()).coerceIn(1f, 6f)
                                    val moved = center + event.calculatePan() / side - (center - origin) * (next / zoom)
                                    origin = Offset(
                                        moved.x.coerceIn((1f - next) * size.width / side, 0f),
                                        moved.y.coerceIn((1f - next) * size.height / side, 0f),
                                    )
                                    zoom = next
                                }
                            } else if (!transforming) sample(event.changes.first().position)
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                        preview?.let(model::change)
                        preview = null
                    }
                } finally {
                    preview = null
                }
            },
        ) {
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                val side = size.maxDimension
                val bounds = android.graphics.RectF(0f, 0f, size.width / side, size.height / side)
                canvas.withTranslation(origin.x * side, origin.y * side) {
                    scale(zoom * side, zoom * side)
                    if (photo != null) drawBitmap(photo, null, bounds, null)
                    (preview ?: model.strokes).forEach { stroke -> stroke.draw(canvas, paint) }
                }
            }
        }
        if (zoom > 1f) {
            FilledTonalButton(
                modifier = Modifier.align(Alignment.TopEnd),
                onClick = { zoom = 1f; origin = Offset.Zero },
            ) { Text(stringResource(R.string.reset_zoom)) }
        }
    }
}
