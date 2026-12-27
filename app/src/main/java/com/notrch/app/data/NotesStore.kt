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

data class NotesState(val notes: List<Note>? = null, val storageError: Boolean = false)

// Application lifetime: leaving the activity must not cancel a pending save.
class NotesStore(private val dao: NotesDao) {
    private val current = MutableStateFlow(NotesState())
    val state = current.asStateFlow()
    private val pending = linkedMapOf<String, Note>()
    private val wake = Channel<Unit>(Channel.CONFLATED)

    init {
        // Only this coroutine writes to Room. Its suspend DAO methods run off the main thread.
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            for (signal in wake) {
                try {
                    if (current.value.notes == null) current.value = NotesState(dao.load())
                    while (pending.isNotEmpty()) {
                        val batch = pending.values.toList()
                        dao.applyChanges(batch)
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

    fun update(changes: List<Note>) {
        val notes = current.value.notes ?: return
        val ids = changes.mapTo(mutableSetOf()) { it.id }
        val next = (changes.filterNot { it.isBlank() } + notes.filterNot { it.id in ids })
            .sortedByDescending { it.modified }
        current.value = current.value.copy(notes = next)
        changes.associateByTo(pending) { it.id }
        wake.trySend(Unit)
    }
}
