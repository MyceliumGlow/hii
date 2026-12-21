package com.example.ui.keyboard

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.rounded.KeyboardCapslock
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.content.KeyboardLayouts
import com.example.data.model.KeyVisualStyle
import com.example.data.model.KeyboardSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class ShiftState {
    OFF,
    SHIFTED,
    CAPS_LOCK
}

enum class KeyPage {
    LETTERS,
    SYMBOLS_1,
    SYMBOLS_2
}

private enum class HitKeyKind {
    TEXT,
    SHIFT,
    BACKSPACE,
    SYMBOLS,
    EMOJI_COMMA,
    EMOJI,
    GLOBE,
    SPACE,
    ENTER
}

@Immutable
private data class HitKeySpec(
    val id: String,
    val kind: HitKeyKind,
    val label: String,
    val alternates: List<String> = emptyList(),
    val commitText: String = label
)

private data class ActivePointerState(
    val pointerId: PointerId,
    val key: HitKeySpec,
    val downPos: Offset,
    var currentPos: Offset,
    var lastSpaceStepX: Float = 0f,
    var spaceScrubbing: Boolean = false,
    var swipeDeleteWord: Boolean = false,
    var backspaceRepeated: Boolean = false,
    var longPressTriggered: Boolean = false,
    var selectedAltIndex: Int = -1
)

/**
 * High-performance Gboard-style key grid using a single unified multi-touch pointer router,
 * nearest-key gap snapping, instant pointer-down haptics, and a single zero-WindowManager
 * floating preview bubble rendered with graphicsLayer for 60/120fps typing responsiveness.
 */
