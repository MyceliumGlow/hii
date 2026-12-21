package com.example.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LanguageOption
import com.example.data.model.SupportedLanguages
import com.example.data.model.TranslateTone
import com.example.data.repository.TranslateUiState

@Composable
fun TranslatorBar(
    sourceLangCode: String,
    targetLangCode: String,
    tone: TranslateTone,
    queryText: String,
    translateState: TranslateUiState,
    palette: ResolvedKeyboardPalette,
    onQueryChange: (String) -> Unit,
    onSelectSourceLang: (String) -> Unit,
    onSelectTargetLang: (String) -> Unit,
    onSwapLanguages: () -> Unit,
    onSelectTone: (TranslateTone) -> Unit,
    onTranslateNow: () -> Unit,
    onPullEditorText: () -> Unit,
    onInsertResult: (String) -> Unit,
    onSaveResultToPinboard: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sourceLang = SupportedLanguages.findByCode(sourceLangCode)
    val targetLang = SupportedLanguages.findByCode(targetLangCode)
    var showSourceMenu by remember { mutableStateOf(false) }
    var showTargetMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.panelSurface.copy(alpha = 0.96f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Top language selector row (exact Gboard translate strip feel)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                LanguageChip(
                    option = sourceLang,
                    palette = palette,
                    testTag = "translator_source_lang",
                    onClick = { showSourceMenu = true }
                )
                DropdownMenu(
                    expanded = showSourceMenu,
                    onDismissRequest = { showSourceMenu = false }
                ) {
                    SupportedLanguages.sourceOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text("${option.flag}  ${option.name}") },
                            onClick = {
                                onSelectSourceLang(option.code)
                                showSourceMenu = false
                            },
                            trailingIcon = if (option.code == sourceLangCode) {
                                { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            IconButton(
                onClick = onSwapLanguages,
                modifier = Modifier.testTag("translator_swap_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = "Swap languages",
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                LanguageChip(
                    option = targetLang,
                    palette = palette,
                    testTag = "translator_target_lang",
                    onClick = { showTargetMenu = true }
                )
                DropdownMenu(
                    expanded = showTargetMenu,
                    onDismissRequest = { showTargetMenu = false }
                ) {
                    SupportedLanguages.all.forEach { option ->
                        DropdownMenuItem(
                            text = { Text("${option.flag}  ${option.name}") },
                            onClick = {
                                onSelectTargetLang(option.code)
                                showTargetMenu = false
                            },
                            trailingIcon = if (option.code == targetLangCode) {
                                { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("translator_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close translator",
                    tint = palette.toolbarIcon,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Input box row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.keySurface)
                .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (queryText.isEmpty()) {
                    Text(
                        text = "Type here to translate…",
                        color = palette.keyHint,
                        fontSize = 14.sp,
                        fontFamily = palette.fontFamily
                    )
                }
                BasicTextField(
                    value = queryText,
                    onValueChange = onQueryChange,
                    textStyle = TextStyle(
                        color = palette.keyText,
                        fontSize = 14.sp,
                        fontFamily = palette.fontFamily
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translator_query_input")
                )
            }

            if (queryText.isEmpty()) {
                Text(
                    text = "From box",
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onPullEditorText() }
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .testTag("translator_pull_text")
                )
            } else {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("translator_clear_input")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear text",
                        tint = palette.keyHint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            IconButton(
                onClick = onTranslateNow,
                modifier = Modifier.testTag("translator_go_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Translate",
                        tint = palette.onAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Tone pills row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TranslateTone.entries.forEach { t ->
                val selected = t == tone
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) palette.accent.copy(alpha = 0.2f) else palette.specialKey.copy(alpha = 0.6f))
                        .border(
                            width = 1.dp,
                            color = if (selected) palette.accent else palette.keyBorder,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelectTone(t) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("translator_tone_${t.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = t.label,
                        color = if (selected) palette.accent else palette.keyHint,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontFamily = palette.fontFamily
                    )
                }
            }
        }

        // Live streaming output / error state
        when (translateState) {
            is TranslateUiState.Idle -> Unit
            is TranslateUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.specialKey.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Translating to ${targetLang.name}…",
                        color = palette.keyHint,
                        fontSize = 13.sp,
                        fontFamily = palette.fontFamily
                    )
                }
            }
            is TranslateUiState.Streaming, is TranslateUiState.Success -> {
                val resultText = when (translateState) {
                    is TranslateUiState.Streaming -> translateState.text
                    is TranslateUiState.Success -> translateState.text
                    else -> ""
                }
                val isFinal = translateState is TranslateUiState.Success
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accent.copy(alpha = 0.13f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${targetLang.flag} ${targetLang.name}",
                                color = palette.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = resultText,
                                color = palette.keyText,
                                fontSize = 14.sp,
                                fontFamily = palette.fontFamily,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isFinal) {
                            IconButton(
                                onClick = { onSaveResultToPinboard(resultText) },
                                modifier = Modifier.testTag("translator_save_pinboard")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = "Save translation to pinboard",
                                    tint = palette.keyHint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Insert",
                                color = palette.onAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accent)
                                    .clickable { onInsertResult(resultText) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("translator_insert_button")
                            )
                        }
                    }
                }
            }
            is TranslateUiState.Error -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.specialKey)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = translateState.message,
                        color = palette.keyText,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onTranslateNow,
                        modifier = Modifier.testTag("translator_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry translation",
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageChip(
    option: LanguageOption,
    palette: ResolvedKeyboardPalette,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.specialKey.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${option.flag} ${option.nativeLabel}",
            color = palette.keyText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = palette.fontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
