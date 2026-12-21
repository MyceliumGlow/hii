package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CustomThemeEntity
import com.example.data.model.PinboardItem
import kotlinx.coroutines.flow.Flow

@Dao
interface KeyCraftDao {
    @Query("SELECT * FROM pinboard_items ORDER BY isPinned DESC, timestamp DESC")
    fun observePinboardItems(): Flow<List<PinboardItem>>

    @Query("SELECT * FROM pinboard_items WHERE content = :content LIMIT 1")
    suspend fun findPinboardByContent(content: String): PinboardItem?

    @Query("SELECT * FROM pinboard_items WHERE shortcut = :shortcut AND shortcut != '' LIMIT 1")
    suspend fun findSnippetByShortcut(shortcut: String): PinboardItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPinboardItem(item: PinboardItem): Long

    @Update
    suspend fun updatePinboardItem(item: PinboardItem)

    @Query("UPDATE pinboard_items SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("SELECT * FROM pinboard_items WHERE id = :id LIMIT 1")
    suspend fun findPinboardById(id: Long): PinboardItem?

    @Query("SELECT * FROM pinboard_items WHERE isPinned = 0 AND isSnippet = 0")
    suspend fun getUnpinnedItems(): List<PinboardItem>

    @Query("DELETE FROM pinboard_items WHERE id = :id")
    suspend fun deletePinboardById(id: Long)

    @Query("DELETE FROM pinboard_items WHERE isPinned = 0 AND isSnippet = 0")
    suspend fun clearUnpinnedHistory()

    @Query("DELETE FROM pinboard_items")
    suspend fun deleteAllPinboardItems()

    @Query("SELECT * FROM custom_themes ORDER BY createdAt DESC")
    fun observeCustomThemes(): Flow<List<CustomThemeEntity>>

    @Query("SELECT * FROM custom_themes WHERE id = :id LIMIT 1")
    suspend fun findCustomThemeById(id: Long): CustomThemeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomTheme(theme: CustomThemeEntity): Long

    @Query("DELETE FROM custom_themes WHERE id = :id")
    suspend fun deleteCustomThemeById(id: Long)

    @Query("DELETE FROM custom_themes")
    suspend fun deleteAllCustomThemes()
}