@Composable
fun KeyGrid(
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette,
    shiftState: ShiftState,
    keyPage: KeyPage,
    onTextCommit: (String) -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    onSpace: () -> Unit,
    onMoveCursorBy: (Int) -> Unit,
    onEnter: () -> Unit,
    onToggleShift: () -> Unit,
    onToggleCapsLock: () -> Unit,
    onSetKeyPage: (KeyPage) -> Unit,
    onOpenEmoji: () -> Unit,
    onSwitchLanguage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    // Always-fresh callback references so unified pointerInput never restarts mid-typing
    val currentSettings by rememberUpdatedState(settings)
    val currentKeyPage by rememberUpdatedState(keyPage)
    val currentShift by rememberUpdatedState(shiftState)
    val cbCommit by rememberUpdatedState(onTextCommit)
    val cbBackspace by rememberUpdatedState(onBackspace)
    val cbDeleteWord by rememberUpdatedState(onDeleteWord)
    val cbSpace by rememberUpdatedState(onSpace)
    val cbMoveCursor by rememberUpdatedState(onMoveCursorBy)
    val cbEnter by rememberUpdatedState(onEnter)
    val cbToggleShift by rememberUpdatedState(onToggleShift)
    val cbToggleCapsLock by rememberUpdatedState(onToggleCapsLock)
    val cbSetKeyPage by rememberUpdatedState(onSetKeyPage)
    val cbOpenEmoji by rememberUpdatedState(onOpenEmoji)
    val cbSwitchLanguage by rememberUpdatedState(onSwitchLanguage)

    val cornerRadius = when (settings.keyVisualStyle) {
        KeyVisualStyle.PILL -> 24.dp
        KeyVisualStyle.SHARP -> 2.dp
        else -> settings.keyCornerRadiusDp.dp
    }
    val keyShape = RoundedCornerShape(cornerRadius)
    val pillShape = if (settings.pillCornerActionKeys) CircleShape else keyShape
    val keyHeight = settings.keyHeightDp.dp
    val hGap = settings.keyHorizontalGapDp.dp
    val vGap = settings.keyVerticalGapDp.dp

    // Spatial registry (plain mutable map keyed to layout structure -> never wiped post-layout!)
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val keyRects = remember(
        keyPage,
        settings.layoutType,
        settings.showNumberRow,
        settings.combinedEmojiCommaKey,
        settings.showEmojiKey,
        settings.showGlobeKey
    ) { HashMap<String, Rect>(48) }
    val keySpecs = remember(
        keyPage,
        settings.layoutType,
        settings.showNumberRow,
        settings.combinedEmojiCommaKey,
        settings.showEmojiKey,
        settings.showGlobeKey
    ) { HashMap<String, HitKeySpec>(48) }
    val currentKeyRects by rememberUpdatedState(keyRects)
    val currentKeySpecs by rememberUpdatedState(keySpecs)

    // Active multi-touch state
    val pressedKeyIds = remember { mutableStateMapOf<String, Int>() }
    val activePointers = remember { HashMap<PointerId, ActivePointerState>(4) }
    val longPressJobs = remember { HashMap<PointerId, Job>(4) }
    var backspaceRepeatJob by remember { mutableStateOf<Job?>(null) }
    var lastShiftTapMs by remember { mutableStateOf(0L) }
    var spaceScrubbingActive by remember { mutableStateOf(false) }

    // Single lightweight overlay preview state (zero WindowManager Popup spawns!)
    var previewKey by remember { mutableStateOf<HitKeySpec?>(null) }
    var previewAnchorRect by remember { mutableStateOf<Rect?>(null) }
    var activeAltPopupKey by remember { mutableStateOf<HitKeySpec?>(null) }
    var activeAltAnchorRect by remember { mutableStateOf<Rect?>(null) }
    var activeAltSelectedIdx by remember { mutableIntStateOf(0) }

    val glidePoints = remember { mutableStateListOf<Offset>() }

    fun fireHaptic(isSpecial: Boolean = false) {
        if (currentSettings.hapticEnabled) {
            val constant = if (isSpecial) HapticFeedbackConstants.VIRTUAL_KEY else HapticFeedbackConstants.KEYBOARD_TAP
            view.performHapticFeedback(constant)
        }
    }

    fun findKeyAt(pos: Offset): HitKeySpec? {
        val rects = currentKeyRects
        val specs = currentKeySpecs
        for ((id, rect) in rects) {
            if (rect.contains(pos)) {
                specs[id]?.let { return it }
            }
        }
        // Nearest-key gap snapping (within 24dp) so fast thumb typing never drops keys in gaps
        val maxSnapPx = with(density) { 24.dp.toPx() }
        var bestDist = maxSnapPx
        var bestKey: HitKeySpec? = null
        for ((id, rect) in rects) {
            val dx = when {
                pos.x < rect.left -> rect.left - pos.x
                pos.x > rect.right -> pos.x - rect.right
                else -> 0f
            }
            val dy = when {
                pos.y < rect.top -> rect.top - pos.y
                pos.y > rect.bottom -> pos.y - rect.bottom
                else -> 0f
            }
            val d = hypot(dx, dy)
            if (d < bestDist) {
                bestDist = d
                bestKey = specs[id]
            }
        }
        return bestKey
    }

    fun incrementPressed(id: String) {
        pressedKeyIds[id] = (pressedKeyIds[id] ?: 0) + 1
    }

    fun decrementPressed(id: String) {
        val next = (pressedKeyIds[id] ?: 0) - 1
        if (next <= 0) pressedKeyIds.remove(id) else pressedKeyIds[id] = next
    }

    fun registerKeyBounds(spec: HitKeySpec, coords: LayoutCoordinates) {
        keySpecs[spec.id] = spec
        val root = rootCoords ?: return
        if (root.isAttached && coords.isAttached) {
            keyRects[spec.id] = root.localBoundingBoxOf(coords, clipBounds = false)
        }
    }

    val spaceCursorStepPx = with(density) { 11.dp.toPx() }
    val swipeWordThresholdPx = with(density) { 36.dp.toPx() }
    val altCellWidthPx = with(density) { 38.dp.toPx() }

    val rows = remember(keyPage, settings.layoutType) {
        when (keyPage) {
            KeyPage.LETTERS -> KeyboardLayouts.getLetterRows(settings.layoutType)
            KeyPage.SYMBOLS_1 -> KeyboardLayouts.symbolsPage1
            KeyPage.SYMBOLS_2 -> KeyboardLayouts.symbolsPage2
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { rootCoords = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Press -> {
                                event.changes.forEach { change ->
                                    if (!activePointers.containsKey(change.id) && change.pressed) {
                                        val hit = findKeyAt(change.position) ?: return@forEach
                                        val rect = currentKeyRects[hit.id]
                                        val state = ActivePointerState(
                                            pointerId = change.id,
                                            key = hit,
                                            downPos = change.position,
                                            currentPos = change.position,
                                            lastSpaceStepX = change.position.x
                                        )
                                        activePointers[change.id] = state
                                        incrementPressed(hit.id)
                                        change.consume()

                                        when (hit.kind) {
                                            HitKeyKind.SHIFT -> {
                                                fireHaptic(isSpecial = true)
                                                when (currentKeyPage) {
                                                    KeyPage.LETTERS -> {
                                                        val now = System.currentTimeMillis()
                                                        if (now - lastShiftTapMs < 330L) cbToggleCapsLock() else cbToggleShift()
                                                        lastShiftTapMs = now
                                                    }
                                                    KeyPage.SYMBOLS_1 -> cbSetKeyPage(KeyPage.SYMBOLS_2)
                                                    KeyPage.SYMBOLS_2 -> cbSetKeyPage(KeyPage.SYMBOLS_1)
                                                }
                                            }
                                            HitKeyKind.SYMBOLS -> {
                                                fireHaptic(isSpecial = true)
                                                cbSetKeyPage(if (currentKeyPage == KeyPage.LETTERS) KeyPage.SYMBOLS_1 else KeyPage.LETTERS)
                                            }
                                            HitKeyKind.EMOJI -> {
                                                fireHaptic(isSpecial = true)
                                                cbOpenEmoji()
                                            }
                                            HitKeyKind.GLOBE -> {
                                                fireHaptic(isSpecial = true)
                                                cbSwitchLanguage()
                                            }
                                            HitKeyKind.BACKSPACE -> {
                                                fireHaptic(isSpecial = true)
                                                backspaceRepeatJob?.cancel()
                                                backspaceRepeatJob = scope.launch {
                                                    delay(340L)
                                                    var repeatDelay = 68L
                                                    while (activePointers[change.id]?.swipeDeleteWord == false) {
                                                        activePointers[change.id]?.backspaceRepeated = true
                                                        cbBackspace()
                                                        fireHaptic(isSpecial = false)
                                                        delay(repeatDelay)
                                                        if (repeatDelay > 34L) repeatDelay -= 6L
                                                    }
                                                }
                                            }
                                            HitKeyKind.EMOJI_COMMA -> {
                                                fireHaptic(isSpecial = true)
                                                longPressJobs[change.id]?.cancel()
                                                longPressJobs[change.id] = scope.launch {
                                                    delay(260L)
                                                    val p = activePointers[change.id] ?: return@launch
                                                    p.longPressTriggered = true
                                                    fireHaptic(isSpecial = true)
                                                    cbOpenEmoji()
                                                }
                                            }
                                            HitKeyKind.TEXT -> {
                                                fireHaptic(isSpecial = false)
                                                if (currentSettings.keyPopupPreview && hit.label.length == 1 && rect != null) {
                                                    previewKey = hit
                                                    previewAnchorRect = rect
                                                }
                                                if (hit.alternates.isNotEmpty() && rect != null) {
                                                    longPressJobs[change.id]?.cancel()
                                                    longPressJobs[change.id] = scope.launch {
                                                        delay(310L)
                                                        val p = activePointers[change.id] ?: return@launch
                                                        p.longPressTriggered = true
                                                        p.selectedAltIndex = 0
                                                        previewKey = null
                                                        activeAltPopupKey = p.key
                                                        activeAltAnchorRect = currentKeyRects[p.key.id]
                                                        activeAltSelectedIdx = 0
                                                        fireHaptic(isSpecial = true)
                                                    }
                                                }
                                            }
                                            HitKeyKind.SPACE -> {
                                                fireHaptic(isSpecial = true)
                                            }
                                            HitKeyKind.ENTER -> {
                                                fireHaptic(isSpecial = true)
                                            }
                                        }
                                    }
                                }
                            }

                            PointerEventType.Move -> {
                                event.changes.forEach { change ->
                                    val state = activePointers[change.id] ?: return@forEach
                                    state.currentPos = change.position
                                    change.consume()

                                    when (state.key.kind) {
                                        HitKeyKind.SPACE -> {
                                            if (currentSettings.spacebarCursorControl) {
                                                val deltaTotal = change.position.x - state.downPos.x
                                                if (!state.spaceScrubbing && kotlin.math.abs(deltaTotal) > spaceCursorStepPx) {
                                                    state.spaceScrubbing = true
                                                    spaceScrubbingActive = true
                                                    state.lastSpaceStepX = change.position.x
                                                }
                                                if (state.spaceScrubbing) {
                                                    val stepDelta = change.position.x - state.lastSpaceStepX
                                                    if (stepDelta >= spaceCursorStepPx) {
                                                        val steps = (stepDelta / spaceCursorStepPx).toInt()
                                                        cbMoveCursor(steps)
                                                        state.lastSpaceStepX += steps * spaceCursorStepPx
                                                        fireHaptic(isSpecial = false)
                                                    } else if (stepDelta <= -spaceCursorStepPx) {
                                                        val steps = (-stepDelta / spaceCursorStepPx).toInt()
                                                        cbMoveCursor(-steps)
                                                        state.lastSpaceStepX -= steps * spaceCursorStepPx
                                                        fireHaptic(isSpecial = false)
                                                    }
                                                }
                                            }
                                        }
                                        HitKeyKind.BACKSPACE -> {
                                            if (currentSettings.backspaceSwipeDelete) {
                                                val dx = change.position.x - state.downPos.x
                                                if (dx < -swipeWordThresholdPx && !state.swipeDeleteWord) {
                                                    state.swipeDeleteWord = true
                                                    backspaceRepeatJob?.cancel()
                                                    fireHaptic(isSpecial = true)
                                                }
                                            }
                                        }
                                        HitKeyKind.TEXT -> {
                                            if (state.longPressTriggered && state.key.alternates.isNotEmpty()) {
                                                val altCount = state.key.alternates.size.coerceAtMost(8)
                                                val dx = change.position.x - state.downPos.x
                                                val idx = ((dx / altCellWidthPx).roundToInt() + altCount / 2)
                                                    .coerceIn(0, altCount - 1)
                                                state.selectedAltIndex = idx
                                                activeAltSelectedIdx = idx
                                            } else {
                                                // Glide trail when dragging smoothly across letters
                                                if (currentSettings.glideTypingTrail && currentKeyPage == KeyPage.LETTERS &&
                                                    (change.position - state.downPos).getDistance() > 26f
                                                ) {
                                                    glidePoints.add(change.position)
                                                    if (glidePoints.size > 32) glidePoints.removeAt(0)
                                                }
                                                // Allow sliding smoothly onto an adjacent letter before releasing
                                                val hovered = findKeyAt(change.position)
                                                if (hovered != null && hovered.kind == HitKeyKind.TEXT && hovered.id != state.key.id) {
                                                    longPressJobs.remove(change.id)?.cancel()
                                                    decrementPressed(state.key.id)
                                                    activePointers[change.id] = state.copy(
                                                        key = hovered,
                                                        longPressTriggered = false,
                                                        selectedAltIndex = -1
                                                    )
                                                    incrementPressed(hovered.id)
                                                    if (currentSettings.keyPopupPreview && hovered.label.length == 1) {
                                                        previewKey = hovered
                                                        previewAnchorRect = currentKeyRects[hovered.id]
                                                    }
                                                }
                                            }
                                        }
                                        else -> Unit
                                    }
                                }
                            }

                            PointerEventType.Release -> {
                                event.changes.forEach { change ->
                                    if (!change.pressed) {
                                        longPressJobs.remove(change.id)?.cancel()
                                        val state = activePointers.remove(change.id) ?: return@forEach
                                        decrementPressed(state.key.id)
                                        change.consume()

                                        when (state.key.kind) {
                                            HitKeyKind.TEXT -> {
                                                if (state.longPressTriggered && state.selectedAltIndex >= 0) {
                                                    val alt = state.key.alternates.getOrNull(state.selectedAltIndex)
                                                    if (alt != null) cbCommit(alt)
                                                    activeAltPopupKey = null
                                                    activeAltAnchorRect = null
                                                } else {
                                                    cbCommit(state.key.commitText)
                                                }
                                                if (activePointers.values.none { it.key.kind == HitKeyKind.TEXT }) {
                                                    previewKey = null
                                                    previewAnchorRect = null
                                                }
                                            }
                                            HitKeyKind.SPACE -> {
                                                if (state.spaceScrubbing) {
                                                    spaceScrubbingActive = false
                                                } else {
                                                    cbSpace()
                                                }
                                            }
                                            HitKeyKind.BACKSPACE -> {
                                                backspaceRepeatJob?.cancel()
                                                backspaceRepeatJob = null
                                                if (state.swipeDeleteWord) {
                                                    cbDeleteWord()
                                                } else if (!state.backspaceRepeated) {
                                                    cbBackspace()
                                                }
                                            }
                                            HitKeyKind.EMOJI_COMMA -> {
                                                if (!state.longPressTriggered) {
                                                    cbCommit(",")
                                                }
                                            }
                                            HitKeyKind.ENTER -> cbEnter()
                                            else -> Unit // Shift, Symbols, Emoji, Globe already fired instantaneously on Press
                                        }
                                    }
                                }
                                if (activePointers.isEmpty()) {
                                    glidePoints.clear()
                                    previewKey = null
                                    activeAltPopupKey = null
                                    spaceScrubbingActive = false
                                    break
                                }
                            }

                            PointerEventType.Exit -> Unit
                            else -> {
                                if (event.changes.none { it.pressed }) {
                                    activePointers.keys.toList().forEach { id ->
                                        longPressJobs.remove(id)?.cancel()
                                        activePointers.remove(id)?.let { decrementPressed(it.key.id) }
                                    }
                                    backspaceRepeatJob?.cancel()
                                    backspaceRepeatJob = null
                                    previewKey = null
                                    activeAltPopupKey = null
                                    spaceScrubbingActive = false
                                    glidePoints.clear()
                                    break
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hGap),
            verticalArrangement = Arrangement.spacedBy(vGap)
        ) {
            if (settings.showNumberRow && keyPage == KeyPage.LETTERS) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(hGap)
                ) {
                    KeyboardLayouts.numberRow.forEach { spec ->
                        val hit = HitKeySpec("num_${spec.label}", HitKeyKind.TEXT, spec.label, spec.alternates)
                        KeyCapVisual(
                            label = spec.label,
                            hint = null,
                            settings = settings,
                            palette = palette,
                            shape = keyShape,
                            height = (keyHeight * 0.78f).coerceAtLeast(36.dp),
                            bgColor = palette.keySurface,
                            pressed = pressedKeyIds.containsKey(hit.id),
                            modifier = Modifier
                                .weight(1f)
                                .onGloballyPositioned { registerKeyBounds(hit, it) }
                        )
                    }
                }
            }

            // Row 1 (with crisp superscript 1-0 hints on top-right when number row is hidden)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap)
            ) {
                rows[0].forEach { spec ->
                    val display = if (keyPage == KeyPage.LETTERS && shiftState != ShiftState.OFF) {
                        spec.label.uppercase()
                    } else spec.label
                    val alts = if (shiftState != ShiftState.OFF) spec.alternates.map { it.uppercase() } else spec.alternates
                    val hit = HitKeySpec("r0_${spec.label}", HitKeyKind.TEXT, display, alts)
                    keySpecs[hit.id] = hit
                    KeyCapVisual(
                        label = display,
                        hint = if (settings.showHintSymbols && !settings.showNumberRow) spec.hint else null,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        bgColor = palette.keySurface,
                        pressed = pressedKeyIds.containsKey(hit.id),
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { registerKeyBounds(hit, it) }
                            .testTag("key_${spec.label}")
                    )
                }
            }

            // Row 2 (centered slight side indent like Gboard)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val addSideInset = keyPage == KeyPage.LETTERS && rows[1].size == 9
                if (addSideInset) Spacer(Modifier.weight(0.5f))
                rows[1].forEach { spec ->
                    val display = if (keyPage == KeyPage.LETTERS && shiftState != ShiftState.OFF) {
                        spec.label.uppercase()
                    } else spec.label
                    val alts = if (shiftState != ShiftState.OFF) spec.alternates.map { it.uppercase() } else spec.alternates
                    val hit = HitKeySpec("r1_${spec.label}", HitKeyKind.TEXT, display, alts)
                    keySpecs[hit.id] = hit
                    KeyCapVisual(
                        label = display,
                        hint = if (settings.showHintSymbols) spec.hint else null,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        bgColor = palette.keySurface,
                        pressed = pressedKeyIds.containsKey(hit.id),
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { registerKeyBounds(hit, it) }
                            .testTag("key_${spec.label}")
                    )
                }
                if (addSideInset) Spacer(Modifier.weight(0.5f))
            }

            // Row 3: Shift + letters + Backspace
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val shiftHit = HitKeySpec("key_shift", HitKeyKind.SHIFT, "")
                val shiftHighlighted = keyPage == KeyPage.LETTERS && shiftState != ShiftState.OFF
                ModifierKeyVisual(
                    bgColor = when {
                        pressedKeyIds.containsKey(shiftHit.id) -> palette.keyPressed
                        shiftHighlighted -> palette.keyPressed.copy(alpha = 0.85f)
                        settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.specialKey.copy(alpha = 0.25f)
                        else -> palette.specialKey
                    },
                    shape = keyShape,
                    height = keyHeight,
                    shadowEnabled = settings.keyShadowEnabled && settings.keyVisualStyle != KeyVisualStyle.GHOST,
                    outlinedBorderColor = if (settings.keyVisualStyle == KeyVisualStyle.OUTLINED) palette.keyBorder else null,
                    modifier = Modifier
                        .weight(1.46f)
                        .onGloballyPositioned { registerKeyBounds(shiftHit, it) }
                        .testTag("key_shift")
                ) {
                    when (keyPage) {
                        KeyPage.LETTERS -> when (shiftState) {
                            ShiftState.OFF -> OutlinedShiftIcon(tint = palette.keyText)
                            ShiftState.SHIFTED -> Icon(
                                imageVector = Icons.Rounded.KeyboardCapslock,
                                contentDescription = "Shift active",
                                tint = palette.keyText,
                                modifier = Modifier.size(23.dp)
                            )
                            ShiftState.CAPS_LOCK -> Icon(
                                imageVector = Icons.Rounded.KeyboardDoubleArrowUp,
                                contentDescription = "Caps lock",
                                tint = palette.keyText,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        KeyPage.SYMBOLS_1 -> Text("=\\<", color = palette.keyText, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = palette.fontFamily)
                        KeyPage.SYMBOLS_2 -> Text("?123", color = palette.keyText, fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = palette.fontFamily)
                    }
                }

                rows[2].forEach { spec ->
                    val display = if (keyPage == KeyPage.LETTERS && shiftState != ShiftState.OFF) {
                        spec.label.uppercase()
                    } else spec.label
                    val alts = if (shiftState != ShiftState.OFF) spec.alternates.map { it.uppercase() } else spec.alternates
                    val hit = HitKeySpec("r2_${spec.label}", HitKeyKind.TEXT, display, alts)
                    keySpecs[hit.id] = hit
                    KeyCapVisual(
                        label = display,
                        hint = null,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        bgColor = palette.keySurface,
                        pressed = pressedKeyIds.containsKey(hit.id),
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { registerKeyBounds(hit, it) }
                            .testTag("key_${spec.label}")
                    )
                }

                val backspaceHit = HitKeySpec("key_backspace", HitKeyKind.BACKSPACE, "")
                ModifierKeyVisual(
                    bgColor = when {
                        pressedKeyIds.containsKey(backspaceHit.id) -> palette.keyPressed
                        settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.specialKey.copy(alpha = 0.25f)
                        else -> palette.specialKey
                    },
                    shape = keyShape,
                    height = keyHeight,
                    shadowEnabled = settings.keyShadowEnabled && settings.keyVisualStyle != KeyVisualStyle.GHOST,
                    outlinedBorderColor = if (settings.keyVisualStyle == KeyVisualStyle.OUTLINED) palette.keyBorder else null,
                    modifier = Modifier
                        .weight(1.46f)
                        .onGloballyPositioned { registerKeyBounds(backspaceHit, it) }
                        .testTag("key_backspace")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Backspace,
                        contentDescription = "Backspace",
                        tint = palette.keyText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Bottom Row 1:1 Gboard replica: [ ?123 pill ] [ Emoji/, ] [ Globe(subtle) ] [ Space ] [ . ] [ ↵ pill ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val symHit = HitKeySpec("key_symbols", HitKeyKind.SYMBOLS, "")
                ModifierKeyVisual(
                    bgColor = when {
                        pressedKeyIds.containsKey(symHit.id) -> palette.keyPressed
                        settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.specialKey.copy(alpha = 0.25f)
                        else -> palette.specialKey
                    },
                    shape = pillShape,
                    height = keyHeight,
                    shadowEnabled = settings.keyShadowEnabled && settings.keyVisualStyle != KeyVisualStyle.GHOST,
                    outlinedBorderColor = if (settings.keyVisualStyle == KeyVisualStyle.OUTLINED) palette.keyBorder else null,
                    modifier = Modifier
                        .weight(1.42f)
                        .onGloballyPositioned { registerKeyBounds(symHit, it) }
                        .testTag("key_symbols_toggle")
                ) {
                    Text(
                        text = if (keyPage == KeyPage.LETTERS) "?123" else "ABC",
                        color = palette.keyText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = palette.fontFamily
                    )
                }

                if (settings.combinedEmojiCommaKey && settings.showEmojiKey) {
                    val emojiCommaHit = HitKeySpec("key_emoji_comma", HitKeyKind.EMOJI_COMMA, ",")
                    ModifierKeyVisual(
                        bgColor = when {
                            pressedKeyIds.containsKey(emojiCommaHit.id) -> palette.keyPressed
                            settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.specialKey.copy(alpha = 0.25f)
                            else -> palette.specialKey
                        },
                        shape = keyShape,
                        height = keyHeight,
                        shadowEnabled = false,
                        outlinedBorderColor = null,
                        modifier = Modifier
                            .weight(0.95f)
                            .onGloballyPositioned { registerKeyBounds(emojiCommaHit, it) }
                            .testTag("key_emoji_comma")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SentimentSatisfied,
                                contentDescription = "Comma or hold for Emoji",
                                tint = palette.keyText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = ",",
                                color = palette.keyText,
                                fontSize = 14.sp,
                                lineHeight = 14.sp,
                                fontFamily = palette.fontFamily
                            )
                        }
                    }
                } else {
                    val commaHit = HitKeySpec("key_comma", HitKeyKind.TEXT, ",", KeyboardLayouts.alternatesMap[","].orEmpty())
                    KeyCapVisual(
                        label = ",",
                        hint = null,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        bgColor = palette.specialKey,
                        pressed = pressedKeyIds.containsKey(commaHit.id),
                        modifier = Modifier
                            .weight(0.9f)
                            .onGloballyPositioned { registerKeyBounds(commaHit, it) }
                            .testTag("key_comma")
                    )
                    if (settings.showEmojiKey) {
                        val emojiHit = HitKeySpec("key_emoji", HitKeyKind.EMOJI, "")
                        ModifierKeyVisual(
                            bgColor = if (pressedKeyIds.containsKey(emojiHit.id)) palette.keyPressed else palette.specialKey,
                            shape = keyShape,
                            height = keyHeight,
                            shadowEnabled = false,
                            outlinedBorderColor = null,
                            modifier = Modifier
                                .weight(0.9f)
                                .onGloballyPositioned { registerKeyBounds(emojiHit, it) }
                                .testTag("key_emoji")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SentimentSatisfied,
                                contentDescription = "Open emoji picker",
                                tint = palette.keyText,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                if (settings.showGlobeKey) {
                    val globeHit = HitKeySpec("key_globe", HitKeyKind.GLOBE, "")
                    ModifierKeyVisual(
                        bgColor = if (pressedKeyIds.containsKey(globeHit.id)) palette.keyPressed else palette.subtleKey,
                        shape = keyShape,
                        height = keyHeight,
                        shadowEnabled = false,
                        outlinedBorderColor = null,
                        modifier = Modifier
                            .weight(0.92f)
                            .onGloballyPositioned { registerKeyBounds(globeHit, it) }
                            .testTag("key_globe")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = "Switch layout or language",
                            tint = palette.keyText.copy(alpha = 0.9f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                val spaceWeight = when {
                    settings.combinedEmojiCommaKey && settings.showGlobeKey -> 4.35f
                    !settings.combinedEmojiCommaKey && settings.showEmojiKey && settings.showGlobeKey -> 3.4f
                    else -> 4.8f
                }
                val spaceHit = HitKeySpec("key_space", HitKeyKind.SPACE, " ")
                val spaceBg = when {
                    pressedKeyIds.containsKey(spaceHit.id) || spaceScrubbingActive -> palette.keyPressed
                    settings.accentSpacebarPill -> palette.accent.copy(alpha = 0.35f)
                    settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.keySurface.copy(alpha = 0.35f)
                    else -> palette.keySurface
                }
                Box(
                    modifier = Modifier
                        .weight(spaceWeight)
                        .height(keyHeight)
                        .clip(keyShape)
                        .background(spaceBg)
                        .border(
                            width = if (settings.keyBordersEnabled || settings.keyVisualStyle == KeyVisualStyle.OUTLINED) 0.75.dp else 0.dp,
                            color = if (settings.keyBordersEnabled || settings.keyVisualStyle == KeyVisualStyle.OUTLINED) palette.keyBorder else Color.Transparent,
                            shape = keyShape
                        )
                        .onGloballyPositioned { registerKeyBounds(spaceHit, it) }
                        .testTag("key_space"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (spaceScrubbingActive) "◂  Cursor  ▸"
                        else if (settings.layoutType.name == "QWERTY") "English"
                        else settings.layoutType.displayName,
                        color = palette.keyText.copy(alpha = if (spaceScrubbingActive) 1f else 0.9f),
                        fontSize = 14.sp,
                        fontFamily = palette.fontFamily,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1
                    )
                }

                val periodHit = HitKeySpec("key_period", HitKeyKind.TEXT, ".", KeyboardLayouts.alternatesMap["."].orEmpty())
                KeyCapVisual(
                    label = ".",
                    hint = null,
                    settings = settings,
                    palette = palette,
                    shape = keyShape,
                    height = keyHeight,
                    bgColor = palette.specialKey,
                    pressed = pressedKeyIds.containsKey(periodHit.id),
                    modifier = Modifier
                        .weight(0.92f)
                        .onGloballyPositioned { registerKeyBounds(periodHit, it) }
                        .testTag("key_period")
                )

                val enterHit = HitKeySpec("key_enter", HitKeyKind.ENTER, "")
                val enterBg = when {
                    pressedKeyIds.containsKey(enterHit.id) -> palette.keyPressed
                    settings.accentEnterKey -> palette.accent
                    else -> palette.specialKey
                }
                val enterTint = if (settings.accentEnterKey && !pressedKeyIds.containsKey(enterHit.id)) {
                    palette.onAccent
                } else palette.keyText
                ModifierKeyVisual(
                    bgColor = enterBg,
                    shape = pillShape,
                    height = keyHeight,
                    shadowEnabled = settings.keyShadowEnabled && settings.keyVisualStyle != KeyVisualStyle.GHOST,
                    outlinedBorderColor = if (settings.keyVisualStyle == KeyVisualStyle.OUTLINED) palette.keyBorder else null,
                    modifier = Modifier
                        .weight(1.42f)
                        .onGloballyPositioned { registerKeyBounds(enterHit, it) }
                        .testTag("key_enter")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
                        contentDescription = "Enter",
                        tint = enterTint,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }

        // Smooth glide trail ribbon
        if (settings.glideTypingTrail && glidePoints.size > 1) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val path = Path().apply {
                    moveTo(glidePoints.first().x, glidePoints.first().y)
                    for (i in 1 until glidePoints.size) {
                        lineTo(glidePoints[i].x, glidePoints[i].y)
                    }
                }
                drawPath(
                    path = path,
                    color = palette.keyText.copy(alpha = 0.45f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        // Single zero-WindowManager floating key preview bubble (120fps graphicsLayer!)
        val pKey = previewKey
        val pRect = previewAnchorRect
        if (pKey != null && pRect != null && activeAltPopupKey == null) {
            val bubbleW = with(density) { 52.dp.toPx() }
            val bubbleH = with(density) { 58.dp.toPx() }
            val liftPx = with(density) { 6.dp.toPx() }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.keyPressed,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .zIndex(10f)
                    .size(width = 52.dp, height = 58.dp)
                    .graphicsLayer {
                        translationX = pRect.center.x - bubbleW / 2f
                        translationY = pRect.top - bubbleH - liftPx
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = pKey.label,
                        color = palette.keyText,
                        fontSize = (settings.keyFontSizeSp + 8f).sp,
                        fontFamily = palette.fontFamily,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }

        // Single zero-WindowManager long-press alternates strip (slide finger directly onto char & release!)
        val aKey = activeAltPopupKey
        val aRect = activeAltAnchorRect
        if (aKey != null && aRect != null && aKey.alternates.isNotEmpty()) {
            val alts = aKey.alternates.take(8)
            val cellDp = 38.dp
            val stripWPx = with(density) { (cellDp * alts.size + 8.dp).toPx() }
            val stripHPx = with(density) { 48.dp.toPx() }
            val liftPx = with(density) { 8.dp.toPx() }
            val rootW = rootCoords?.size?.width?.toFloat() ?: stripWPx
            val clampedX = (aRect.center.x - stripWPx / 2f).coerceIn(4f, (rootW - stripWPx - 4f).coerceAtLeast(4f))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.specialKey,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .zIndex(12f)
                    .offset {
                        IntOffset(
                            clampedX.roundToInt(),
                            (aRect.top - stripHPx - liftPx).roundToInt()
                        )
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    alts.forEachIndexed { idx, alt ->
                        val isSelected = idx == activeAltSelectedIdx
                        Box(
                            modifier = Modifier
                                .size(width = cellDp, height = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) palette.accent else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = alt,
                                color = if (isSelected) palette.onAccent else palette.keyText,
                                fontSize = 18.sp,
                                fontFamily = palette.fontFamily,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyCapVisual(
    label: String,
    hint: String?,
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette,
    shape: RoundedCornerShape,
    height: androidx.compose.ui.unit.Dp,
    bgColor: Color,
    pressed: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = when {
        pressed -> palette.keyPressed
        settings.keyVisualStyle == KeyVisualStyle.GHOST -> Color.Transparent
        else -> bgColor
    }
    val borderWidth = when {
        settings.keyVisualStyle == KeyVisualStyle.OUTLINED -> 1.5.dp
        settings.keyVisualStyle == KeyVisualStyle.GHOST -> 0.dp
        settings.keyBordersEnabled -> 0.75.dp
        else -> 0.dp
    }
    val shadowElev = if (settings.keyShadowEnabled && settings.keyVisualStyle != KeyVisualStyle.GHOST) 1.5.dp else 0.dp

    Box(
        modifier = modifier
            .height(height)
            .then(if (shadowElev > 0.dp) Modifier.shadow(shadowElev, shape) else Modifier)
            .clip(shape)
            .background(bg)
            .border(
                width = borderWidth,
                color = if (borderWidth > 0.dp) palette.keyBorder else Color.Transparent,
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (hint != null) {
            Text(
                text = hint,
                color = palette.keyText.copy(alpha = 0.78f),
                fontSize = 9.5.sp,
                lineHeight = 9.5.sp,
                fontFamily = palette.fontFamily,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.5.dp, end = 4.dp)
            )
        }
        Text(
            text = label,
            color = palette.keyText,
            fontSize = settings.keyFontSizeSp.sp,
            fontFamily = palette.fontFamily,
            fontWeight = if (settings.boldKeyLabels) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun ModifierKeyVisual(
    bgColor: Color,
    shape: androidx.compose.ui.graphics.Shape,
    height: androidx.compose.ui.unit.Dp,
    shadowEnabled: Boolean,
    outlinedBorderColor: Color?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .height(height)
            .then(if (shadowEnabled) Modifier.shadow(1.dp, shape) else Modifier)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (outlinedBorderColor != null) 1.25.dp else 0.dp,
                color = outlinedBorderColor ?: Color.Transparent,
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun OutlinedShiftIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.14f)
            lineTo(w * 0.88f, h * 0.52f)
            lineTo(w * 0.67f, h * 0.52f)
            lineTo(w * 0.67f, h * 0.86f)
            lineTo(w * 0.33f, h * 0.86f)
            lineTo(w * 0.33f, h * 0.52f)
            lineTo(w * 0.12f, h * 0.52f)
            close()
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
fun NumpadPanel(
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette,
    onTextCommit: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onBackToLetters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(settings.keyCornerRadiusDp.dp.coerceAtLeast(10.dp))
    val hGap = settings.keyHorizontalGapDp.dp
    val vGap = settings.keyVerticalGapDp.dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(vGap)
    ) {
        KeyboardLayouts.numpadRows.forEachIndexed { rowIdx, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap)
            ) {
                row.forEach { glyph ->
                    val isOp = glyph in listOf("-", "+", "/", "*", "=")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(shape)
                            .background(if (isOp) palette.specialKey else palette.keySurface)
                            .clickable { onTextCommit(glyph) }
                            .testTag("numpad_$glyph"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = glyph,
                            color = palette.keyText,
                            fontSize = if (isOp) 22.sp else 21.sp,
                            fontFamily = palette.fontFamily,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                when (rowIdx) {
                    0 -> Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(shape)
                            .background(palette.specialKey)
                            .clickable(onClick = onBackspace),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Backspace, "Backspace", tint = palette.keyText)
                    }
                    1 -> Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(shape)
                            .background(palette.specialKey)
                            .clickable { onTextCommit(",") },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(",", color = palette.keyText, fontSize = 20.sp)
                    }
                    2 -> Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(shape)
                            .background(palette.specialKey)
                            .clickable(onClick = onBackToLetters),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("ABC", color = palette.keyText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    else -> Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .clickable(onClick = onEnter),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardReturn, "Enter", tint = palette.onAccent)
                    }
                }
            }
        }
    }
}
