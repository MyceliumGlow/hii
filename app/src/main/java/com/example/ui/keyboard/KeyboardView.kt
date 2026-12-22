package com.example.ui.keyboard

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.BackdropFocus
import com.example.data.model.BackdropStyle
import com.example.data.model.KeyboardSettings
import com.example.data.model.OneHandedSide
import com.example.data.model.PinboardItem
import com.example.data.model.ToolbarTool
import com.example.data.model.TranslateTone
import com.example.data.repository.RandomThemeRepository
import com.example.data.repository.TranslateUiState

@Composable
fun KeyboardView(
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette,
    activePanel: KeyboardPanel,
    shiftState: ShiftState,
    keyPage: KeyPage,
    suggestions: List<String>,
    isTypingWord: Boolean,
    isSelectMode: Boolean,
    isListeningVoice: Boolean,
    pinboardItems: List<PinboardItem>,
    translatorQuery: String,
    translateState: TranslateUiState,
    onSetActivePanel: (KeyboardPanel) -> Unit,
    onTextCommit: (String) -> Unit,
    onEmojiCommit: (String) -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    onSpace: () -> Unit,
    onMoveCursor: (dx: Int, dy: Int) -> Unit,
    onMoveHome: () -> Unit,
    onMoveEnd: () -> Unit,
    onToggleSelectMode: () -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPasteSystem: () -> Unit,
    onEnter: () -> Unit,
    onToggleShift: () -> Unit,
    onToggleCapsLock: () -> Unit,
    onSetKeyPage: (KeyPage) -> Unit,
    onSwitchLanguage: () -> Unit,
    onSuggestionTap: (String) -> Unit,
    onToolbarToolTap: (ToolbarTool) -> Unit,
    onVoiceTap: () -> Unit,
    onToggleOneHandedSide: () -> Unit,
    onExpandOneHanded: () -> Unit,
    onToggleAutoSaveClipboard: (Boolean) -> Unit,
    onPastePinboardItem: (PinboardItem) -> Unit,
    onTogglePinItem: (PinboardItem) -> Unit,
    onDeletePinItem: (Long) -> Unit,
    onAddPinItem: (content: String, shortcut: String, isSnippet: Boolean) -> Unit,
    onGrabSystemClipboard: () -> Unit,
    onTranslatorQueryChange: (String) -> Unit,
    onTranslatorSourceChange: (String) -> Unit,
    onTranslatorTargetChange: (String) -> Unit,
    onTranslatorSwap: () -> Unit,
    onTranslatorToneChange: (TranslateTone) -> Unit,
    onTranslatorGo: () -> Unit,
    onTranslatorPullEditorText: () -> Unit,
    onTranslatorInsert: (String) -> Unit,
    onTranslatorSaveToPinboard: (String) -> Unit,
    systemBottomInsetDp: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Load custom photo picked via Photo Picker or cached random API theme backdrop safely
    val customBitmap = remember(settings.customBackdropUri, settings.backdropStyle) {
        if (settings.backdropStyle == BackdropStyle.CUSTOM_PHOTO && !settings.customBackdropUri.isNullOrBlank()) {
            RandomThemeRepository.decodeBackdropBitmap(context, settings.customBackdropUri)?.asImageBitmap()
        } else null
    }

    val backdropAlignment = when (settings.backdropFocus) {
        BackdropFocus.TOP -> Alignment.TopCenter
        BackdropFocus.CENTER -> Alignment.Center
        BackdropFocus.BOTTOM -> Alignment.BottomCenter
    }
    val blurModifier = if (settings.backdropBlurDp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(settings.backdropBlurDp.dp)
    } else Modifier

    Box(modifier = modifier.fillMaxWidth()) {
        // Layer 1: Background (Solid / Gradient / Built-in Artwork / User Photo / Cached Random Image)
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.bgStart, palette.bgEnd)
                    )
                )
        )

        val layerMod = if (settings.backdropBlurDp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .then(blurModifier)
        } else Modifier

        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = backdropAlignment,
                modifier = Modifier
                    .matchParentSize()
                    .clip(androidx.compose.ui.graphics.RectangleShape)
                    .then(layerMod)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        (if (palette.isDark) Color.Black else Color.White)
                            .copy(alpha = settings.backdropDimAlpha.coerceIn(0f, 0.85f))
                    )
            )
        } else if (palette.backdropResId != null) {
            Image(
                painter = painterResource(id = palette.backdropResId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = backdropAlignment,
                modifier = Modifier
                    .matchParentSize()
                    .clip(androidx.compose.ui.graphics.RectangleShape)
                    .then(layerMod)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        (if (palette.isDark) Color.Black else Color.White)
                            .copy(alpha = palette.backdropDimAlpha.coerceIn(0f, 0.75f))
                    )
            )
        }

        // Layer 2: Keyboard Content (with optional One-Handed side rail + exact system nav bar clearance)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = settings.bottomPaddingDp.dp + systemBottomInsetDp)
        ) {
            if (settings.showToolbarStrip && activePanel != KeyboardPanel.TRANSLATOR) {
                KeyboardToolbar(
                    settings = settings,
                    palette = palette,
                    activePanel = activePanel,
                    suggestions = suggestions,
                    isTypingWord = isTypingWord,
                    isListeningVoice = isListeningVoice,
                    onTogglePanel = onSetActivePanel,
                    onSuggestionTap = onSuggestionTap,
                    onToolbarToolTap = onToolbarToolTap,
                    onVoiceTap = onVoiceTap
                )
            }

            AnimatedVisibility(
                visible = activePanel == KeyboardPanel.TRANSLATOR,
                enter = fadeIn(tween(95)) + expandVertically(tween(115, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(65)) + shrinkVertically(tween(85, easing = FastOutSlowInEasing))
            ) {
                TranslatorBar(
                    sourceLangCode = settings.sourceLangCode,
                    targetLangCode = settings.targetLangCode,
                    tone = settings.translateTone,
                    queryText = translatorQuery,
                    translateState = translateState,
                    palette = palette,
                    onQueryChange = onTranslatorQueryChange,
                    onSelectSourceLang = onTranslatorSourceChange,
                    onSelectTargetLang = onTranslatorTargetChange,
                    onSwapLanguages = onTranslatorSwap,
                    onSelectTone = onTranslatorToneChange,
                    onTranslateNow = onTranslatorGo,
                    onPullEditorText = onTranslatorPullEditorText,
                    onInsertResult = onTranslatorInsert,
                    onSaveResultToPinboard = onTranslatorSaveToPinboard,
                    onClose = { onSetActivePanel(KeyboardPanel.KEYS) }
                )
            }

            val panelGroup = if (activePanel == KeyboardPanel.TRANSLATOR) KeyboardPanel.KEYS else activePanel
            val mainBody: @Composable (Modifier) -> Unit = { bodyMod ->
                AnimatedContent(
                    targetState = panelGroup,
                    transitionSpec = {
                        (fadeIn(tween(85, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(55, easing = LinearEasing))).using(null)
                    },
                    label = "keyboard_panel_switch",
                    modifier = bodyMod
                ) { panel ->
                    when (panel) {
                        KeyboardPanel.KEYS, KeyboardPanel.TRANSLATOR -> KeyGrid(
                            settings = settings,
                            palette = palette,
                            shiftState = shiftState,
                            keyPage = keyPage,
                            onTextCommit = onTextCommit,
                            onBackspace = onBackspace,
                            onDeleteWord = onDeleteWord,
                            onSpace = onSpace,
                            onMoveCursorBy = { dx -> onMoveCursor(dx, 0) },
                            onEnter = onEnter,
                            onToggleShift = onToggleShift,
                            onToggleCapsLock = onToggleCapsLock,
                            onSetKeyPage = onSetKeyPage,
                            onOpenEmoji = { onSetActivePanel(KeyboardPanel.EMOJI) },
                            onSwitchLanguage = onSwitchLanguage,
                            modifier = Modifier.padding(top = 4.dp)
                        )

                        KeyboardPanel.EMOJI -> EmojiPanel(
                            settings = settings,
                            palette = palette,
                            onEmojiTap = onEmojiCommit,
                            onBackspaceTap = onBackspace,
                            onBackToKeys = { onSetActivePanel(KeyboardPanel.KEYS) }
                        )

                        KeyboardPanel.PINBOARD -> PinboardPanel(
                            items = pinboardItems,
                            autoSaveEnabled = settings.autoSaveClipboard,
                            palette = palette,
                            onToggleAutoSave = onToggleAutoSaveClipboard,
                            onPasteItem = onPastePinboardItem,
                            onTogglePin = onTogglePinItem,
                            onDeleteItem = onDeletePinItem,
                            onAddNewPin = onAddPinItem,
                            onGrabSystemClipboard = onGrabSystemClipboard
                        )

                        KeyboardPanel.TOOLS -> ToolDrawerPanel(
                            settings = settings,
                            palette = palette,
                            onToolTap = onToolbarToolTap
                        )

                        KeyboardPanel.TEXT_EDIT -> TextEditPanel(
                            palette = palette,
                            isSelectMode = isSelectMode,
                            onToggleSelectMode = onToggleSelectMode,
                            onMoveCursor = onMoveCursor,
                            onMoveHome = onMoveHome,
                            onMoveEnd = onMoveEnd,
                            onSelectAll = onSelectAll,
                            onCopy = onCopy,
                            onPaste = onPasteSystem,
                            onCut = onCut,
                            onBackspace = onBackspace
                        )

                        KeyboardPanel.NUMPAD -> NumpadPanel(
                            settings = settings,
                            palette = palette,
                            onTextCommit = onTextCommit,
                            onBackspace = onBackspace,
                            onEnter = onEnter,
                            onBackToLetters = { onSetActivePanel(KeyboardPanel.KEYS) }
                        )
                    }
                }
            }

            if (settings.oneHandedSide != OneHandedSide.OFF) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.oneHandedSide == OneHandedSide.RIGHT) {
                        OneHandedRail(
                            isOnRight = true,
                            palette = palette,
                            onSwitchSide = onToggleOneHandedSide,
                            onExpand = onExpandOneHanded
                        )
                    }
                    mainBody(Modifier.weight(1f))
                    if (settings.oneHandedSide == OneHandedSide.LEFT) {
                        OneHandedRail(
                            isOnRight = false,
                            palette = palette,
                            onSwitchSide = onToggleOneHandedSide,
                            onExpand = onExpandOneHanded
                        )
                    }
                }
            } else {
                mainBody(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun OneHandedRail(
    isOnRight: Boolean,
    palette: ResolvedKeyboardPalette,
    onSwitchSide: () -> Unit,
    onExpand: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(48.dp)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        IconButton(
            onClick = onExpand,
            modifier = Modifier.testTag("one_handed_expand")
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInFull,
                contentDescription = "Expand keyboard",
                tint = palette.toolbarIcon,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(
            onClick = onSwitchSide,
            modifier = Modifier.testTag("one_handed_switch")
        ) {
            Icon(
                imageVector = if (isOnRight) {
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft
                } else {
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight
                },
                contentDescription = "Switch one-handed side",
                tint = palette.accent,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
