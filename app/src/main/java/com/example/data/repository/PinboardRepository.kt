package com.example.data.repository

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.data.db.KeyCraftDao
import com.example.data.model.CustomThemeEntity
import com.example.data.model.PinboardItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class PinboardRepository(
    private val context: Context,
    private val dao: KeyCraftDao
) {
    val itemsFlow: Flow<List<PinboardItem>> = dao.observePinboardItems()
    val customThemesFlow: Flow<List<CustomThemeEntity>> = dao.observeCustomThemes()

    private val pinboardImagesDir: File
        get() = File(context.filesDir, "pinboard_images").apply { if (!exists()) mkdirs() }

    private val themeBackdropsDir: File
        get() = File(context.filesDir, "theme_backdrops").apply { if (!exists()) mkdirs() }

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
        if (existing != null && !existing.isImage) {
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

    suspend fun saveImageClipFromUri(
        uri: Uri,
        isPinned: Boolean = false,
        label: String = "Image"
    ): PinboardItem? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmap(uri, maxDimension = 1600) ?: return@withContext null
            val outFile = File(pinboardImagesDir, "clip_${UUID.randomUUID()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()
            val item = PinboardItem(
                content = label,
                isPinned = isPinned,
                label = label,
                imagePath = outFile.absolutePath,
                mimeType = "image/png",
                timestamp = System.currentTimeMillis()
            )
            val id = dao.insertPinboardItem(item)
            item.copy(id = id)
        }.getOrNull()
    }

    private fun decodeScaledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null
        var sample = 1
        while (origW / sample > maxDimension || origH / sample > maxDimension) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }

    fun getShareableImageUri(item: PinboardItem): Uri? {
        val path = item.imagePath ?: return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    suspend fun updateItem(item: PinboardItem) {
        dao.updatePinboardItem(item)
    }

    suspend fun togglePin(item: PinboardItem) {
        dao.setPinned(item.id, !item.isPinned)
    }

    suspend fun deleteItem(id: Long) = withContext(Dispatchers.IO) {
        dao.findPinboardById(id)?.imagePath?.let { path ->
            runCatching { File(path).delete() }
        }
        dao.deletePinboardById(id)
    }

    suspend fun clearUnpinnedHistory() = withContext(Dispatchers.IO) {
        dao.getUnpinnedItems().forEach { item ->
            item.imagePath?.let { path -> runCatching { File(path).delete() } }
        }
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
            return null
        }
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        val text = clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
        return text?.takeIf { it.isNotEmpty() }
    }

    fun readCurrentSystemClipboardImageUri(): Uri? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        if (!clipboard.hasPrimaryClip()) return null
        val description = clipboard.primaryClipDescription ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
        ) {
            return null
        }
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        val item = clip.getItemAt(0)
        val uri = item.uri ?: return null
        val mime = context.contentResolver.getType(uri)
            ?: if (description.hasMimeType("image/*")) "image/*" else null
        return if (mime?.startsWith("image/") == true) uri else null
    }

    suspend fun captureSystemClipboardIfPresent(autoSave: Boolean): String? {
        val imageUri = readCurrentSystemClipboardImageUri()
        if (imageUri != null && autoSave) {
            val saved = saveImageClipFromUri(imageUri, isPinned = false, label = "Copied image")
            if (saved != null) return "Image saved to Pinboard"
        }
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

    fun copyImageToSystemClipboard(item: PinboardItem): Boolean {
        val uri = getShareableImageUri(item) ?: return false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val clip = ClipData.newUri(context.contentResolver, item.label.ifBlank { "Image" }, uri)
        clipboard.setPrimaryClip(clip)
        return true
    }

    suspend fun saveCustomTheme(theme: CustomThemeEntity): Long {
        return dao.insertCustomTheme(theme)
    }

    suspend fun deleteCustomTheme(id: Long) = withContext(Dispatchers.IO) {
        dao.findCustomThemeById(id)?.customBackdropUri?.let { path ->
            if (path.startsWith(themeBackdropsDir.absolutePath)) {
                runCatching { File(path).delete() }
            }
        }
        dao.deleteCustomThemeById(id)
    }

    suspend fun wipeAllLocalData() = withContext(Dispatchers.IO) {
        dao.deleteAllPinboardItems()
        dao.deleteAllCustomThemes()
        runCatching { pinboardImagesDir.listFiles()?.forEach { it.delete() } }
        runCatching { themeBackdropsDir.listFiles()?.forEach { it.delete() } }
    }
}
