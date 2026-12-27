package com.notrch.app

import androidx.lifecycle.AndroidViewModel
import com.notrch.app.data.Note

class NotesViewModel(application: android.app.Application) : AndroidViewModel(application) {
    private val store = (application as NotrchApplication).store
    val state = store.state

    fun edit(note: Note) = store.update(note)
    fun delete(id: String) = store.update(Note(id))
    fun retry() = store.retry()
}
