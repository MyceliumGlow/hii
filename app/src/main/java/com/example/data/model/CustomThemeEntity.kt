package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_themes")
data class CustomThemeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val isDark: Boolean,
    val accentArgb: Long,
    val bgStartArgb: Long,
    val bgEndArgb: Long,
    val backdropStyleName: String,
    val keyStyleName: String,
    val keyCornerRadiusDp: Float,
    val keyBordersEnabled: Boolean,
    val keyOpacity: Float,
    val customBackdropUri: String? = null,
    val keySurfaceArgb: Long? = null,
    val specialKeyArgb: Long? = null,
    val keyTextArgb: Long? = null,
    val keyHintArgb: Long? = null,
    val onAccentArgb: Long? = null,
    val sourceLabel: String = "",
    val attribution: String = "",
    val backdropFocus: String = "CENTER",
    val createdAt: Long = System.currentTimeMillis()
)
