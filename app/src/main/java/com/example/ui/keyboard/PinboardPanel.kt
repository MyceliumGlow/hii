package com.example.ui.keyboard

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PinboardItem
import java.io.File

@Composable
fun PinboardPanel(
    items: List<PinboardItem>,
    autoSaveEnabled: Boolean,
    palette: ResolvedKeyboardPalette,
    onToggleAutoSave: (Boolean) -> Unit,
    onPasteItem: (PinboardItem) -> Unit,
    onTogglePin: (PinboardItem) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onAddNewPin: (content: String, shortcut: String, isSnippet: Boolean) -> Unit,
    onGrabSystemClipboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(266.dp)
            .padding(horizontal = 8.dp)
    ) {
        // Header strip matching Gboard Clipboard
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pinboard",
                color = palette.keyText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = palette.fontFamily
            )
            Spacer(Modifier.weight(1f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onGrabSystemClipboard() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("pinboard_panel_paste_clip")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentPaste,
                    contentDescription = "Capture clipboard",
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Grab",
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            IconButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("pinboard_panel_add")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add pinned clip",
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Switch(
                checked = autoSaveEnabled,
                onCheckedChange = onToggleAutoSave,
                modifier = Modifier
                    .scale(0.75f)
                    .testTag("pinboard_autosave_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.onAccent,
                    checkedTrackColor = palette.accent
                )
            )
        }

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = palette.keyHint.copy(alpha = 0.6f),
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = "Your pinboard is empty",
                        color = palette.keyText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = palette.fontFamily
                    )
                    Text(
                        text = "Copy text or images anywhere, or tap + to pin",
                        color = palette.keyHint,
                        fontSize = 12.sp,
                        fontFamily = palette.fontFamily
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items, key = { it.id }) { item ->
                    if (item.isImage) {
                        val thumb = remember(item.imagePath) {
                            item.imagePath?.let { path ->
                                val f = File(path)
                                if (f.exists()) {
                                    runCatching {
                                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                        BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
                                    }.getOrNull()
                                } else null
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.keySurface)
                                .border(
                                    width = 1.dp,
                                    color = if (item.isPinned) palette.accent.copy(alpha = 0.7f) else palette.keyBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onPasteItem(item) }
                                .testTag("pinboard_panel_item_${item.id}")
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb,
                                    contentDescription = item.label.ifBlank { "Copied image" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = palette.keyHint,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onTogglePin(item) },
                                    modifier = Modifier.testTag("pinboard_pin_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = if (item.isPinned) "Unpin" else "Pin",
                                        tint = if (item.isPinned) palette.accent else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteItem(item.id) },
                                    modifier = Modifier.testTag("pinboard_del_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete image clip",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.keySurface)
                                .border(
                                    width = 1.dp,
                                    color = if (item.isPinned) palette.accent.copy(alpha = 0.55f) else palette.keyBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onPasteItem(item) }
                                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)
                                .testTag("pinboard_panel_item_${item.id}")
                        ) {
                            if (item.shortcut.isNotBlank()) {
                                Text(
                                    text = item.shortcut,
                                    color = palette.accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = item.content,
                                color = palette.keyText,
                                fontSize = 13.sp,
                                fontFamily = palette.fontFamily,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 17.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onTogglePin(item) },
                                    modifier = Modifier.testTag("pinboard_pin_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = if (item.isPinned) "Unpin" else "Pin",
                                        tint = if (item.isPinned) palette.accent else palette.keyHint.copy(alpha = 0.55f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteItem(item.id) },
                                    modifier = Modifier.testTag("pinboard_del_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete clip",
                                        tint = palette.keyHint.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var text by remember { mutableStateOf("") }
        var shortcut by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Pinboard Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Text or snippet") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = shortcut,
                        onValueChange = { shortcut = it },
                        label = { Text("Optional trigger (e.g. /mail)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (text.isNotBlank()) {
                            onAddNewPin(text, shortcut, shortcut.isNotBlank())
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("Pin")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}
