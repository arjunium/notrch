package com.notrch.app.data

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.Upsert

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey val id: String,
    val title: String = "",
    val body: String = "",
    val modified: Long = 0,
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    @ColumnInfo(defaultValue = "0") val trashed: Boolean = false,
    @ColumnInfo(defaultValue = "'DEFAULT'") val color: NoteColor = NoteColor.DEFAULT,
    val checklist: List<ChecklistItem>? = null,
) {
    fun isBlank() = title.isBlank() && body.isBlank() && checklist.orEmpty().all { it.text.isBlank() }
}

enum class NoteColor { DEFAULT, ROSE, PEACH, HONEY, MINT, SKY, LILAC }

@Dao
interface NotesDao {
    @Query("SELECT * FROM notes ORDER BY modified DESC, id")
    suspend fun load(): List<Note>

    @Upsert
    suspend fun save(notes: List<Note>)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: String)

    @Transaction
    suspend fun applyChanges(changes: List<Note>) {
        val (removed, saved) = changes.partition { it.isBlank() }
        if (saved.isNotEmpty()) save(saved)
        removed.forEach { delete(it.id) }
    }
}

@Database(
    entities = [Note::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
    exportSchema = true,
)
@TypeConverters(ChecklistConverter::class)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notes(): NotesDao
}
