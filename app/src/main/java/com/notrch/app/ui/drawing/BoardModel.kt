package com.notrch.app.ui.drawing

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.File
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.notrch.app.NotrchApplication
import com.notrch.app.data.DrawingFiles
import com.notrch.app.data.InkStroke
import com.notrch.app.data.Note
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BoardModel(app: Application, args: SavedStateHandle) : AndroidViewModel(app) {
    private val store = (app as NotrchApplication).store
    private val files = DrawingFiles(app.filesDir)
    private val id = checkNotNull(args.get<String>("id"))
    private val label = args.get<String>("label")
    private val imageId = args.get<String>("image")
    var photo by mutableStateOf<Bitmap?>(null)
        private set
    private val undo = mutableStateListOf<List<InkStroke>>()
    private val redo = mutableStateListOf<List<InkStroke>>()
    private var saved = emptyList<InkStroke>()
    var aspect by mutableStateOf<Float?>(null)
        private set
    var strokes by mutableStateOf(saved)
        private set
    var ready by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var finished by mutableStateOf(false)
        private set
    private var leaving = false
    val canUndo get() = undo.isNotEmpty() || strokes.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    private fun drawing() = store.state.value.visibleImages(id).let { images ->
        if (imageId != null) images.single { it.id == imageId }
        else images.singleOrNull { it.photoPath() == null }
    }

    init {
        viewModelScope.launch {
            try {
                val image = drawing()
                image?.photoPath()?.let { original ->
                    val limit = maxOf(image.width, image.height).coerceAtMost(2048)
                    val request = ImageRequest.Builder(app)
                        .data(File(app.filesDir, original))
                        .size(limit, limit)
                        .allowHardware(false)
                        .build()
                    val result = app.imageLoader.execute(request)
                    check(result is SuccessResult)
                    photo = result.image.toBitmap()
                }
                val path = image?.strokePath
                if (path != null) saved = withContext(Dispatchers.IO) { files.read(path) }
                if (image != null && image.width != image.height) aspect = image.width.toFloat() / image.height
                strokes = saved
                ready = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }

    fun fitBoard(ratio: Float) {
        if (photo != null || aspect != null || !ready || ratio <= 0f) return
        aspect = ratio
        // Center legacy square boards in the larger page without stretching their strokes.
        if (saved.isEmpty()) return
        val extent = Offset(minOf(1f, ratio), minOf(1f, 1f / ratio))
        val scale = minOf(extent.x, extent.y)
        val inset = (extent - Offset(scale, scale)) / 2f
        saved = saved.map { stroke ->
            InkStroke(stroke.tool, stroke.color, stroke.width * scale, stroke.points.map { it * scale + inset })
        }
        strokes = saved
    }

    fun change(next: List<InkStroke>) {
        if (next == strokes) return
        if (undo.size >= 80) undo.removeAt(0)
        undo.add(strokes)
        redo.clear()
        strokes = next
    }

    fun undo() {
        if (!canUndo) return
        redo.add(strokes)
        strokes = if (undo.isEmpty()) strokes.dropLast(1) else undo.removeAt(undo.lastIndex)
    }

    fun redo() {
        if (!canRedo) return
        undo.add(strokes)
        strokes = redo.removeAt(redo.lastIndex)
    }

    fun save(exit: Boolean) {
        if (finished) return
        leaving = leaving || exit
        if (saving) return
        if (!ready || strokes == saved) {
            finished = leaving
            return
        }
        saving = true
        failed = false
        val snapshot = strokes
        viewModelScope.launch {
            try {
                val previous = drawing()
                val image = withContext(Dispatchers.IO) { files.write(id, previous, snapshot, photo, aspect ?: 1f) }
                val state = store.state.value
                val note = state.notes.orEmpty().find { it.id == id } ?: Note(id)
                val links = if (previous == null && label != null && state.labels.any { it.id == label })
                    mapOf(id to setOf(label)) else emptyMap()
                store.update(listOf(note.copy(modified = System.currentTimeMillis())), links, listOf(image))
                saved = snapshot
                finished = leaving
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
                leaving = false
            } finally {
                saving = false
            }
        }
    }
}
