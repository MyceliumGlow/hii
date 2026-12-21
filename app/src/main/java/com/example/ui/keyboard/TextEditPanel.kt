package com.example.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TextEditPanel(
    palette: ResolvedKeyboardPalette,
    isSelectMode: Boolean,
    onToggleSelectMode: () -> Unit,
    onMoveCursor: (dx: Int, dy: Int) -> Unit,
    onMoveHome: () -> Unit,
    onMoveEnd: () -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onCut: () -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(236.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Left column: Home / End / Select All
        Column(
            modifier = Modifier
                .weight(0.9f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextEditActionKey(
                label = "Select All",
                icon = Icons.Rounded.SelectAll,
                palette = palette,
                shape = shape,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("edit_select_all"),
                onClick = onSelectAll
            )
            TextEditActionKey(
                label = "Start",
                icon = null,
                palette = palette,
                shape = shape,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("edit_home"),
                onClick = onMoveHome
            )
            TextEditActionKey(
                label = "End",
                icon = null,
                palette = palette,
                shape = shape,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("edit_end"),
                onClick = onMoveEnd
            )
        }

        // Center D-Pad
        Column(
            modifier = Modifier
                .weight(1.9f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(palette.keySurface)
                    .clickable { onMoveCursor(0, -1) }
                    .testTag("edit_arrow_up"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, "Move up", tint = palette.keyText, modifier = Modifier.size(28.dp))
            }

            Row(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(shape)
                        .background(palette.keySurface)
                        .clickable { onMoveCursor(-1, 0) }
                        .testTag("edit_arrow_left"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Move left", tint = palette.keyText, modifier = Modifier.size(28.dp))
                }

                Box(
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                        .clip(shape)
                        .background(if (isSelectMode) palette.accent else palette.specialKey)
                        .clickable(onClick = onToggleSelectMode)
                        .testTag("edit_toggle_select"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSelectMode) "Selecting" else "Select",
                        color = if (isSelectMode) palette.onAccent else palette.keyText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = palette.fontFamily
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(shape)
                        .background(palette.keySurface)
                        .clickable { onMoveCursor(1, 0) }
                        .testTag("edit_arrow_right"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Move right", tint = palette.keyText, modifier = Modifier.size(28.dp))
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(palette.keySurface)
                    .clickable { onMoveCursor(0, 1) }
                    .testTag("edit_arrow_down"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Move down", tint = palette.keyText, modifier = Modifier.size(28.dp))
            }
        }

        // Right column: Copy / Cut / Paste / Backspace
        Column(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextEditActionKey(
                label = "Copy",
                icon = Icons.Rounded.ContentCopy,
                palette = palette,
                shape = shape,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("edit_copy"),
                onClick = onCopy
            )
            TextEditActionKey(
                label = "Cut",
                icon = Icons.Rounded.ContentCut,
                palette = palette,
                shape = shape,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("edit_cut"),
                onClick = onCut
            )
            TextEditActionKey(
                label = "Paste",
                icon = Icons.Rounded.ContentPaste,
                palette = palette,
                shape = shape,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("edit_paste"),
                onClick = onPaste
            )
            Box(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(palette.specialKey)
                    .clickable(onClick = onBackspace)
                    .testTag("edit_backspace"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.Backspace, "Backspace", tint = palette.keyText, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun TextEditActionKey(
    label: String,
    icon: ImageVector?,
    palette: ResolvedKeyboardPalette,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.specialKey)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = palette.keyText, modifier = Modifier.size(18.dp))
        }
        Text(
            text = label,
            color = palette.keyText,
            fontSize = 11.sp,
            fontFamily = palette.fontFamily,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
