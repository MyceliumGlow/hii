package com.example.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.KeyboardSettings
import com.example.data.model.OneHandedSide
import com.example.data.model.ToolbarTool

@Composable
fun ToolDrawerPanel(
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette,
    onToolTap: (ToolbarTool) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp)
    ) {
        items(ToolbarTool.entries) { tool ->
            val isActive = when (tool) {
                ToolbarTool.ONE_HANDED -> settings.oneHandedSide != OneHandedSide.OFF
                ToolbarTool.INCOGNITO -> settings.incognitoMode
                else -> false
            }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onToolTap(tool) }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
                    .testTag("drawer_tool_${tool.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isActive) palette.accent else palette.specialKey),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = toolbarToolIcon(tool),
                        contentDescription = tool.label,
                        tint = if (isActive) palette.onAccent else palette.keyText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = tool.label,
                    color = palette.keyText,
                    fontSize = 11.sp,
                    fontFamily = palette.fontFamily,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}
