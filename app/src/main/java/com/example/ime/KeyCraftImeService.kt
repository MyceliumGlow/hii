package com.example.ime

import android.content.ClipDescription
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.appcheck.configureAppCheck
import com.example.data.content.WordSuggestions
import com.example.data.db.KeyCraftDatabase
import com.example.data.model.BackdropStyle
import com.example.data.model.KeyboardLayoutType
import com.example.data.model.KeyboardSettings
import com.example.data.model.KeyboardThemePresets
import com.example.data.model.OneHandedSide
import com.example.data.model.PinboardItem
import com.example.data.model.ThemeBrightnessMode
import com.example.data.model.ToolbarTool
import com.example.data.repository.PinboardRepository
import com.example.data.repository.RandomThemeRepository
import com.example.data.repository.SettingsRepository
import com.example.data.repository.TranslateUiState
import com.example.data.repository.TranslatorRepository
import com.example.ui.keyboard.KeyPage
import com.example.ui.keyboard.KeyboardFeedback
import com.example.ui.keyboard.KeyboardPanel
import com.example.ui.keyboard.KeyboardView
import com.example.ui.keyboard.ShiftState
import com.example.ui.keyboard.rememberResolvedKeyboardPalette
import com.example.ui.theme.KeyCraftTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class KeyCraftImeService : InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var settingsRepo: SettingsRepository
    private lateinit var pinboardRepo: PinboardRepository
    private lateinit var randomThemeRepo: RandomThemeRepository
    private lateinit var feedback: KeyboardFeedback
    private lateinit var translatorRepo: TranslatorRepository

    private val settingsFlow by lazy {
        settingsRepo.settingsFlow.stateIn(serviceScope, SharingStarted.Eagerly, KeyboardSettings())
    }
    private val pinboardFlow by lazy {
        pinboardRepo.itemsFlow.stateIn(serviceScope, SharingStarted.Eagerly, emptyList())
    }

    private var activePanel by mutableStateOf(KeyboardPanel.KEYS)
    private var shiftState by mutableStateOf(ShiftState.OFF)
    private var keyPage by mutableStateOf(KeyPage.LETTERS)
    private var isSelectMode by mutableStateOf(false)
    private var translatorQuery by mutableStateOf("")
    private val translateState = MutableStateFlow<TranslateUiState>(TranslateUiState.Idle)
    private var currentWord by mutableStateOf("")
    private var previousWord by mutableStateOf("")
    private var fieldIsSensitive by mutableStateOf(false)
    private var navBarBottomInsetPx by mutableIntStateOf(0)
    private var translationJob: Job? = null
    private var shuffleJob: Job? = null
    private var lastSpaceTapTime = 0L
    private var hasSelection = false

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        configureAppCheck(applicationContext, null)
        settingsRepo = SettingsRepository(applicationContext)
        pinboardRepo = PinboardRepository(
            applicationContext,
            KeyCraftDatabase.getInstance(applicationContext).keyCraftDao()
        )
        randomThemeRepo = RandomThemeRepository(applicationContext)
        translatorRepo = TranslatorRepository(applicationContext)
        feedback = KeyboardFeedback(applicationContext)
    }

    override fun onCreateInputView(): View {
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val settings by settingsFlow.collectAsStateWithLifecycle()
                val pinboardItems by pinboardFlow.collectAsStateWithLifecycle()
                val transState by translateState.collectAsStateWithLifecycle()
                val systemDark = isSystemInDarkTheme()
                val isDark = when (settings.brightnessMode) {
                    ThemeBrightnessMode.SYSTEM -> systemDark
                    ThemeBrightnessMode.LIGHT -> false
                    ThemeBrightnessMode.DARK, ThemeBrightnessMode.AMOLED -> true
                }

                val density = LocalDensity.current
                val composeNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val viewNavBottom = with(density) { navBarBottomInsetPx.toDp() }
                val effectiveBottomInset = maxOf(composeNavBottom, viewNavBottom)

                LaunchedEffect(isDark) {
                    window?.window?.let { win ->
                        WindowCompat.getInsetsController(win, win.decorView)
                            .isAppearanceLightNavigationBars = !isDark
                    }
                }

                KeyCraftTheme(
                    darkTheme = isDark,
                    dynamicColor = settings.useDynamicColor,
                    amoledBlack = settings.brightnessMode == ThemeBrightnessMode.AMOLED
                ) {
                    val effectiveSettings = remember(settings, fieldIsSensitive) {
                        if (fieldIsSensitive) {
                            settings.copy(incognitoMode = true, showWordSuggestions = false)
                        } else settings
                    }
                    val palette = rememberResolvedKeyboardPalette(effectiveSettings)
                    val suggestions = remember(currentWord, previousWord, effectiveSettings.showEmojiSuggestions, fieldIsSensitive) {
                        WordSuggestions.suggest(
                            currentWord = currentWord,
                            previousWord = previousWord,
                            includeEmoji = effectiveSettings.showEmojiSuggestions && !fieldIsSensitive
                        )
                    }

                    KeyboardView(
                        settings = effectiveSettings,
                        palette = palette,
                        activePanel = activePanel,
                        shiftState = shiftState,
                        keyPage = keyPage,
                        suggestions = suggestions,
                        isTypingWord = currentWord.isNotEmpty() && !fieldIsSensitive,
                        isSelectMode = isSelectMode,
                        isListeningVoice = false,
                        pinboardItems = pinboardItems,
                        translatorQuery = translatorQuery,
                        translateState = transState,
                        onSetActivePanel = { panel ->
                            if (panel == KeyboardPanel.PINBOARD) {
                                serviceScope.launch {
                                    pinboardRepo.captureSystemClipboardIfPresent(
                                        autoSave = effectiveSettings.autoSaveClipboard && !effectiveSettings.incognitoMode
                                    )
                                }
                            }
                            activePanel = panel
                        },
                        onTextCommit = { text -> handleCommit(text, effectiveSettings) },
                        onEmojiCommit = { emoji ->
                            handleCommit(emoji, effectiveSettings)
                            if (!effectiveSettings.incognitoMode) {
                                serviceScope.launch { settingsRepo.recordRecentEmoji(emoji) }
                            }
                        },
                        onBackspace = { handleBackspace(effectiveSettings) },
                        onDeleteWord = { handleDeleteWord(effectiveSettings) },
                        onSpace = { handleSpace(effectiveSettings) },
                        onMoveCursor = { dx, dy -> handleArrow(dx, dy) },
                        onMoveHome = { sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME) },
                        onMoveEnd = { sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END) },
                        onToggleSelectMode = { isSelectMode = !isSelectMode },
                        onSelectAll = { currentInputConnection?.performContextMenuAction(android.R.id.selectAll) },
                        onCopy = { currentInputConnection?.performContextMenuAction(android.R.id.copy) },
                        onCut = { currentInputConnection?.performContextMenuAction(android.R.id.cut) },
                        onPasteSystem = { currentInputConnection?.performContextMenuAction(android.R.id.paste) },
                        onEnter = { handleEnter(effectiveSettings) },
                        onToggleShift = {
                            feedback.performKeyFeedback(effectiveSettings, isSpecial = true, includeHaptic = false)
                            shiftState = if (shiftState == ShiftState.OFF) ShiftState.SHIFTED else ShiftState.OFF
                        },
                        onToggleCapsLock = {
                            feedback.performKeyFeedback(effectiveSettings, isSpecial = true, includeHaptic = false)
                            shiftState = if (shiftState == ShiftState.CAPS_LOCK) ShiftState.OFF else ShiftState.CAPS_LOCK
                        },
                        onSetKeyPage = { page ->
                            feedback.performKeyFeedback(effectiveSettings, isSpecial = true, includeHaptic = false)
                            keyPage = page
                        },
                        onSwitchLanguage = {
                            val all = KeyboardLayoutType.entries
                            val next = all[(all.indexOf(settings.layoutType) + 1) % all.size]
                            serviceScope.launch { settingsRepo.saveSettings { it.copy(layoutType = next) } }
                        },
                        onSuggestionTap = { word ->
                            val ic = currentInputConnection
                            if (currentWord.isNotEmpty()) {
                                ic?.deleteSurroundingText(currentWord.length, 0)
                            }
                            ic?.commitText("$word ", 1)
                            previousWord = word
                            currentWord = ""
                        },
                        onToolbarToolTap = { tool -> handleTool(tool, effectiveSettings) },
                        onVoiceTap = { openCompanionApp() },
                        onToggleOneHandedSide = {
                            serviceScope.launch {
                                settingsRepo.saveSettings {
                                    it.copy(
                                        oneHandedSide = if (it.oneHandedSide == OneHandedSide.LEFT) OneHandedSide.RIGHT else OneHandedSide.LEFT
                                    )
                                }
                            }
                        },
                        onExpandOneHanded = {
                            serviceScope.launch { settingsRepo.saveSettings { it.copy(oneHandedSide = OneHandedSide.OFF) } }
                        },
                        onToggleAutoSaveClipboard = { enabled ->
                            serviceScope.launch { settingsRepo.saveSettings { it.copy(autoSaveClipboard = enabled) } }
                        },
                        onPastePinboardItem = { item ->
                            handlePastePinboardItem(item)
                        },
                        onTogglePinItem = { item ->
                            serviceScope.launch { pinboardRepo.togglePin(item) }
                        },
                        onDeletePinItem = { id ->
                            serviceScope.launch { pinboardRepo.deleteItem(id) }
                        },
                        onAddPinItem = { text, shortcut, isSnippet ->
                            serviceScope.launch {
                                pinboardRepo.saveClip(text, isPinned = true, isSnippet = isSnippet, shortcut = shortcut)
                            }
                        },
                        onGrabSystemClipboard = {
                            serviceScope.launch {
                                pinboardRepo.captureSystemClipboardIfPresent(autoSave = !effectiveSettings.incognitoMode)
                            }
                        },
                        onTranslatorQueryChange = { translatorQuery = it },
                        onTranslatorSourceChange = { code ->
                            serviceScope.launch { settingsRepo.saveSettings { it.copy(sourceLangCode = code) } }
                        },
                        onTranslatorTargetChange = { code ->
                            serviceScope.launch { settingsRepo.saveSettings { it.copy(targetLangCode = code) } }
                        },
                        onTranslatorSwap = {
                            serviceScope.launch {
                                settingsRepo.saveSettings { s ->
                                    if (s.sourceLangCode == "auto") {
                                        s.copy(sourceLangCode = s.targetLangCode, targetLangCode = "en")
                                    } else {
                                        s.copy(sourceLangCode = s.targetLangCode, targetLangCode = s.sourceLangCode)
                                    }
                                }
                            }
                        },
                        onTranslatorToneChange = { tone ->
                            serviceScope.launch { settingsRepo.saveSettings { it.copy(translateTone = tone) } }
                        },
                        onTranslatorGo = { runTranslation(effectiveSettings) },
                        onTranslatorPullEditorText = {
                            if (!fieldIsSensitive) {
                                val pulled = currentInputConnection?.getSelectedText(0)?.toString()
                                    ?: currentInputConnection?.getTextBeforeCursor(200, 0)?.toString()
                                    ?: ""
                                translatorQuery = pulled.trim()
                                if (translatorQuery.isNotBlank()) runTranslation(effectiveSettings)
                            }
                        },
                        onTranslatorInsert = { translated ->
                            currentInputConnection?.commitText(translated, 1)
                            activePanel = KeyboardPanel.KEYS
                        },
                        onTranslatorSaveToPinboard = { translated ->
                            serviceScope.launch { pinboardRepo.saveClip(translated, isPinned = true, label = "Translation") }
                        },
                        systemBottomInsetDp = effectiveBottomInset
                    )
                }
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(composeView) { _, insets ->
            navBarBottomInsetPx = maxOf(
                insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom,
                insets.getInsets(WindowInsetsCompat.Type.tappableElement()).bottom
            )
            insets
        }

        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
            ViewCompat.getRootWindowInsets(decor)?.let { rootInsets ->
                navBarBottomInsetPx = maxOf(
                    rootInsets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom,
                    rootInsets.getInsets(WindowInsetsCompat.Type.tappableElement()).bottom
                )
            }
            ViewCompat.requestApplyInsets(decor)
        }
        return composeView
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        activePanel = KeyboardPanel.KEYS
        keyPage = KeyPage.LETTERS
        currentWord = ""
        previousWord = ""
        val imeFlags = info?.imeOptions ?: 0
        val inputVariation = (info?.inputType ?: 0) and android.text.InputType.TYPE_MASK_VARIATION
        val isPassword = inputVariation == android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            inputVariation == android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            inputVariation == android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            inputVariation == android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        val noPersonalized = (imeFlags and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        fieldIsSensitive = isPassword || noPersonalized
        if (!fieldIsSensitive) syncPreviousWord()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        hasSelection = newSelStart != newSelEnd
    }

    override fun onDestroy() {
        translationJob?.cancel()
        shuffleJob?.cancel()
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    private fun handleCommit(text: String, settings: KeyboardSettings) {
        feedback.performKeyFeedback(settings, isSpecial = false, includeHaptic = false)
        if (activePanel == KeyboardPanel.TRANSLATOR) {
            translatorQuery += text
            if (shiftState == ShiftState.SHIFTED) shiftState = ShiftState.OFF
            return
        }
        currentInputConnection?.commitText(text, 1)
        if (text.length == 1 && (text[0].isLetter() || text[0] == '\'')) {
            currentWord += text
        } else {
            if (currentWord.isNotEmpty()) previousWord = currentWord
            currentWord = ""
        }
        if (shiftState == ShiftState.SHIFTED) shiftState = ShiftState.OFF
        if (settings.autoCapitalize && text in listOf(".", "!", "?")) shiftState = ShiftState.SHIFTED
    }

    private fun handleSpace(settings: KeyboardSettings) {
        feedback.performKeyFeedback(settings, isSpecial = true, includeHaptic = false)
        if (activePanel == KeyboardPanel.TRANSLATOR) {
            translatorQuery += " "
            return
        }
        val now = System.currentTimeMillis()
        val ic = currentInputConnection
        if (currentWord.startsWith("/") && currentWord.length >= 2) {
            val trigger = currentWord
            serviceScope.launch {
                val snippet = pinboardRepo.findSnippetByShortcut(trigger)
                if (snippet != null) {
                    ic?.deleteSurroundingText(trigger.length, 0)
                    ic?.commitText("${snippet.content} ", 1)
                } else {
                    ic?.commitText(" ", 1)
                }
                currentWord = ""
            }
            return
        }
        if (settings.doubleSpacePeriod && now - lastSpaceTapTime < 350L) {
            val before = ic?.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            if (before.endsWith(" ") && (before.length < 2 || !before[0].isWhitespace())) {
                ic?.deleteSurroundingText(1, 0)
                ic?.commitText(". ", 1)
                if (settings.autoCapitalize) shiftState = ShiftState.SHIFTED
                lastSpaceTapTime = 0L
                currentWord = ""
                return
            }
        }
        ic?.commitText(" ", 1)
        if (currentWord.isNotEmpty()) previousWord = currentWord else syncPreviousWord()
        currentWord = ""
        lastSpaceTapTime = now
    }

    private fun handleBackspace(settings: KeyboardSettings) {
        feedback.performKeyFeedback(settings, isSpecial = true, includeHaptic = false)
        if (activePanel == KeyboardPanel.TRANSLATOR) {
            if (translatorQuery.isNotEmpty()) {
                val cp = Character.codePointBefore(translatorQuery, translatorQuery.length)
                translatorQuery = translatorQuery.dropLast(Character.charCount(cp))
            }
            return
        }
        val ic = currentInputConnection ?: return
        if (hasSelection) {
            ic.commitText("", 1)
            hasSelection = false
        } else {
            ic.deleteSurroundingTextInCodePoints(1, 0)
        }
        if (currentWord.isNotEmpty()) {
            currentWord = currentWord.dropLast(1)
        } else if (previousWord.isNotEmpty()) {
            previousWord = ""
        }
    }

    private fun handleDeleteWord(settings: KeyboardSettings) {
        feedback.performKeyFeedback(settings, isSpecial = true, includeHaptic = false)
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        val trimmedLen = before.length - before.trimEnd().lastIndexOf(' ').let { if (it < 0) 0 else it + 1 }
        if (trimmedLen > 0) ic.deleteSurroundingText(trimmedLen, 0)
        currentWord = ""
    }

    private fun handleEnter(settings: KeyboardSettings) {
        feedback.performKeyFeedback(settings, isSpecial = true, includeHaptic = false)
        if (activePanel == KeyboardPanel.TRANSLATOR) {
            runTranslation(settings)
            return
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        currentWord = ""
    }

    private fun handleArrow(dx: Int, dy: Int) {
        when {
            dx < 0 -> repeat(-dx) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT) }
            dx > 0 -> repeat(dx) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT) }
        }
        when {
            dy < 0 -> repeat(-dy) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP) }
            dy > 0 -> repeat(dy) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN) }
        }
    }

    private fun handleTool(tool: ToolbarTool, settings: KeyboardSettings) {
        when (tool) {
            ToolbarTool.TRANSLATE -> activePanel = if (activePanel == KeyboardPanel.TRANSLATOR) KeyboardPanel.KEYS else KeyboardPanel.TRANSLATOR
            ToolbarTool.PINBOARD -> activePanel = if (activePanel == KeyboardPanel.PINBOARD) KeyboardPanel.KEYS else KeyboardPanel.PINBOARD
            ToolbarTool.EMOJI -> activePanel = if (activePanel == KeyboardPanel.EMOJI) KeyboardPanel.KEYS else KeyboardPanel.EMOJI
            ToolbarTool.TEXT_EDIT -> activePanel = if (activePanel == KeyboardPanel.TEXT_EDIT) KeyboardPanel.KEYS else KeyboardPanel.TEXT_EDIT
            ToolbarTool.NUMPAD -> activePanel = if (activePanel == KeyboardPanel.NUMPAD) KeyboardPanel.KEYS else KeyboardPanel.NUMPAD
            ToolbarTool.ONE_HANDED -> serviceScope.launch {
                settingsRepo.saveSettings {
                    it.copy(oneHandedSide = if (it.oneHandedSide == OneHandedSide.OFF) OneHandedSide.RIGHT else OneHandedSide.OFF)
                }
                activePanel = KeyboardPanel.KEYS
            }
            ToolbarTool.SHUFFLE_THEME -> handleShuffleTheme(settings)
            ToolbarTool.THEME, ToolbarTool.SETTINGS, ToolbarTool.VOICE -> openCompanionApp()
            ToolbarTool.UNDO -> currentInputConnection?.performContextMenuAction(android.R.id.undo)
            ToolbarTool.INCOGNITO -> serviceScope.launch {
                settingsRepo.saveSettings { it.copy(incognitoMode = !settings.incognitoMode) }
            }
        }
    }

    private fun handlePastePinboardItem(item: PinboardItem) {
        val ic = currentInputConnection ?: return
        if (!item.isImage) {
            ic.commitText(item.content, 1)
            return
        }
        val uri = pinboardRepo.getShareableImageUri(item) ?: return
        val editorInfo = currentInputEditorInfo
        val mime = item.mimeType ?: "image/png"
        val supportedMimes = if (editorInfo != null) EditorInfoCompat.getContentMimeTypes(editorInfo) else emptyArray()
        val acceptsImage = supportedMimes.any {
            ClipDescription.compareMimeTypes(it, mime) || ClipDescription.compareMimeTypes(it, "image/*")
        }
        val committed = if (editorInfo != null && acceptsImage) {
            val contentInfo = InputContentInfoCompat(
                uri,
                ClipDescription(item.label.ifBlank { "Image" }, arrayOf(mime)),
                null
            )
            InputConnectionCompat.commitContent(
                ic,
                editorInfo,
                contentInfo,
                InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                null
            )
        } else false

        if (!committed) {
            pinboardRepo.copyImageToSystemClipboard(item)
        }
    }

    private fun handleShuffleTheme(settings: KeyboardSettings) {
        if (settings.offlineOnlyMode) {
            val presets = KeyboardThemePresets.all
            val idx = presets.indexOfFirst { it.id == settings.themeId }
            val next = presets[(idx + 1) % presets.size]
            serviceScope.launch {
                settingsRepo.saveSettings {
                    it.copy(
                        themeId = next.id,
                        useDynamicColor = next.isDynamic,
                        backdropStyle = next.backdropStyle,
                        keyVisualStyle = next.keyVisualStyle,
                        keySurfaceOpacity = next.keyOpacity,
                        backdropDimAlpha = next.dimAlpha,
                        customAccentArgb = next.accentArgb,
                        customBgStartArgb = next.bgStartArgb,
                        customBgEndArgb = next.bgEndArgb,
                        customKeySurfaceArgb = null,
                        customSpecialKeyArgb = null,
                        customKeyTextArgb = null,
                        customKeyHintArgb = null,
                        customOnAccentArgb = null,
                        customThemeIsDark = null,
                        activeRandomTitle = "",
                        activeRandomSource = ""
                    )
                }
            }
            return
        }
        shuffleJob?.cancel()
        shuffleJob = serviceScope.launch {
            val preferDark = settings.brightnessMode != ThemeBrightnessMode.LIGHT
            randomThemeRepo.fetchFromSites(
                sites = settings.shufflerSites,
                preferDark = preferDark,
                preferLandscape = settings.preferLandscapeShuffler
            ).onSuccess { data ->
                val p = data.palette
                settingsRepo.saveSettings {
                    it.copy(
                        themeId = "random_adaptive",
                        useDynamicColor = false,
                        backdropStyle = BackdropStyle.CUSTOM_PHOTO,
                        customBackdropUri = data.localImagePath,
                        customAccentArgb = p.accentArgb,
                        customOnAccentArgb = p.onAccentArgb,
                        customBgStartArgb = p.bgStartArgb,
                        customBgEndArgb = p.bgEndArgb,
                        customKeySurfaceArgb = p.keySurfaceArgb,
                        customSpecialKeyArgb = p.specialKeyArgb,
                        customKeyTextArgb = p.keyTextArgb,
                        customKeyHintArgb = p.keyHintArgb,
                        customThemeIsDark = p.isDark,
                        activeRandomTitle = data.title,
                        activeRandomSource = data.sourceLabel,
                        backdropDimAlpha = p.recommendedDimAlpha,
                        keySurfaceOpacity = p.recommendedKeyOpacity
                    )
                }
            }
        }
    }

    private fun syncPreviousWord() {
        if (fieldIsSensitive) {
            previousWord = ""
            return
        }
        val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val withoutCurrent = if (currentWord.isNotEmpty() && before.endsWith(currentWord)) {
            before.dropLast(currentWord.length)
        } else before
        val trimmed = withoutCurrent.trimEnd()
        previousWord = trimmed.substringAfterLast(' ', trimmed.substringAfterLast('\n', trimmed))
            .trimEnd('.', ',', '!', '?', ';', ':')
    }

    private fun runTranslation(settings: KeyboardSettings) {
        val query = translatorQuery.trim()
        if (query.isEmpty()) return
        if (settings.offlineOnlyMode) {
            translateState.value = TranslateUiState.Error(
                "Offline-Only Mode is on. Disable it in KeyCraft → Privacy to translate."
            )
            return
        }
        translationJob?.cancel()
        translationJob = serviceScope.launch {
            translatorRepo.streamTranslation(
                text = query,
                sourceLangCode = settings.sourceLangCode,
                targetLangCode = settings.targetLangCode,
                tone = settings.translateTone
            ).collect { state ->
                translateState.value = state
            }
        }
    }

    private fun openCompanionApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(intent) }
    }
}
