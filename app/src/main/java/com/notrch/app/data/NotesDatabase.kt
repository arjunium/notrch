package com.notrch.app.data

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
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
    val manualOrder: Long? = null,
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    @ColumnInfo(defaultValue = "0") val trashed: Boolean = false,
    @ColumnInfo(defaultValue = "'DEFAULT'") val color: NoteColor = NoteColor.DEFAULT,
    val checklist: List<ChecklistItem>? = null,
) {
    fun isBlank() = title.isBlank() && body.isBlank() && checklist.orEmpty().all { it.text.isBlank() }
}

enum class NoteColor { DEFAULT, ROSE, PEACH, HONEY, MINT, SKY, LILAC }

@Entity(tableName = "labels")
data class Label(@PrimaryKey val id: String, val name: String)

@Entity(
    tableName = "note_labels",
    primaryKeys = ["noteId", "labelId"],
    indices = [Index("labelId")],
    foreignKeys = [
        ForeignKey(Note::class, ["id"], ["noteId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Label::class, ["id"], ["labelId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class NoteLabel(val noteId: String, val labelId: String)

@Entity(
    tableName = "note_images",
    indices = [Index("noteId", "position")],
    foreignKeys = [ForeignKey(Note::class, ["id"], ["noteId"], onDelete = ForeignKey.CASCADE)],
)
data class NoteImage(
    @PrimaryKey val id: String,
    val noteId: String,
    val filePath: String,
    val width: Int,
    val height: Int,
    val position: Int,
    val createdAt: Long,
    val removed: Boolean = false,
    val strokePath: String? = null,
    val originalPath: String? = null,
) {
    // Plain photos use filePath directly. Whiteboards have strokes but no source photo.
    fun photoPath() = originalPath ?: filePath.takeIf { strokePath == null }
}

@Dao
interface NotesDao {
    @Query("SELECT * FROM note_images ORDER BY noteId, position")
    suspend fun loadImages(): List<NoteImage>

    @Upsert
    suspend fun saveImages(images: List<NoteImage>)

    @Query("SELECT * FROM notes ORDER BY COALESCE(manualOrder, modified) DESC, id")
    suspend fun load(): List<Note>

    @Query("SELECT * FROM labels")
    suspend fun loadLabels(): List<Label>

    @Query("SELECT * FROM note_labels")
    suspend fun loadLinks(): List<NoteLabel>

    @Upsert
    suspend fun saveLabel(label: Label)

    @Query("DELETE FROM labels WHERE id = :id")
    suspend fun deleteLabel(id: String)

    @Query("DELETE FROM note_labels WHERE noteId = :id")
    suspend fun unlink(id: String)

    @Upsert
    suspend fun link(links: List<NoteLabel>)

    @Upsert
    suspend fun save(notes: List<Note>)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: String)

    @Transaction
    suspend fun applyChanges(
        changes: List<Note>,
        deleted: List<String>,
        images: List<NoteImage>,
        labels: Map<String, Label?>,
        assignments: Map<String, Set<String>>,
    ) {
        for ((id, label) in labels) {
            if (label == null) deleteLabel(id) else saveLabel(label)
        }
        if (changes.isNotEmpty()) save(changes)
        if (images.isNotEmpty()) saveImages(images)
        deleted.forEach { delete(it) }
        for ((id, labelIds) in assignments) {
            unlink(id)
            if (labelIds.isNotEmpty()) link(labelIds.map { NoteLabel(id, it) })
        }
    }
}

@Database(
    entities = [Note::class, Label::class, NoteLabel::class, NoteImage::class],
    version = 8,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
    ],
    exportSchema = true,
)
@TypeConverters(ChecklistConverter::class)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notes(): NotesDao
}
