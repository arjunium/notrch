package com.notrch.app.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.core.graphics.createBitmap
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.UUID

enum class Tool { PEN, MARKER, HIGHLIGHTER, ERASER }

// Coordinates and widths use the longest edge as the unit, including on square whiteboards.
class InkStroke(val tool: Tool, val color: Int, val width: Float, val points: List<Offset>) {
    private val path by lazy {
        Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }
    }

    fun draw(canvas: Canvas, paint: Paint) {
        paint.color = color
        paint.alpha = when (tool) {
            Tool.HIGHLIGHTER -> 85
            Tool.MARKER -> 210
            else -> 255
        }
        paint.strokeWidth = width
        paint.strokeCap = if (tool == Tool.PEN) Paint.Cap.ROUND else Paint.Cap.SQUARE
        paint.strokeJoin = Paint.Join.ROUND
        paint.style = Paint.Style.STROKE
        if (points.size == 1) canvas.drawPoint(points[0].x, points[0].y, paint)
        else canvas.drawPath(path, paint)
    }

    // Test the entire eraser movement, including fast swipes between touch samples.
    fun hit(a: Offset, b: Offset, radius: Float): Boolean {
        val limit = (radius + width / 2).let { it * it }
        var c = points.first()
        for (d in points) {
            if (distanceSquared(c, a, b) <= limit || distanceSquared(d, a, b) <= limit ||
                distanceSquared(a, c, d) <= limit || distanceSquared(b, c, d) <= limit ||
                (side(a, b, c) * side(a, b, d) < 0 && side(c, d, a) * side(c, d, b) < 0)
            ) return true
            c = d
        }
        return false
    }

    private fun side(a: Offset, b: Offset, p: Offset) =
        (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)

    private fun distanceSquared(p: Offset, a: Offset, b: Offset): Float {
        val v = b - a
        val u = p - a
        val t = (u.x * v.x + u.y * v.y) / v.getDistanceSquared().coerceAtLeast(1e-12f)
        return (u - v * t.coerceIn(0f, 1f)).getDistanceSquared()
    }
}

class DrawingFiles(private val files: File) {
    fun read(path: String): List<InkStroke> =
        DataInputStream(File(files, path).inputStream().buffered()).use { input ->
            require(input.readInt() == 1)
            List(input.readInt()) {
                val tool = Tool.valueOf(input.readUTF())
                val color = input.readInt()
                val width = input.readFloat()
                val count = input.readInt()
                require(count in 1..(input.available() / 8))
                InkStroke(tool, color, width, List(count) { Offset(input.readFloat(), input.readFloat()) })
            }
        }

    // Publish a new pair only after both files are complete. Startup reconciliation
    // removes superseded revisions and interrupted writes after checking Room.
    fun write(noteId: String, previous: NoteImage?, strokes: List<InkStroke>, photo: Bitmap?, aspect: Float): NoteImage {
        val original = previous?.photoPath()
        check((original != null) == (photo != null))
        if (previous != null && original != null && strokes.isEmpty()) {
            return previous.copy(filePath = original, originalPath = null, strokePath = null)
        }
        val base = "images/${UUID.fromString(noteId)}/${UUID.randomUUID()}"
        val data = File(files, "$base.ink")
        val png = File(files, "$base.png")
        data.parentFile!!.mkdirs()
        val width = photo?.width ?: (1536 * minOf(1f, aspect)).toInt().coerceAtLeast(1)
        val height = photo?.height ?: (1536 / maxOf(1f, aspect)).toInt().coerceAtLeast(1)
        try {
            DataOutputStream(data.outputStream().buffered()).use { out ->
                out.writeInt(1)
                out.writeInt(strokes.size)
                for (stroke in strokes) {
                    out.writeUTF(stroke.tool.name)
                    out.writeInt(stroke.color)
                    out.writeFloat(stroke.width)
                    out.writeInt(stroke.points.size)
                    for (point in stroke.points) {
                        out.writeFloat(point.x)
                        out.writeFloat(point.y)
                    }
                }
            }
            val bitmap = createBitmap(width, height)
            try {
                val canvas = Canvas(bitmap)
                if (photo == null) canvas.drawColor(Color.WHITE)
                else canvas.drawBitmap(photo, null, android.graphics.Rect(0, 0, width, height), null)
                val side = maxOf(width, height).toFloat()
                canvas.scale(side, side)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                strokes.forEach { it.draw(canvas, paint) }
                png.outputStream().buffered().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally {
                bitmap.recycle()
            }
        } catch (error: Exception) {
            data.delete()
            png.delete()
            throw error
        }
        val attachment = previous ?: NoteImage(
            UUID.randomUUID().toString(), noteId, "$base.png", width, height, 0, System.currentTimeMillis(),
        )
        return attachment.copy(
            filePath = "$base.png", strokePath = "$base.ink", originalPath = original,
            width = if (photo == null) width else attachment.width,
            height = if (photo == null) height else attachment.height,
        )
    }
}
