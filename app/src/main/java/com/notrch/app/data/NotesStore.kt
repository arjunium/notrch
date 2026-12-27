package com.notrch.app.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NotesState(
    val notes: List<Note>? = null,
    val storageError: Boolean = false,
    val labels: List<Label> = emptyList(),
    val assignments: Map<String, Set<String>> = emptyMap(),
)

// Application lifetime: leaving the activity must not cancel a pending save.
class NotesStore(private val dao: NotesDao) {
    private val current = MutableStateFlow(NotesState())
    val state = current.asStateFlow()
    private val pending = linkedMapOf<String, Note>()
    private val pendingLabels = mutableMapOf<String, Label?>()
    private val pendingLinks = mutableMapOf<String, Set<String>>()
    private val wake = Channel<Unit>(Channel.CONFLATED)

    init {
        // Only this coroutine writes to Room. Its suspend DAO methods run off the main thread.
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            for (signal in wake) {
                try {
                    if (current.value.notes == null) {
                        current.value = NotesState(
                            notes = dao.load(),
                            labels = dao.loadLabels().sortedBy { it.name.lowercase() },
                            assignments = dao.loadLinks().groupBy({ it.noteId }, { it.labelId })
                                .mapValues { it.value.toSet() },
                        )
                    }
                    while (pending.isNotEmpty() || pendingLabels.isNotEmpty() || pendingLinks.isNotEmpty()) {
                        val batch = pending.values.toList()
                        val labels = pendingLabels.toMap()
                        val links = pendingLinks.toMap()
                        dao.applyChanges(batch, labels, links)
                        pendingLabels.entries.removeAll(labels.entries)
                        pendingLinks.entries.removeAll(links.entries)
                        // A newer edit may have arrived while Room was writing.
                        for (note in batch) {
                            if (pending[note.id] === note) pending.remove(note.id)
                        }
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

    fun update(changes: List<Note>, assignments: Map<String, Set<String>> = emptyMap()) {
        val notes = current.value.notes ?: return
        val ids = changes.mapTo(mutableSetOf()) { it.id }
        val next = (changes.filterNot { it.isBlank() } + notes.filterNot { it.id in ids })
            .sortedByDescending { it.modified }
        val removed = changes.filter { it.isBlank() }.map { it.id }.toSet()
        val links = current.value.assignments
        for ((id, labels) in assignments) {
            if (links[id].orEmpty() != labels) pendingLinks[id] = labels
        }
        removed.forEach { pendingLinks.remove(it) }
        current.value = current.value.copy(notes = next, assignments = (links + assignments) - removed)
        changes.associateByTo(pending) { it.id }
        wake.trySend(Unit)
    }
}
