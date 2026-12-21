package com.example.ui.keyboard

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.example.data.content.EmojiCatalog
import com.example.data.model.KeyboardSettings

private enum class EmojiSubTab(val label: String) {
    EMOJI("😀"),
    KAOMOJI("^_^"),
    SYMBOLS("Ω#")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiPanel(
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette,
    onEmojiTap: (String) -> Unit,
    onBackspaceTap: () -> Unit,
    onBackToKeys: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var activeSubTab by remember { mutableStateOf(EmojiSubTab.EMOJI) }
    var selectedCategoryId by remember { mutableStateOf("recents") }
    var searchQuery by remember { mutableStateOf("") }
    var skinToneTarget by remember { mutableStateOf<String?>(null) }

    val triggerTap: (String) -> Unit = { glyph ->
        if (settings.hapticEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        onEmojiTap(glyph)
    }

    val displayedEmojis = remember(searchQuery, selectedCategoryId, settings.recentEmojis) {
        when {
            searchQuery.isNotBlank() -> EmojiCatalog.search(searchQuery)
            selectedCategoryId == "recents" -> settings.recentEmojis
            else -> EmojiCatalog.categories.firstOrNull { it.id == selectedCategoryId }?.emojis
                ?: settings.recentEmojis
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(292.dp)
            .padding(horizontal = 6.dp)
    ) {
        // Search bar row (Gboard style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(palette.keySurface)
                .border(1.dp, palette.keyBorder, RoundedCornerShape(19.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search emojis",
                tint = palette.keyHint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Search emojis (happy, fire, cat, love…)",
                        color = palette.keyHint,
                        fontSize = 13.sp,
                        fontFamily = palette.fontFamily
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    textStyle = TextStyle(
                        color = palette.keyText,
                        fontSize = 13.sp,
                        fontFamily = palette.fontFamily
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emoji_search_input")
                )
            }
            if (searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { searchQuery = "" },
                    modifier = Modifier.testTag("emoji_search_clear")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = palette.keyHint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Category icon strip (when on Emoji sub-tab & not searching)
        if (activeSubTab == EmojiSubTab.EMOJI && searchQuery.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Recents clock tab
                val recentsSelected = selectedCategoryId == "recents"
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (recentsSelected) palette.accent.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { selectedCategoryId = "recents" }
                        .testTag("emoji_cat_recents"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = "Recent emojis",
                        tint = if (recentsSelected) palette.accent else palette.keyHint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                EmojiCatalog.categories.forEach { cat ->
                    val selected = selectedCategoryId == cat.id
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) palette.accent.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { selectedCategoryId = cat.id }
                            .testTag("emoji_cat_${cat.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.iconGlyph,
                            fontSize = 18.sp
                        )
                    }
                }
            }
        }

        // Content grid
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (activeSubTab) {
                EmojiSubTab.EMOJI -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(settings.emojiColumns.coerceIn(6, 9)),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(displayedEmojis) { emoji ->
                            val hasSkinTones = EmojiCatalog.skinToneCapable.contains(emoji)
                            Box(
                                modifier = Modifier
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .combinedClickable(
                                        onClick = { triggerTap(emoji) },
                                        onLongClick = {
                                            if (hasSkinTones) {
                                                if (settings.hapticEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                skinToneTarget = emoji
                                            }
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = emoji,
                                    fontSize = settings.emojiSize.spValue.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Skin tone selector popup
                    skinToneTarget?.let { baseEmoji ->
                        Popup(
                            alignment = Alignment.Center,
                            onDismissRequest = { skinToneTarget = null }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = palette.keySurface,
                                shadowElevation = 10.dp,
                                modifier = Modifier.border(1.dp, palette.keyBorder, RoundedCornerShape(24.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    EmojiCatalog.skinToneModifiers.forEach { mod ->
                                        val variant = baseEmoji + mod
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    triggerTap(variant)
                                                    skinToneTarget = null
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = variant, fontSize = 26.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                EmojiSubTab.KAOMOJI -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(EmojiCatalog.kaomojis) { kao ->
                            Box(
                                modifier = Modifier
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.keySurface)
                                    .border(1.dp, palette.keyBorder, RoundedCornerShape(12.dp))
                                    .clickable { triggerTap(kao) }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = kao,
                                    color = palette.keyText,
                                    fontSize = 14.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                EmojiSubTab.SYMBOLS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(7),
                        contentPadding = PaddingValues(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(EmojiCatalog.unicodeSymbols) { sym ->
                            Box(
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.keySurface.copy(alpha = 0.7f))
                                    .clickable { triggerTap(sym) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sym,
                                    color = palette.keyText,
                                    fontSize = 18.sp,
                                    fontFamily = palette.fontFamily
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Gboard switcher pill bar: ABC | Emoji | Kaomoji | Symbols | Backspace
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.specialKey)
                    .clickable(onClick = onBackToKeys)
                    .padding(horizontal = 16.dp)
                    .testTag("emoji_back_abc"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ABC",
                    color = palette.keyText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = palette.fontFamily
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.specialKey.copy(alpha = 0.55f))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmojiSubTab.entries.forEach { tab ->
                    val selected = tab == activeSubTab
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) palette.accent else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { activeSubTab = tab }
                            .padding(horizontal = 14.dp)
                            .testTag("emoji_subtab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) palette.onAccent else palette.keyText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            IconButton(
                onClick = onBackspaceTap,
                modifier = Modifier.testTag("emoji_backspace")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.specialKey),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        tint = palette.keyText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
