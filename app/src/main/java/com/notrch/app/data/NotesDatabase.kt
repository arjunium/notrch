package com.notrch.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey val id: String,
    val title: String = "",
    val body: String = "",
    val modified: Long = 0,
) {
    fun isBlank() = title.isBlank() && body.isBlank()
}

@Dao
interface NotesDao {
    @Query("SELECT * FROM notes ORDER BY modified DESC, id")
    suspend fun load(): List<Note>

    @Upsert
    suspend fun save(note: Note)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(entities = [Note::class], version = 1, exportSchema = true)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notes(): NotesDao
}
