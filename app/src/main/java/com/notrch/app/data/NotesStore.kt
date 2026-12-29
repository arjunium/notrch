package com.notrch.app.data

import android.util.Log
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class NotesState(
    val notes: List<Note>? = null,
    val storageError: Boolean = false,
    val labels: List<Label> = emptyList(),
    val assignments: Map<String, Set<String>> = emptyMap(),
    val images: Map<String, List<NoteImage>> = emptyMap(),
    val importing: String? = null,
    val importError: Boolean = false,
) {
    fun visibleImages(id: String) = images[id].orEmpty().filterNot { it.removed }
}

// Application lifetime: leaving the activity must not cancel a pending save.
class NotesStore(private val dao: NotesDao, val storage: ImageStorage) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val current = MutableStateFlow(NotesState())
    val state = current.asStateFlow()
    private val pending = linkedMapOf<String, Note?>()
    private val pendingImages = mutableMapOf<String, NoteImage>()
    private val pendingPurge = mutableSetOf<String>()
    private val pendingLabels = mutableMapOf<String, Label?>()
    private val pendingLinks = mutableMapOf<String, Set<String>>()
    private val wake = Channel<Unit>(Channel.CONFLATED)

    init {
        // Only this coroutine writes to Room. Its suspend DAO methods run off the main thread.
        scope.launch {
            for (signal in wake) {
                try {
                    if (current.value.notes == null) {
                        val images = dao.loadImages()
                        withContext(Dispatchers.IO) { storage.reconcile(images) }
                        current.value = NotesState(
                            notes = dao.load(),
                            images = images.groupBy { it.noteId },
                            labels = dao.loadLabels().sortedBy { it.name.lowercase() },
                            assignments = dao.loadLinks().groupBy({ it.noteId }, { it.labelId })
                                .mapValues { it.value.toSet() },
                        )
                    }
                    while (pending.isNotEmpty() || pendingLabels.isNotEmpty() || pendingLinks.isNotEmpty()) {
                        val batch = pending.toMap()
                        val deleted = batch.filterValues { it == null }.keys.toList()
                        val purge = pendingPurge.intersect(deleted.toSet())
                        val images = pendingImages.toMap()
                        val labels = pendingLabels.toMap()
                        val links = pendingLinks.toMap()
                        dao.applyChanges(batch.values.filterNotNull(), deleted, images.values.toList(), labels, links)
                        pendingImages.entries.removeAll(images.entries)
                        pendingLabels.entries.removeAll(labels.entries)
                        pendingLinks.entries.removeAll(links.entries)
                        // A newer edit may have arrived while Room was writing.
                        for ((id, note) in batch) {
                            if (pending[id] === note) pending.remove(id)
                        }
                        pendingPurge.removeAll(purge)
                        if (purge.isNotEmpty()) withContext(Dispatchers.IO) { purge.forEach(storage::purge) }
                    }
                    current.value = current.value.copy(storageError = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("NotesStore", "Database operation failed", e)
                    current.value = current.value.copy(storageError = true)
                }
            }
        }
        retry()
    }

    fun retry() {
        wake.trySend(Unit)
    }

    fun changeLabel(id: String, label: Label?) {
        val state = current.value
        val labels = state.labels.filterNot { it.id == id } + listOfNotNull(label)
        // Room cascades label removal to links only. Mirror it in queued and visible state.
        val links = if (label == null) {
            pendingLinks.replaceAll { _, ids -> ids - id }
            state.assignments.mapValues { it.value - id }
        } else state.assignments
        pendingLabels[id] = label
        current.value = state.copy(labels = labels.sortedBy { it.name.lowercase() }, assignments = links)
        wake.trySend(Unit)
    }

    fun importImages(note: Note, labels: Set<String>, uris: List<Uri>, capture: String?) {
        if (current.value.importing != null || uris.isEmpty() || note.trashed) return
        current.value = current.value.copy(importing = note.id, importError = false)
        scope.launch {
            val start = current.value.images[note.id].orEmpty().size
            try {
                val copies = withContext(Dispatchers.IO) {
                    uris.distinct().mapIndexedNotNull { index, uri ->
                        try {
                            storage.copy(uri, note.id, start + index)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }.mapIndexed { index, image -> image.copy(position = start + index) }
                }
                if (copies.isNotEmpty()) {
                    update(listOf(note.copy(modified = System.currentTimeMillis())), mapOf(note.id to labels), copies)
                }
                current.value = current.value.copy(importError = copies.size != uris.distinct().size)
            } finally {
                current.value = current.value.copy(importing = null)
                if (capture != null) withContext(Dispatchers.IO) { storage.discardCapture(capture) }
            }
        }
    }

    fun clearImportError() {
        current.value = current.value.copy(importError = false)
    }

    fun setRemoved(image: NoteImage, removed: Boolean) {
        val note = current.value.notes?.find { it.id == image.noteId } ?: return
        if (note.trashed && (removed || !note.isBlank() || current.value.visibleImages(note.id).isNotEmpty())) return
        update(
            listOf(note.copy(modified = System.currentTimeMillis(), trashed = false)),
            images = listOf(image.copy(removed = removed)),
        )
    }

    fun deleteForever(ids: Set<String>) {
        val deleted = current.value.notes.orEmpty().filter { it.trashed && it.id in ids }.map { it.id }.toSet()
        pendingPurge.addAll(deleted)
        update(emptyList(), delete = deleted)
    }

    fun update(
        changes: List<Note>,
        assignments: Map<String, Set<String>> = emptyMap(),
        images: List<NoteImage> = emptyList(),
        delete: Set<String> = emptySet(),
    ) {
        val notes = current.value.notes ?: return
        var grouped = current.value.images
        if (images.isNotEmpty()) {
            val id = images.first().noteId
            val merged = (grouped[id].orEmpty() + images).associateBy { it.id }.values.sortedBy { it.position }
            grouped = grouped + (id to merged)
            images.associateByTo(pendingImages) { it.id }
        }
        val ids = changes.mapTo(mutableSetOf()) { it.id }
        val removed = delete + changes.filter { it.isBlank() && grouped[it.id].isNullOrEmpty() }.map { it.id }
        val saved = changes.filterNot { it.id in removed }
        val next = (saved + notes.filterNot { it.id in ids || it.id in removed })
            .sortedWith(compareByDescending<Note> { it.manualOrder ?: it.modified }.thenBy { it.id })
        val links = current.value.assignments
        for ((id, labels) in assignments) {
            if (links[id].orEmpty() != labels) pendingLinks[id] = labels
        }
        removed.forEach { pendingLinks.remove(it) }
        pendingImages.values.removeAll { it.noteId in removed }
        current.value = current.value.copy(notes = next, assignments = (links + assignments) - removed, images = grouped - removed)
        changes.associateByTo(pending) { it.id }
        removed.forEach { pending[it] = null }
        wake.trySend(Unit)
    }
}
