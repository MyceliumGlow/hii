package com.example.data.repository

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import com.example.data.db.KeyCraftDao
import com.example.data.model.CustomThemeEntity
import com.example.data.model.PinboardItem
import kotlinx.coroutines.flow.Flow

class PinboardRepository(
    private val context: Context,
    private val dao: KeyCraftDao
) {
    val itemsFlow: Flow<List<PinboardItem>> = dao.observePinboardItems()
    val customThemesFlow: Flow<List<CustomThemeEntity>> = dao.observeCustomThemes()

    suspend fun saveClip(
        content: String,
        isPinned: Boolean = false,
        isSnippet: Boolean = false,
        shortcut: String = "",
        label: String = ""
    ) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return
        val existing = dao.findPinboardByContent(trimmed)
        if (existing != null) {
            dao.updatePinboardItem(
                existing.copy(
                    timestamp = System.currentTimeMillis(),
                    isPinned = existing.isPinned || isPinned,
                    isSnippet = existing.isSnippet || isSnippet,
                    shortcut = shortcut.ifBlank { existing.shortcut },
                    label = label.ifBlank { existing.label }
                )
            )
        } else {
            dao.insertPinboardItem(
                PinboardItem(
                    content = trimmed,
                    isPinned = isPinned,
                    isSnippet = isSnippet,
                    shortcut = shortcut.trim(),
                    label = label.trim(),
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun updateItem(item: PinboardItem) {
        dao.updatePinboardItem(item)
    }

    suspend fun togglePin(item: PinboardItem) {
        dao.setPinned(item.id, !item.isPinned)
    }

    suspend fun deleteItem(id: Long) {
        dao.deletePinboardById(id)
    }

    suspend fun clearUnpinnedHistory() {
        dao.clearUnpinnedHistory()
    }

    suspend fun findSnippetByShortcut(shortcut: String): PinboardItem? {
        return dao.findSnippetByShortcut(shortcut)
    }

    fun readCurrentSystemClipboard(): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        if (!clipboard.hasPrimaryClip()) return null
        val description = clipboard.primaryClipDescription
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
        ) {
            // Respect password managers & sensitive clipboard flag
            return null
        }
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        val text = clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
        return text?.takeIf { it.isNotEmpty() }
    }

    suspend fun captureSystemClipboardIfPresent(autoSave: Boolean): String? {
        val text = readCurrentSystemClipboard() ?: return null
        if (autoSave) {
            saveClip(content = text)
        }
        return text
    }

    fun copyToSystemClipboard(text: String, label: String = "KeyCraft") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    suspend fun saveCustomTheme(theme: CustomThemeEntity): Long {
        return dao.insertCustomTheme(theme)
    }

    suspend fun deleteCustomTheme(id: Long) {
        dao.deleteCustomThemeById(id)
    }

    suspend fun wipeAllLocalData() {
        dao.deleteAllPinboardItems()
        dao.deleteAllCustomThemes()
    }
}
