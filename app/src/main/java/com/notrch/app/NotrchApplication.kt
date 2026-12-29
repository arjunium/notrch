package com.notrch.app

import android.app.Application
import androidx.room.Room
import com.notrch.app.data.NotesDatabase
import com.notrch.app.data.NotesStore
import com.notrch.app.data.ImageStorage

class NotrchApplication : Application() {
    val store by lazy {
        val database = Room.databaseBuilder(this, NotesDatabase::class.java, "notes.db").build()
        NotesStore(database.notes(), ImageStorage(this))
    }
}
