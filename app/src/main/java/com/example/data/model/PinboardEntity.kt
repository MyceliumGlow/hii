package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pinboard_items")
data class PinboardItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val content: String,
    val isPinned: Boolean = false,
    val isSnippet: Boolean = false,
    val shortcut: String = "",
    val label: String = "",
    val imagePath: String? = null,
    val mimeType: String? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    val isImage: Boolean
        get() = !imagePath.isNullOrBlank()
}
