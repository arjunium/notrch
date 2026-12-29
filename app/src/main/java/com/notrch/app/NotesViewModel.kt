package com.notrch.app

import android.app.Application
import android.net.Uri
import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.notrch.app.data.Note
import com.notrch.app.data.NoteImage
import com.notrch.app.data.Label
import java.util.UUID
import com.notrch.app.data.NoteColor
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.settings by preferencesDataStore("settings")
private val listMode = booleanPreferencesKey("list_mode")

class NotesViewModel(application: Application) : AndroidViewModel(application) {
    private val store = (application as NotrchApplication).store
    val state = store.state
    private val settings = application.settings
    val isList = settings.data.catch { error ->
        if (error !is IOException) throw error
        Log.w("NotesViewModel", "Cannot read layout preference", error)
        emit(emptyPreferences())
    }.map { it[listMode] ?: false }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun toggleLayout() {
        viewModelScope.launch {
            try {
                settings.edit { it[listMode] = !(it[listMode] ?: false) }
            } catch (error: IOException) {
                Log.w("NotesViewModel", "Cannot save layout preference", error)
            }
        }
    }

    private val messages = Channel<MoveReceipt>(Channel.CONFLATED)
    val moves = messages.receiveAsFlow()

    fun edit(note: Note, labels: Set<String>) {
        // A cleared note with hidden attachments still owns files. Keep it recoverable in Trash.
        val history = state.value.images[note.id].orEmpty()
        val cleared = note.isBlank() && history.isNotEmpty() && history.all { it.removed }
        val edited = note.copy(modified = System.currentTimeMillis(), trashed = note.trashed || cleared)
        store.update(listOf(edited), mapOf(note.id to labels))
    }

    fun saveLabel(id: String?, name: String): Label? {
        val trimmed = name.trim()
        if (trimmed.isBlank() || state.value.labels.any {
                it.id != id && it.name.equals(trimmed, ignoreCase = true)
            }) return null
        val label = Label(id ?: UUID.randomUUID().toString(), trimmed)
        store.changeLabel(label.id, label)
        return label
    }

    fun deleteLabel(id: String) = store.changeLabel(id, null)

    fun assignLabels(ids: Set<String>, add: Set<String>, remove: Set<String>) {
        val notes = selected(ids).filterNot { it.trashed }
        val assignments = state.value.assignments
        store.update(emptyList(), notes.associate { it.id to (assignments[it.id].orEmpty() + add - remove) })
    }

    private fun selected(ids: Set<String>) = state.value.notes.orEmpty().filter { it.id in ids }

    fun reorder(visible: List<Note>, from: String, to: String) {
        val source = visible.find { it.id == from } ?: return
        val group = visible.filter { it.pinned == source.pinned && !it.archived && !it.trashed }
        val start = group.indexOfFirst { it.id == from }
        val end = group.indexOfFirst { it.id == to }
        if (start < 0 || end < 0 || start == end) return
        // Reuse the visible slots so hidden notes keep their places and edit dates stay intact.
        val reordered = group.toMutableList()
        reordered.add(end, reordered.removeAt(start))
        var ceiling = Long.MAX_VALUE
        val changes = reordered.mapIndexedNotNull { index, note ->
            val slot = minOf(ceiling, group[index].manualOrder ?: group[index].modified)
            ceiling = slot - 1
            if (slot == (note.manualOrder ?: note.modified) && note == group[index]) null
            else note.copy(manualOrder = slot)
        }
        store.update(changes)
    }

    fun pin(ids: Set<String>, pinned: Boolean) {
        store.update(selected(ids).filterNot { it.trashed || it.archived }.map { it.copy(pinned = pinned) })
    }

    fun color(ids: Set<String>, color: NoteColor) {
        store.update(selected(ids).filterNot { it.trashed }.map { it.copy(color = color) })
    }

    fun move(ids: Set<String>, move: Move) {
        val before = selected(ids).filter { it.trashed == (move == Move.RESTORE) }
        if (before.isEmpty()) return
        store.update(before.map { note ->
            when (move) {
                Move.ARCHIVE -> note.copy(archived = true, pinned = false)
                Move.UNARCHIVE -> note.copy(archived = false)
                Move.TRASH -> note.copy(trashed = true)
                Move.RESTORE -> note.copy(trashed = false)
            }
        })
        messages.trySend(MoveReceipt(move, before.associateBy { it.id }))
    }

    fun undo(receipt: MoveReceipt) {
        store.update(selected(receipt.before.keys).map { note ->
            val old = receipt.before.getValue(note.id)
            note.copy(archived = old.archived, trashed = old.trashed, pinned = old.pinned)
        })
    }

    fun deleteForever(ids: Set<String>) = store.deleteForever(ids)
    val imageStorage = store.storage
    fun importImages(note: Note, labels: Set<String>, uris: List<Uri>, capture: String?) =
        store.importImages(note, labels, uris, capture)
    fun setRemoved(image: NoteImage, removed: Boolean) = store.setRemoved(image, removed)
    fun clearImportError() = store.clearImportError()

    fun retry() = store.retry()
}

enum class Move(val message: Int) {
    ARCHIVE(R.string.archived), UNARCHIVE(R.string.unarchived),
    TRASH(R.string.trashed), RESTORE(R.string.restored),
}

data class MoveReceipt(val move: Move, val before: Map<String, Note>)
