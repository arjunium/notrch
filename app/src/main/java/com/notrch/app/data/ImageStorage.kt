package com.notrch.app.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException
import java.util.UUID

class ImageStorage(private val context: Context) {
    private val root = File(context.filesDir, "images")
    private val camera = File(context.cacheDir, "camera")

    fun captureUri(id: String): Uri {
        check(camera.mkdirs() || camera.isDirectory)
        val file = File(camera, "${UUID.fromString(id)}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.camera", file)
    }

    fun discardCapture(id: String) {
        File(camera, "${UUID.fromString(id)}.jpg").delete()
    }

    // Preserve the original bytes. Decode only a small sample to validate the copy.
    fun copy(uri: Uri, noteId: String, position: Int): NoteImage {
        require(uri.scheme == "content")
        val directory = File(root, UUID.fromString(noteId).toString())
        if (!directory.mkdirs() && !directory.isDirectory) throw IOException("Image directory unavailable")
        val id = UUID.randomUUID().toString()
        val temp = File(directory, "$id.part")
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Image unavailable")
            stream.use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.path, options)
            val width = options.outWidth
            val height = options.outHeight
            require(width > 0 && height > 0)
            options.inJustDecodeBounds = false
            options.inSampleSize = 1
            while (maxOf(width, height) / options.inSampleSize > 256) {
                options.inSampleSize *= 2
            }
            val sample = BitmapFactory.decodeFile(temp.path, options) ?: throw IOException("Invalid image")
            sample.recycle()
            val rotated = try {
                ExifInterface(temp).rotationDegrees % 180 != 0
            } catch (_: IOException) {
                false
            }
            val file = File(directory, id)
            if (!temp.renameTo(file)) throw IOException("Could not save image")
            return NoteImage(
                id, noteId, "images/$noteId/$id",
                if (rotated) height else width, if (rotated) width else height,
                position, System.currentTimeMillis(),
            )
        } finally {
            temp.delete()
        }
    }

    fun purge(noteId: String) {
        File(root, UUID.fromString(noteId).toString()).deleteRecursively()
    }

    // Run before accepting imports. Recover interrupted copies and post-commit deletions.
    fun reconcile(images: List<NoteImage>) {
        val retained = images.mapTo(hashSetOf()) { it.filePath }
        images.mapNotNullTo(retained) { it.strokePath }
        images.mapNotNullTo(retained) { it.originalPath }
        root.listFiles()?.forEach { directory ->
            directory.listFiles()?.forEach { file ->
                if ("images/${directory.name}/${file.name}" !in retained) file.delete()
            }
            directory.delete() // Only succeeds when empty.
        }
        camera.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }
            ?.forEach { it.delete() }
    }
}
