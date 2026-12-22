package com.example.ui.keyboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.KeyboardSettings
import com.example.data.model.ToolbarTool

enum class KeyboardPanel {
    KEYS,
    EMOJI,
    PINBOARD,
    TRANSLATOR,
    TOOLS,
    TEXT_EDIT,
    NUMPAD
}

@Composable
fun KeyboardToolbar(
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette,
    activePanel: KeyboardPanel,
    suggestions: List<String>,
    isTypingWord: Boolean,
    isListeningVoice: Boolean,
    onTogglePanel: (KeyboardPanel) -> Unit,
    onSuggestionTap: (String) -> Unit,
    onToolbarToolTap: (ToolbarTool) -> Unit,
    onVoiceTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left iconic flat 2x2 rounded-square grid button (exact Gboard look)
        Box(contentAlignment = Alignment.Center) {
            IconButton(
                onClick = {
                    if (activePanel == KeyboardPanel.KEYS) {
                        onTogglePanel(KeyboardPanel.TOOLS)
                    } else {
                        onTogglePanel(KeyboardPanel.KEYS)
                    }
                },
                modifier = Modifier.testTag("toolbar_menu_button")
            ) {
                Icon(
                    imageVector = if (activePanel != KeyboardPanel.KEYS) {
                        Icons.Rounded.KeyboardArrowLeft
                    } else {
                        Icons.Rounded.GridView
                    },
                    contentDescription = if (activePanel != KeyboardPanel.KEYS) "Back to keys" else "Open keyboard tools",
                    tint = palette.keyText,
                    modifier = Modifier.size(23.dp)
                )
            }
            // Subtle privacy status dot anchored cleanly on the grid button so it never overlaps tool icons
            if (settings.incognitoMode || settings.offlineOnlyMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                )
            }
        }

        // Center area: word suggestions (3 columns with vertical hairlines) OR pinned tool icons
        AnimatedContent(
            targetState = isTypingWord && settings.showWordSuggestions && activePanel == KeyboardPanel.KEYS,
            transitionSpec = {
                (fadeIn(tween(75, easing = LinearEasing)) togetherWith fadeOut(tween(50, easing = LinearEasing)))
                    .using(null)
            },
            label = "toolbar_content",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) { showSuggestions ->
            if (showSuggestions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    suggestions.forEachIndexed { index, suggestion ->
                        if (index > 0) {
                            VerticalDivider(
                                modifier = Modifier.height(22.dp),
                                thickness = 1.dp,
                                color = palette.keyText.copy(alpha = 0.22f)
                            )
                        }
                        val isCenterFocus = suggestions.size == 3 && index == 1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSuggestionTap(suggestion) }
                                .testTag("suggestion_chip_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = suggestion,
                                color = if (isCenterFocus || suggestions.size < 3 && index == 0) {
                                    palette.keyText
                                } else {
                                    palette.keyText.copy(alpha = 0.86f)
                                },
                                fontSize = 16.sp,
                                fontFamily = palette.fontFamily,
                                fontWeight = if (isCenterFocus) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                val tools = settings.pinnedToolbarTools
                    .mapNotNull { id -> ToolbarTool.entries.firstOrNull { it.id == id } }
                    .ifEmpty {
                        listOf(
                            ToolbarTool.TRANSLATE,
                            ToolbarTool.PINBOARD,
                            ToolbarTool.EMOJI,
                            ToolbarTool.TEXT_EDIT,
                            ToolbarTool.THEME
                        )
                    }
                    .take(5)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    tools.forEach { tool ->
                        val isActive = when (tool) {
                            ToolbarTool.TRANSLATE -> activePanel == KeyboardPanel.TRANSLATOR
                            ToolbarTool.PINBOARD -> activePanel == KeyboardPanel.PINBOARD
                            ToolbarTool.EMOJI -> activePanel == KeyboardPanel.EMOJI
                            ToolbarTool.TEXT_EDIT -> activePanel == KeyboardPanel.TEXT_EDIT
                            ToolbarTool.NUMPAD -> activePanel == KeyboardPanel.NUMPAD
                            ToolbarTool.INCOGNITO -> settings.incognitoMode
                            else -> false
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable { onToolbarToolTap(tool) }
                                .testTag("toolbar_tool_${tool.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) palette.accent else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = toolbarToolIcon(tool),
                                    contentDescription = tool.label,
                                    tint = if (isActive) palette.onAccent else palette.toolbarIcon,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right flat outlined mic button (exact Gboard aesthetic)
        IconButton(
            onClick = onVoiceTap,
            modifier = Modifier.testTag("toolbar_voice_button")
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isListeningVoice) palette.accent else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListeningVoice) Icons.Rounded.Close else Icons.Outlined.Mic,
                    contentDescription = if (isListeningVoice) "Stop voice input" else "Voice typing",
                    tint = if (isListeningVoice) palette.onAccent else palette.keyText,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

fun toolbarToolIcon(tool: ToolbarTool): ImageVector = when (tool) {
    ToolbarTool.TRANSLATE -> Icons.Rounded.Translate
    ToolbarTool.PINBOARD -> Icons.Rounded.ContentPaste
    ToolbarTool.EMOJI -> Icons.Rounded.EmojiEmotions
    ToolbarTool.TEXT_EDIT -> Icons.Rounded.OpenWith
    ToolbarTool.SHUFFLE_THEME -> Icons.Rounded.Shuffle
    ToolbarTool.ONE_HANDED -> Icons.Rounded.Smartphone
    ToolbarTool.THEME -> Icons.Rounded.Palette
    ToolbarTool.VOICE -> Icons.Rounded.Mic
    ToolbarTool.NUMPAD -> Icons.Rounded.Dialpad
    ToolbarTool.UNDO -> Icons.AutoMirrored.Rounded.Undo
    ToolbarTool.SETTINGS -> Icons.Rounded.Settings
    ToolbarTool.INCOGNITO -> Icons.Rounded.VisibilityOff
}
