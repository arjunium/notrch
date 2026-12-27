package com.notrch.app

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.notrch.app.data.Note
import java.io.IOException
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

    fun edit(note: Note) = store.update(note)
    fun delete(id: String) = store.update(Note(id))
    fun retry() = store.retry()
}
