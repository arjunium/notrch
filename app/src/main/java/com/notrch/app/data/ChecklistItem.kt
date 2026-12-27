package com.notrch.app.data

import androidx.room.TypeConverter
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class ChecklistItem(
    val text: String = "",
    val checked: Boolean = false,
    val id: String = UUID.randomUUID().toString(),
)

// A null column denotes a plain text note. Array order is the user's item order.
class ChecklistConverter {
    @TypeConverter
    fun encode(items: List<ChecklistItem>?): String? {
        if (items == null) return null
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().put("id", item.id).put("text", item.text).put("checked", item.checked),
            )
        }
        return array.toString()
    }

    @TypeConverter
    fun decode(value: String?): List<ChecklistItem>? {
        if (value == null) return null
        val array = JSONArray(value)
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            ChecklistItem(
                id = item.getString("id"),
                text = item.getString("text"),
                checked = item.getBoolean("checked"),
            )
        }
    }
}
