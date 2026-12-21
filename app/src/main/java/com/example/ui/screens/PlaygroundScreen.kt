package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ToolbarTool
import com.example.ime.KeyboardSystemBridge
import com.example.ui.keyboard.KeyboardPanel
import com.example.ui.keyboard.KeyboardView
import com.example.ui.keyboard.rememberResolvedKeyboardPalette
import kotlinx.coroutines.delay

@Composable
fun PlaygroundScreen(
    viewModel: KeyCraftViewModel,
    onNavigateToThemes: () -> Unit,
    onNavigateToCustomize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pinboardItems by viewModel.pinboardItems.collectAsStateWithLifecycle()
    val playgroundText by viewModel.playgroundText.collectAsStateWithLifecycle()
    val activePanel by viewModel.activePanel.collectAsStateWithLifecycle()
    val shiftState by viewModel.shiftState.collectAsStateWithLifecycle()
    val keyPage by viewModel.keyPage.collectAsStateWithLifecycle()
    val isSelectMode by viewModel.isSelectMode.collectAsStateWithLifecycle()
    val translatorQuery by viewModel.translatorQuery.collectAsStateWithLifecycle()
    val translateState by viewModel.translateState.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val isTypingWord by viewModel.isTypingWord.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val isShufflingTheme by viewModel.isShufflingTheme.collectAsStateWithLifecycle()

    val palette = rememberResolvedKeyboardPalette(settings)
    var isListeningVoice by remember { mutableStateOf(false) }
    var voiceNotice by remember { mutableStateOf<String?>(null) }

    val imeEnabled = remember(activePanel) { KeyboardSystemBridge.isKeyboardEnabled(context) }
    val imeActive = remember(activePanel) { KeyboardSystemBridge.isKeyboardActive(context) }

    // Real SpeechRecognizer for Voice Typing
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListeningVoice = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListeningVoice = false }
            override fun onError(error: Int) {
                isListeningVoice = false
                voiceNotice = "Voice input unavailable right now"
            }
            override fun onResults(results: Bundle?) {
                isListeningVoice = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) viewModel.commitText("$spoken ")
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose { speechRecognizer?.destroy() }
    }

    val startVoice = {
        if (speechRecognizer == null) {
            voiceNotice = "Speech recognition unavailable on this device"
        } else if (isListeningVoice) {
            speechRecognizer.stopListening()
            isListeningVoice = false
        } else {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            runCatching {
                speechRecognizer.startListening(intent)
                isListeningVoice = true
            }.onFailure {
                isListeningVoice = false
                voiceNotice = "Could not launch microphone"
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoice() else voiceNotice = "Microphone permission needed for voice typing"
    }

    val onVoiceTap: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startVoice() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(statusMessage, voiceNotice) {
        if (statusMessage != null || voiceNotice != null) {
            delay(2200L)
            viewModel.consumeStatusMessage()
            voiceNotice = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            )
    ) {
        // Upper live preview & composer workspace
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "KeyCraft",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Private zero telemetry",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = when {
                                settings.offlineOnlyMode -> "Offline-Only · Zero Telemetry"
                                settings.incognitoMode -> "Incognito · Zero Telemetry"
                                settings.themeId == "dynamic_you" -> "Private · Material You Active"
                                else -> "Private · Zero Telemetry"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // System IME quick status pill
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (imeActive) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            if (!imeEnabled) KeyboardSystemBridge.launchKeyboardSettings(context)
                            else KeyboardSystemBridge.openPicker(context)
                        }
                        .testTag("ime_status_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (imeActive) Icons.Rounded.CheckCircle else Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = if (imeActive) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                imeActive -> "Active IME"
                                imeEnabled -> "Switch IME"
                                else -> "Enable IME"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (imeActive) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Quick interactive composer card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Test Composer",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${playgroundText.text.length} chars",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    BasicTextField(
                        value = playgroundText,
                        onValueChange = viewModel::onPlaygroundValueChanged,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 18.sp,
                            lineHeight = 25.sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playground_text_editor")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickActionPill(
                                label = "Translate",
                                icon = Icons.Rounded.Translate,
                                active = activePanel == KeyboardPanel.TRANSLATOR,
                                onClick = {
                                    viewModel.setActivePanel(KeyboardPanel.TRANSLATOR)
                                    viewModel.pullEditorTextIntoTranslator()
                                }
                            )
                            QuickActionPill(
                                label = "Pin",
                                icon = Icons.Rounded.PushPin,
                                active = false,
                                onClick = {
                                    if (playgroundText.text.isNotBlank()) {
                                        viewModel.addPinItem(playgroundText.text)
                                    }
                                }
                            )
                        }

                        Row {
                            IconButton(
                                onClick = viewModel::copySelection,
                                modifier = Modifier.testTag("composer_copy_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy text",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = viewModel::clearPlaygroundText,
                                modifier = Modifier.testTag("composer_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear text",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Transient toast/feedback chip
            val banner = voiceNotice ?: statusMessage
            AnimatedVisibility(visible = banner != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = banner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Quick studio shortcut row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onNavigateToThemes)
                        .testTag("shortcut_themes_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(palette.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = palette.onAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text("Theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = settings.themeId.replace("_", " ").replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !isShufflingTheme) { viewModel.shuffleRandomTheme() }
                        .testTag("playground_shuffle_theme_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isShufflingTheme) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle random theme",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onNavigateToCustomize)
                        .testTag("shortcut_layout_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Keyboard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text("Layout", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = "${settings.layoutType.displayName} · ${settings.keyHeightDp.toInt()}dp",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Docked live keyboard (identical engine used by the Android IME service)
        KeyboardView(
            settings = settings,
            palette = palette,
            activePanel = activePanel,
            shiftState = shiftState,
            keyPage = keyPage,
            suggestions = suggestions,
            isTypingWord = isTypingWord,
            isSelectMode = isSelectMode,
            isListeningVoice = isListeningVoice,
            pinboardItems = pinboardItems,
            translatorQuery = translatorQuery,
            translateState = translateState,
            onSetActivePanel = viewModel::setActivePanel,
            onTextCommit = viewModel::commitText,
            onEmojiCommit = viewModel::commitEmoji,
            onBackspace = viewModel::onBackspace,
            onDeleteWord = viewModel::onDeleteWord,
            onSpace = viewModel::onSpace,
            onMoveCursor = viewModel::moveCursor,
            onMoveHome = viewModel::moveCursorHome,
            onMoveEnd = viewModel::moveCursorEnd,
            onToggleSelectMode = viewModel::toggleSelectMode,
            onSelectAll = viewModel::selectAll,
            onCopy = viewModel::copySelection,
            onCut = viewModel::cutSelection,
            onPasteSystem = viewModel::pasteSystemClipboard,
            onEnter = viewModel::onEnter,
            onToggleShift = viewModel::toggleShift,
            onToggleCapsLock = viewModel::toggleCapsLock,
            onSetKeyPage = viewModel::setKeyPage,
            onSwitchLanguage = viewModel::cycleLayout,
            onSuggestionTap = viewModel::onSuggestionTap,
            onToolbarToolTap = { tool ->
                when (tool) {
                    ToolbarTool.TRANSLATE -> {
                        val next = if (activePanel == KeyboardPanel.TRANSLATOR) KeyboardPanel.KEYS else KeyboardPanel.TRANSLATOR
                        viewModel.setActivePanel(next)
                    }
                    ToolbarTool.PINBOARD -> {
                        val next = if (activePanel == KeyboardPanel.PINBOARD) KeyboardPanel.KEYS else KeyboardPanel.PINBOARD
                        viewModel.setActivePanel(next)
                    }
                    ToolbarTool.EMOJI -> {
                        val next = if (activePanel == KeyboardPanel.EMOJI) KeyboardPanel.KEYS else KeyboardPanel.EMOJI
                        viewModel.setActivePanel(next)
                    }
                    ToolbarTool.TEXT_EDIT -> {
                        val next = if (activePanel == KeyboardPanel.TEXT_EDIT) KeyboardPanel.KEYS else KeyboardPanel.TEXT_EDIT
                        viewModel.setActivePanel(next)
                    }
                    ToolbarTool.NUMPAD -> {
                        val next = if (activePanel == KeyboardPanel.NUMPAD) KeyboardPanel.KEYS else KeyboardPanel.NUMPAD
                        viewModel.setActivePanel(next)
                    }
                    ToolbarTool.ONE_HANDED -> {
                        viewModel.toggleOneHandedMode()
                        viewModel.setActivePanel(KeyboardPanel.KEYS)
                    }
                    ToolbarTool.SHUFFLE_THEME -> viewModel.shuffleRandomTheme()
                    ToolbarTool.THEME -> onNavigateToThemes()
                    ToolbarTool.SETTINGS -> onNavigateToCustomize()
                    ToolbarTool.VOICE -> onVoiceTap()
                    ToolbarTool.UNDO -> viewModel.undo()
                    ToolbarTool.INCOGNITO -> viewModel.toggleIncognitoMode()
                }
            },
            onVoiceTap = onVoiceTap,
            onToggleOneHandedSide = viewModel::switchOneHandedSide,
            onExpandOneHanded = { viewModel.updateSettings { it.copy(oneHandedSide = com.example.data.model.OneHandedSide.OFF) } },
            onToggleAutoSaveClipboard = { enabled -> viewModel.updateSettings { it.copy(autoSaveClipboard = enabled) } },
            onPastePinboardItem = viewModel::pastePinboardItem,
            onTogglePinItem = viewModel::togglePinItem,
            onDeletePinItem = viewModel::deletePinItem,
            onAddPinItem = { text, shortcut, isSnippet -> viewModel.addPinItem(text, shortcut, isSnippet) },
            onGrabSystemClipboard = viewModel::captureClipboard,
            onTranslatorQueryChange = viewModel::setTranslatorQuery,
            onTranslatorSourceChange = { code -> viewModel.updateSettings { it.copy(sourceLangCode = code) } },
            onTranslatorTargetChange = { code -> viewModel.updateSettings { it.copy(targetLangCode = code) } },
            onTranslatorSwap = viewModel::swapTranslatorLanguages,
            onTranslatorToneChange = { tone -> viewModel.updateSettings { it.copy(translateTone = tone) } },
            onTranslatorGo = viewModel::triggerTranslation,
            onTranslatorPullEditorText = viewModel::pullEditorTextIntoTranslator,
            onTranslatorInsert = viewModel::insertTranslationResult,
            onTranslatorSaveToPinboard = { result -> viewModel.addPinItem(result, label = "Translation") }
        )
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}
