package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.EmojiSizeOption
import com.example.data.model.KeyFontChoice
import com.example.data.model.KeyboardLayoutType
import com.example.data.model.SupportedLanguages
import com.example.data.model.ToolbarTool
import com.example.data.model.TranslateTone
import com.example.ime.KeyboardSystemBridge

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeScreen(
    viewModel: KeyCraftViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val imeEnabled = remember(settings) { KeyboardSystemBridge.isKeyboardEnabled(context) }
    val imeActive = remember(settings) { KeyboardSystemBridge.isKeyboardActive(context) }

    var showSourceMenu by remember { mutableStateOf(false) }
    var showTargetMenu by remember { mutableStateOf(false) }
    var showWipeConfirmDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Customize",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Fine-tune geometry, fonts, gestures, haptics, toolbar & translator",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // System Keyboard Setup Card
        item {
            SectionCard(
                title = "System Keyboard Setup",
                icon = Icons.Rounded.Keyboard
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (imeActive) Icons.Rounded.CheckCircle else Icons.Rounded.Keyboard,
                        contentDescription = null,
                        tint = if (imeActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = when {
                            imeActive -> "KeyCraft is active as your default keyboard."
                            imeEnabled -> "Enabled! Tap Switch to select KeyCraft anywhere."
                            else -> "Enable KeyCraft in Android Settings to use it system-wide."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { KeyboardSystemBridge.launchKeyboardSettings(context) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customize_enable_ime_button")
                    ) {
                        Text(if (imeEnabled) "Settings" else "Enable")
                    }
                    OutlinedButton(
                        onClick = { KeyboardSystemBridge.openPicker(context) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customize_select_ime_button")
                    ) {
                        Text("Switch Input")
                    }
                }
            }
        }

        // Strict Privacy & Zero Telemetry Card
        item {
            SectionCard(
                title = "Privacy & Zero Telemetry",
                icon = Icons.Rounded.Shield
            ) {
                Text(
                    text = "No analytics, no ads, no tracking IDs, and no cloud backups. Password fields and sensitive clipboard items are automatically ignored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ToggleSettingRow(
                    title = "Offline-Only Mode",
                    subtitle = "Disables cloud translation so nothing ever leaves your device",
                    checked = settings.offlineOnlyMode,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(offlineOnlyMode = c) } }
                )
                ToggleSettingRow(
                    title = "Incognito Mode",
                    subtitle = "Pauses clipboard auto-save and recent emoji history",
                    checked = settings.incognitoMode,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(incognitoMode = c) } }
                )
                OutlinedButton(
                    onClick = { showWipeConfirmDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wipe_all_data_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Wipe All Local Data")
                }
            }
        }

        // Layout & Geometry
        item {
            SectionCard(
                title = "Layout & Dimensions",
                icon = Icons.Rounded.Tune
            ) {
                Text(
                    text = "Key Arrangement",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeyboardLayoutType.entries.forEach { layout ->
                        FilterChip(
                            selected = settings.layoutType == layout,
                            onClick = { viewModel.updateSettings { it.copy(layoutType = layout) } },
                            label = { Text(layout.displayName) },
                            modifier = Modifier.testTag("layout_chip_${layout.name.lowercase()}")
                        )
                    }
                }

                SliderRow(
                    label = "Key Height",
                    valueText = "${settings.keyHeightDp.toInt()} dp",
                    value = settings.keyHeightDp,
                    range = 38f..66f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(keyHeightDp = v) } }
                )
                SliderRow(
                    label = "Key Corner Radius",
                    valueText = "${settings.keyCornerRadiusDp.toInt()} dp",
                    value = settings.keyCornerRadiusDp,
                    range = 0f..24f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(keyCornerRadiusDp = v) } }
                )
                SliderRow(
                    label = "Horizontal Key Gap",
                    valueText = "${settings.keyHorizontalGapDp.toInt()} dp",
                    value = settings.keyHorizontalGapDp,
                    range = 2f..10f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(keyHorizontalGapDp = v) } }
                )
                SliderRow(
                    label = "Vertical Row Gap",
                    valueText = "${settings.keyVerticalGapDp.toInt()} dp",
                    value = settings.keyVerticalGapDp,
                    range = 4f..14f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(keyVerticalGapDp = v) } }
                )
                SliderRow(
                    label = "Bottom Chin Offset",
                    valueText = "${settings.bottomPaddingDp.toInt()} dp",
                    value = settings.bottomPaddingDp,
                    range = 0f..28f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(bottomPaddingDp = v) } }
                )

                Text(
                    text = "Key Font Family",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeyFontChoice.entries.forEach { font ->
                        FilterChip(
                            selected = settings.keyFontChoice == font,
                            onClick = { viewModel.updateSettings { it.copy(keyFontChoice = font) } },
                            label = { Text(font.displayName) }
                        )
                    }
                }
                SliderRow(
                    label = "Key Label Size",
                    valueText = "${settings.keyFontSizeSp.toInt()} sp",
                    value = settings.keyFontSizeSp,
                    range = 16f..28f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(keyFontSizeSp = v) } }
                )
                ToggleSettingRow(
                    title = "Bold Key Labels",
                    checked = settings.boldKeyLabels,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(boldKeyLabels = c) } }
                )
            }
        }

        // Rows & Keys
        item {
            SectionCard(
                title = "Rows & Toolbar Shortcuts",
                icon = Icons.Rounded.ViewQuilt
            ) {
                ToggleSettingRow(
                    title = "Dedicated Number Row",
                    subtitle = "Always display 1–0 above letters",
                    checked = settings.showNumberRow,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(showNumberRow = c) } }
                )
                ToggleSettingRow(
                    title = "Long-Press Symbol Hints",
                    subtitle = "Subtle secondary hints in key corners",
                    checked = settings.showHintSymbols,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(showHintSymbols = c) } }
                )
                ToggleSettingRow(
                    title = "Top Toolbar & Suggestion Strip",
                    checked = settings.showToolbarStrip,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(showToolbarStrip = c) } }
                )
                ToggleSettingRow(
                    title = "Show Emoji Key",
                    checked = settings.showEmojiKey,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(showEmojiKey = c) } }
                )
                ToggleSettingRow(
                    title = "Combined Emoji & Comma Key",
                    subtitle = "Tap for comma, hold for emoji picker (classic style)",
                    checked = settings.combinedEmojiCommaKey,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(combinedEmojiCommaKey = c) } }
                )
                ToggleSettingRow(
                    title = "Pill-Shaped Corner Keys",
                    subtitle = "Full capsule rounding on ?123 and Enter keys",
                    checked = settings.pillCornerActionKeys,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(pillCornerActionKeys = c) } }
                )
                ToggleSettingRow(
                    title = "Show Language Globe Key",
                    subtitle = "Quick-cycles QWERTY, AZERTY, Dvorak & Colemak",
                    checked = settings.showGlobeKey,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(showGlobeKey = c) } }
                )

                Text(
                    text = "Pinned Toolbar Tools",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToolbarTool.entries.forEach { tool ->
                        val active = tool.id in settings.pinnedToolbarTools
                        FilterChip(
                            selected = active,
                            onClick = { viewModel.toggleToolbarTool(tool) },
                            label = { Text(tool.label) }
                        )
                    }
                }
            }
        }

        // Typing & Gestures
        item {
            SectionCard(
                title = "Typing & Gestures",
                icon = Icons.Rounded.Gesture
            ) {
                ToggleSettingRow(
                    title = "Auto-Capitalize",
                    subtitle = "Capitalize after sentence punctuation",
                    checked = settings.autoCapitalize,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(autoCapitalize = c) } }
                )
                ToggleSettingRow(
                    title = "Double-Space Period",
                    subtitle = "Insert a period when tapping space twice",
                    checked = settings.doubleSpacePeriod,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(doubleSpacePeriod = c) } }
                )
                ToggleSettingRow(
                    title = "Spacebar Cursor Control",
                    subtitle = "Slide across spacebar to move cursor smoothly",
                    checked = settings.spacebarCursorControl,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(spacebarCursorControl = c) } }
                )
                ToggleSettingRow(
                    title = "Swipe Backspace to Delete Word",
                    subtitle = "Flick left from backspace to erase previous word",
                    checked = settings.backspaceSwipeDelete,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(backspaceSwipeDelete = c) } }
                )
                ToggleSettingRow(
                    title = "Glide Typing Trail",
                    subtitle = "Accent stroke animation while sliding over keys",
                    checked = settings.glideTypingTrail,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(glideTypingTrail = c) } }
                )
                ToggleSettingRow(
                    title = "Key Press Popup Preview",
                    subtitle = "Floating character bubble above pressed key",
                    checked = settings.keyPopupPreview,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(keyPopupPreview = c) } }
                )
                ToggleSettingRow(
                    title = "Word Suggestions",
                    checked = settings.showWordSuggestions,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(showWordSuggestions = c) } }
                )
                ToggleSettingRow(
                    title = "Emoji Suggestions",
                    subtitle = "Suggest matching emojis while typing words",
                    checked = settings.showEmojiSuggestions,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(showEmojiSuggestions = c) } }
                )
            }
        }

        // Haptics & Sound
        item {
            SectionCard(
                title = "Haptics & Sound",
                icon = Icons.Rounded.Vibration
            ) {
                ToggleSettingRow(
                    title = "Haptic Vibration on Keypress",
                    checked = settings.hapticEnabled,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(hapticEnabled = c) } }
                )
                if (settings.hapticEnabled) {
                    SliderRow(
                        label = "Vibration Strength",
                        valueText = "${settings.hapticDurationMs.toInt()} ms",
                        value = settings.hapticDurationMs,
                        range = 6f..40f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(hapticDurationMs = v) } }
                    )
                }
                ToggleSettingRow(
                    title = "Sound on Keypress",
                    checked = settings.soundEnabled,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(soundEnabled = c) } }
                )
                if (settings.soundEnabled) {
                    SliderRow(
                        label = "Sound Volume",
                        valueText = "${(settings.soundVolume * 100).toInt()}%",
                        value = settings.soundVolume,
                        range = 0.05f..1f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(soundVolume = v) } }
                    )
                }
            }
        }

        // Emoji Section Preferences
        item {
            SectionCard(
                title = "Emoji Preferences",
                icon = Icons.Rounded.EmojiEmotions
            ) {
                Text(
                    text = "Emoji Icon Size",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmojiSizeOption.entries.forEach { sizeOpt ->
                        FilterChip(
                            selected = settings.emojiSize == sizeOpt,
                            onClick = { viewModel.updateSettings { it.copy(emojiSize = sizeOpt) } },
                            label = { Text(sizeOpt.displayName) }
                        )
                    }
                }
                SliderRow(
                    label = "Emojis Per Row",
                    valueText = "${settings.emojiColumns} columns",
                    value = settings.emojiColumns.toFloat(),
                    range = 6f..9f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(emojiColumns = v.toInt()) } }
                )
            }
        }

        // Translator Preferences
        item {
            SectionCard(
                title = "Built-In Translator Defaults",
                icon = Icons.Rounded.Translate
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { showSourceMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val src = SupportedLanguages.findByCode(settings.sourceLangCode)
                            Text("${src.flag} ${src.nativeLabel}")
                        }
                        DropdownMenu(expanded = showSourceMenu, onDismissRequest = { showSourceMenu = false }) {
                            SupportedLanguages.sourceOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text("${option.flag} ${option.name}") },
                                    onClick = {
                                        viewModel.updateSettings { it.copy(sourceLangCode = option.code) }
                                        showSourceMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { showTargetMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val dst = SupportedLanguages.findByCode(settings.targetLangCode)
                            Text("${dst.flag} ${dst.nativeLabel}")
                        }
                        DropdownMenu(expanded = showTargetMenu, onDismissRequest = { showTargetMenu = false }) {
                            SupportedLanguages.all.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text("${option.flag} ${option.name}") },
                                    onClick = {
                                        viewModel.updateSettings { it.copy(targetLangCode = option.code) }
                                        showTargetMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Default Translation Tone",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TranslateTone.entries.forEach { tone ->
                        FilterChip(
                            selected = settings.translateTone == tone,
                            onClick = { viewModel.updateSettings { it.copy(translateTone = tone) } },
                            label = { Text(tone.label) }
                        )
                    }
                }

                ToggleSettingRow(
                    title = "Auto-Save Translations to Pinboard",
                    checked = settings.autoSaveTranslations,
                    onCheckedChange = { c -> viewModel.updateSettings { it.copy(autoSaveTranslations = c) } }
                )
            }
        }

        // Reset All
        item {
            OutlinedButton(
                onClick = viewModel::resetSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_all_settings_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reset All Customizations")
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showWipeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showWipeConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = "Warning",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete all local data?") },
            text = {
                Text(
                    "This will permanently delete all pinned text & image clips, clipboard history, saved custom themes, downloaded backdrop images, and reset all keyboard preferences. This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeConfirmDialog = false
                        viewModel.wipeAllLocalData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_wipe_all_data_button")
                ) {
                    Text("Delete Everything")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showWipeConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_wipe_all_data_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}
