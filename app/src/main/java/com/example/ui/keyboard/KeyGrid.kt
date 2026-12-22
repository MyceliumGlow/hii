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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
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
import androidx.compose.ui.unit.Dp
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
import kotlin.math.abs
import kotlin.math.floor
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
    var committedOnRollover: Boolean = false,
    var selectedAltSlot: Int = -1
)

@Immutable
private data class AltPopupLayout(
    val slots: List<String?>,
    val columns: Int,
    val rows: Int,
    val defaultSlot: Int,
    val leftX: Float,
    val topY: Float,
    val stripW: Float,
    val stripH: Float,
    val cellW: Float,
    val cellH: Float,
    val gapX: Float,
    val gapY: Float,
    val padH: Float,
    val padV: Float,
    val anchorCenterX: Float,
    val anchorTopY: Float
) {
    val stepX: Float get() = cellW + gapX
    val stepY: Float get() = cellH + gapY

    fun hitTestSlot(pos: Offset): Int {
        if (slots.isEmpty()) return -1
        val relX = pos.x - (leftX + padH)
        val col = floor(relX / stepX).toInt().coerceIn(0, columns - 1)
        val row = if (rows == 1) {
            0
        } else {
            val bottomRowTopY = topY + padV + (rows - 1) * stepY - gapY * 0.5f
            if (pos.y >= bottomRowTopY) {
                rows - 1
            } else {
                val relY = pos.y - (topY + padV)
                floor(relY / stepY).toInt().coerceIn(0, rows - 1)
            }
        }
        val directIdx = row * columns + col
        if (directIdx in slots.indices && slots[directIdx] != null) return directIdx

        // Snap to nearest populated slot in the same row first
        var bestIdx = -1
        var bestDist = Int.MAX_VALUE
        for (c in 0 until columns) {
            val idx = row * columns + c
            if (idx in slots.indices && slots[idx] != null) {
                val d = abs(c - col)
                if (d < bestDist) {
                    bestDist = d
                    bestIdx = idx
                }
            }
        }
        if (bestIdx >= 0) return bestIdx

        // Fallback: nearest populated slot anywhere in the grid
        var bestScore = Float.MAX_VALUE
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                val idx = r * columns + c
                if (idx in slots.indices && slots[idx] != null) {
                    val d = hypot((c - col).toFloat(), (r - row).toFloat())
                    if (d < bestScore) {
                        bestScore = d
                        bestIdx = idx
                    }
                }
            }
        }
        return bestIdx.coerceAtLeast(defaultSlot)
    }
}

private fun buildAltPopupLayout(
    alternates: List<String>,
    anchorRect: Rect,
    rootWidthPx: Float,
    densityPx: Float,
    hasToolbarHeadroom: Boolean
): AltPopupLayout {
    val count = alternates.size
    val maxCols = 5
    val rows = when {
        count <= maxCols -> 1
        count <= maxCols * 2 -> 2
        else -> (count + maxCols - 1) / maxCols
    }
    val columns = when {
        rows == 1 -> count.coerceAtLeast(1)
        else -> ((count + rows - 1) / rows).coerceAtMost(maxCols)
    }

    val edgePad = 6f * densityPx
    val padH = 5f * densityPx
    val padV = 4f * densityPx
    val gapX = 2f * densityPx
    val gapY = 2f * densityPx
    val preferredCellW = 46f * densityPx
    val preferredCellH = 44f * densityPx
    val liftPx = 8f * densityPx

    val availableInnerW = (rootWidthPx - edgePad * 2f - padH * 2f - gapX * (columns - 1)).coerceAtLeast(32f * densityPx)
    val cellW = minOf(preferredCellW, availableInnerW / columns)
    val cellH = preferredCellH

    val stripW = padH * 2f + columns * cellW + (columns - 1) * gapX
    val stripH = padV * 2f + rows * cellH + (rows - 1) * gapY
    val leftX = (anchorRect.center.x - stripW / 2f)
        .coerceIn(edgePad, (rootWidthPx - stripW - edgePad).coerceAtLeast(edgePad))
    val minTopY = if (hasToolbarHeadroom) -44f * densityPx else 2f * densityPx
    val topY = (anchorRect.top - stripH - liftPx).coerceAtLeast(minTopY)

    // Column directly above the held key center so hold+release selects alternates[0] effortlessly
    val stepX = cellW + gapX
    val anchorCol = floor((anchorRect.center.x - (leftX + padH)) / stepX)
        .toInt()
        .coerceIn(0, columns - 1)

    // Order columns outward from anchorCol: [anchorCol, anchorCol+1, anchorCol-1, anchorCol+2, ...]
    val colOrder = ArrayList<Int>(columns)
    colOrder.add(anchorCol)
    var offset = 1
    while (colOrder.size < columns) {
        val right = anchorCol + offset
        val left = anchorCol - offset
        if (right < columns) colOrder.add(right)
        if (left >= 0) colOrder.add(left)
        offset++
    }

    // Fill from the bottom row upward, outward from anchorCol on every row
    val slots = MutableList<String?>(rows * columns) { null }
    var altIdx = 0
    for (r in rows - 1 downTo 0) {
        for (c in colOrder) {
            if (altIdx < alternates.size) {
                slots[r * columns + c] = alternates[altIdx++]
            }
        }
    }
    val defaultSlot = (rows - 1) * columns + anchorCol

    return AltPopupLayout(
        slots = slots,
        columns = columns,
        rows = rows,
        defaultSlot = defaultSlot,
        leftX = leftX,
        topY = topY,
        stripW = stripW,
        stripH = stripH,
        cellW = cellW,
        cellH = cellH,
        gapX = gapX,
        gapY = gapY,
        padH = padH,
        padV = padV,
        anchorCenterX = anchorRect.center.x,
        anchorTopY = anchorRect.top
    )
}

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

    // Isolated preview state (read ONLY inside KeyPreviewBubble — zero KeyGrid recomposition!)
    val previewVisibleState = remember { mutableStateOf(false) }
    val previewLabelState = remember { mutableStateOf("") }
    val previewAnchorState = remember { mutableStateOf(Rect.Zero) }
    var activeAltPopupLayout by remember { mutableStateOf<AltPopupLayout?>(null) }
    var activeAltSelectedSlot by remember { mutableIntStateOf(-1) }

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
    val glideActivatePx = with(density) { 48.dp.toPx() }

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
                var pendingUpper = false
                fun resolveCommitText(spec: HitKeySpec): String {
                    return if (pendingUpper && spec.kind == HitKeyKind.TEXT &&
                        currentKeyPage == KeyPage.LETTERS && spec.commitText.length == 1
                    ) {
                        spec.commitText.uppercase()
                    } else spec.commitText
                }
                fun commitAndClearPending(text: String) {
                    cbCommit(text)
                    if (pendingUpper && currentShift != ShiftState.CAPS_LOCK) pendingUpper = false
                }
                fun clearAltPopup() {
                    activeAltPopupLayout = null
                    activeAltSelectedSlot = -1
                }
                fun handlePointerUp(changeId: PointerId, cancelled: Boolean) {
                    longPressJobs.remove(changeId)?.cancel()
                    val state = activePointers.remove(changeId) ?: return
                    if (!state.committedOnRollover) {
                        decrementPressed(state.key.id)
                    }

                    if (!cancelled) {
                        when (state.key.kind) {
                            HitKeyKind.TEXT -> {
                                if (state.longPressTriggered) {
                                    val layout = activeAltPopupLayout
                                    val chosen = if (layout != null && state.selectedAltSlot in layout.slots.indices) {
                                        layout.slots[state.selectedAltSlot]
                                    } else {
                                        state.key.alternates.firstOrNull()
                                    }
                                    if (chosen != null) commitAndClearPending(chosen)
                                    clearAltPopup()
                                } else if (!state.committedOnRollover) {
                                    commitAndClearPending(resolveCommitText(state.key))
                                }
                            }
                            HitKeyKind.SPACE -> {
                                if (state.spaceScrubbing) {
                                    spaceScrubbingActive = false
                                } else if (!state.committedOnRollover) {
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
                            else -> Unit
                        }
                    } else {
                        if (state.key.kind == HitKeyKind.BACKSPACE) {
                            backspaceRepeatJob?.cancel()
                            backspaceRepeatJob = null
                        }
                        if (state.spaceScrubbing) spaceScrubbingActive = false
                        if (state.longPressTriggered) {
                            clearAltPopup()
                        }
                    }

                    if (activePointers.values.none { it.key.kind == HitKeyKind.TEXT && !it.committedOnRollover && !it.longPressTriggered }) {
                        previewVisibleState.value = false
                    }
                }

                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        // Process transitions per pointer on the Initial pass for earliest-frame UP/DOWN responsiveness
                        val upChanges = event.changes.filter { !it.pressed && activePointers.containsKey(it.id) }
                        val downChanges = event.changes.filter { it.pressed && !activePointers.containsKey(it.id) }
                        val moveChanges = event.changes.filter { it.pressed && activePointers.containsKey(it.id) }

                        // 1. Handle releases first so highlights vanish on the exact frame a finger lifts
                        upChanges.forEach { change ->
                            change.consume()
                            handlePointerUp(change.id, cancelled = false)
                        }

                        // 2. Handle new presses with Gboard-style press-order rollover
                        downChanges.forEach { change ->
                            val hit = findKeyAt(change.position) ?: return@forEach
                            val rect = currentKeyRects[hit.id]

                            // Commit any earlier held letter/space key AND immediately clear its highlight!
                            if (activePointers.isNotEmpty() && (hit.kind == HitKeyKind.TEXT || hit.kind == HitKeyKind.SPACE || hit.kind == HitKeyKind.ENTER || hit.kind == HitKeyKind.BACKSPACE)) {
                                activePointers.values.toList().forEach { prev ->
                                    if (!prev.committedOnRollover && !prev.longPressTriggered && !prev.spaceScrubbing) {
                                        when (prev.key.kind) {
                                            HitKeyKind.TEXT -> {
                                                longPressJobs.remove(prev.pointerId)?.cancel()
                                                prev.committedOnRollover = true
                                                decrementPressed(prev.key.id)
                                                previewVisibleState.value = false
                                                commitAndClearPending(resolveCommitText(prev.key))
                                            }
                                            HitKeyKind.SPACE -> {
                                                prev.committedOnRollover = true
                                                decrementPressed(prev.key.id)
                                                cbSpace()
                                            }
                                            else -> Unit
                                        }
                                    }
                                }
                            }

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
                                            if (now - lastShiftTapMs < 330L) {
                                                pendingUpper = currentShift != ShiftState.CAPS_LOCK
                                                cbToggleCapsLock()
                                            } else {
                                                pendingUpper = currentShift == ShiftState.OFF
                                                cbToggleShift()
                                            }
                                            lastShiftTapMs = now
                                        }
                                        KeyPage.SYMBOLS_1 -> cbSetKeyPage(KeyPage.SYMBOLS_2)
                                        KeyPage.SYMBOLS_2 -> cbSetKeyPage(KeyPage.SYMBOLS_1)
                                    }
                                }
                                HitKeyKind.SYMBOLS -> {
                                    fireHaptic(isSpecial = true)
                                    pendingUpper = false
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
                                        delay(320L)
                                        var repeatDelay = 62L
                                        while (activePointers[change.id]?.swipeDeleteWord == false) {
                                            activePointers[change.id]?.backspaceRepeated = true
                                            cbBackspace()
                                            fireHaptic(isSpecial = false)
                                            delay(repeatDelay)
                                            if (repeatDelay > 32L) repeatDelay -= 6L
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
                                    val displayLabel = resolveCommitText(hit)
                                    if (currentSettings.keyPopupPreview && displayLabel.length == 1 && rect != null) {
                                        previewLabelState.value = displayLabel
                                        previewAnchorState.value = rect
                                        previewVisibleState.value = true
                                    }
                                    if (hit.alternates.isNotEmpty() && rect != null) {
                                        longPressJobs[change.id]?.cancel()
                                        longPressJobs[change.id] = scope.launch {
                                            delay(280L)
                                            val p = activePointers[change.id] ?: return@launch
                                            if (p.committedOnRollover) return@launch
                                            val anchor = currentKeyRects[p.key.id] ?: return@launch
                                            val rootW = rootCoords?.size?.width?.toFloat() ?: size.width.toFloat()
                                            val layout = buildAltPopupLayout(
                                                alternates = p.key.alternates,
                                                anchorRect = anchor,
                                                rootWidthPx = rootW,
                                                densityPx = density.density,
                                                hasToolbarHeadroom = currentSettings.showToolbarStrip
                                            )
                                            p.longPressTriggered = true
                                            p.selectedAltSlot = layout.defaultSlot
                                            previewVisibleState.value = false
                                            activeAltPopupLayout = layout
                                            activeAltSelectedSlot = layout.defaultSlot
                                            fireHaptic(isSpecial = true)
                                        }
                                    }
                                }
                                HitKeyKind.SPACE, HitKeyKind.ENTER -> {
                                    fireHaptic(isSpecial = true)
                                }
                            }
                        }

                        // 3. Handle moves
                        moveChanges.forEach { change ->
                            val state = activePointers[change.id] ?: return@forEach
                            state.currentPos = change.position
                            change.consume()

                            when (state.key.kind) {
                                HitKeyKind.SPACE -> {
                                    if (currentSettings.spacebarCursorControl && !state.committedOnRollover) {
                                        val deltaTotal = change.position.x - state.downPos.x
                                        if (!state.spaceScrubbing && abs(deltaTotal) > spaceCursorStepPx) {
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
                                    if (state.longPressTriggered) {
                                        val layout = activeAltPopupLayout
                                        if (layout != null) {
                                            val slot = layout.hitTestSlot(change.position)
                                            if (slot != state.selectedAltSlot) {
                                                state.selectedAltSlot = slot
                                                activeAltSelectedSlot = slot
                                                fireHaptic(isSpecial = false)
                                            }
                                        }
                                    } else if (!state.committedOnRollover &&
                                        currentSettings.glideTypingTrail &&
                                        currentKeyPage == KeyPage.LETTERS &&
                                        (change.position - state.downPos).getDistance() > glideActivatePx
                                    ) {
                                        val lastPt = glidePoints.lastOrNull()
                                        if (lastPt == null || (change.position - lastPt).getDistance() > 14f) {
                                            glidePoints.add(change.position)
                                            if (glidePoints.size > 28) glidePoints.removeAt(0)
                                        }
                                    }
                                }
                                else -> Unit
                            }
                        }

                        // Guarantee zero lingering highlights if no fingers remain down
                        if (event.changes.none { it.pressed }) {
                            activePointers.keys.toList().forEach { id -> handlePointerUp(id, cancelled = true) }
                            pressedKeyIds.clear()
                            glidePoints.clear()
                            previewVisibleState.value = false
                            clearAltPopup()
                            spaceScrubbingActive = false
                            break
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
                            isPressed = { pressedKeyIds.containsKey(hit.id) },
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
                    val alts = remember(spec.alternates, shiftState) {
                        if (shiftState != ShiftState.OFF) spec.alternates.map { it.uppercase() } else spec.alternates
                    }
                    val hit = remember(spec.label, display, alts) {
                        HitKeySpec("r0_${spec.label}", HitKeyKind.TEXT, display, alts)
                    }
                    keySpecs[hit.id] = hit
                    KeyCapVisual(
                        label = display,
                        hint = if (settings.showHintSymbols && !settings.showNumberRow) spec.hint else null,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        bgColor = palette.keySurface,
                        isPressed = { pressedKeyIds.containsKey(hit.id) },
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
                    val alts = remember(spec.alternates, shiftState) {
                        if (shiftState != ShiftState.OFF) spec.alternates.map { it.uppercase() } else spec.alternates
                    }
                    val hit = remember(spec.label, display, alts) {
                        HitKeySpec("r1_${spec.label}", HitKeyKind.TEXT, display, alts)
                    }
                    keySpecs[hit.id] = hit
                    KeyCapVisual(
                        label = display,
                        hint = if (settings.showHintSymbols) spec.hint else null,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        bgColor = palette.keySurface,
                        isPressed = { pressedKeyIds.containsKey(hit.id) },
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
                val shiftHit = remember { HitKeySpec("key_shift", HitKeyKind.SHIFT, "") }
                val shiftHighlighted = keyPage == KeyPage.LETTERS && shiftState != ShiftState.OFF
                ModifierKeyVisual(
                    bgColor = when {
                        shiftHighlighted -> palette.keyPressed.copy(alpha = 0.85f)
                        settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.specialKey.copy(alpha = 0.25f)
                        else -> palette.specialKey
                    },
                    pressedColor = palette.keyPressed,
                    isPressed = { pressedKeyIds.containsKey(shiftHit.id) },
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
                    val alts = remember(spec.alternates, shiftState) {
                        if (shiftState != ShiftState.OFF) spec.alternates.map { it.uppercase() } else spec.alternates
                    }
                    val hit = remember(spec.label, display, alts) {
                        HitKeySpec("r2_${spec.label}", HitKeyKind.TEXT, display, alts)
                    }
                    keySpecs[hit.id] = hit
                    KeyCapVisual(
                        label = display,
                        hint = null,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        bgColor = palette.keySurface,
                        isPressed = { pressedKeyIds.containsKey(hit.id) },
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { registerKeyBounds(hit, it) }
                            .testTag("key_${spec.label}")
                    )
                }

                val backspaceHit = remember { HitKeySpec("key_backspace", HitKeyKind.BACKSPACE, "") }
                ModifierKeyVisual(
                    bgColor = if (settings.keyVisualStyle == KeyVisualStyle.GHOST) palette.specialKey.copy(alpha = 0.25f) else palette.specialKey,
                    pressedColor = palette.keyPressed,
                    isPressed = { pressedKeyIds.containsKey(backspaceHit.id) },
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
                val symHit = remember { HitKeySpec("key_symbols", HitKeyKind.SYMBOLS, "") }
                ModifierKeyVisual(
                    bgColor = if (settings.keyVisualStyle == KeyVisualStyle.GHOST) palette.specialKey.copy(alpha = 0.25f) else palette.specialKey,
                    pressedColor = palette.keyPressed,
                    isPressed = { pressedKeyIds.containsKey(symHit.id) },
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
                    val emojiCommaHit = remember { HitKeySpec("key_emoji_comma", HitKeyKind.EMOJI_COMMA, ",") }
                    ModifierKeyVisual(
                        bgColor = if (settings.keyVisualStyle == KeyVisualStyle.GHOST) palette.specialKey.copy(alpha = 0.25f) else palette.specialKey,
                        pressedColor = palette.keyPressed,
                        isPressed = { pressedKeyIds.containsKey(emojiCommaHit.id) },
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
                    val commaHit = remember {
                        HitKeySpec("key_comma", HitKeyKind.TEXT, ",", KeyboardLayouts.alternatesMap[","].orEmpty())
                    }
                    KeyCapVisual(
                        label = ",",
                        hint = null,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        bgColor = palette.specialKey,
                        isPressed = { pressedKeyIds.containsKey(commaHit.id) },
                        modifier = Modifier
                            .weight(0.9f)
                            .onGloballyPositioned { registerKeyBounds(commaHit, it) }
                            .testTag("key_comma")
                    )
                    if (settings.showEmojiKey) {
                        val emojiHit = remember { HitKeySpec("key_emoji", HitKeyKind.EMOJI, "") }
                        ModifierKeyVisual(
                            bgColor = palette.specialKey,
                            pressedColor = palette.keyPressed,
                            isPressed = { pressedKeyIds.containsKey(emojiHit.id) },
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
                    val globeHit = remember { HitKeySpec("key_globe", HitKeyKind.GLOBE, "") }
                    ModifierKeyVisual(
                        bgColor = palette.subtleKey,
                        pressedColor = palette.keyPressed,
                        isPressed = { pressedKeyIds.containsKey(globeHit.id) },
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
                val spaceHit = remember { HitKeySpec("key_space", HitKeyKind.SPACE, " ") }
                val spaceNormalBg = when {
                    settings.accentSpacebarPill -> palette.accent.copy(alpha = 0.35f)
                    settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.keySurface.copy(alpha = 0.35f)
                    else -> palette.keySurface
                }
                Box(
                    modifier = Modifier
                        .weight(spaceWeight)
                        .height(keyHeight)
                        .clip(keyShape)
                        .drawBehind {
                            drawRect(
                                if (pressedKeyIds.containsKey(spaceHit.id) || spaceScrubbingActive) palette.keyPressed
                                else spaceNormalBg
                            )
                        }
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

                val periodHit = remember {
                    HitKeySpec("key_period", HitKeyKind.TEXT, ".", KeyboardLayouts.alternatesMap["."].orEmpty())
                }
                KeyCapVisual(
                    label = ".",
                    hint = null,
                    settings = settings,
                    palette = palette,
                    shape = keyShape,
                    height = keyHeight,
                    bgColor = palette.specialKey,
                    isPressed = { pressedKeyIds.containsKey(periodHit.id) },
                    modifier = Modifier
                        .weight(0.92f)
                        .onGloballyPositioned { registerKeyBounds(periodHit, it) }
                        .testTag("key_period")
                )

                val enterHit = remember { HitKeySpec("key_enter", HitKeyKind.ENTER, "") }
                val enterNormalBg = if (settings.accentEnterKey) palette.accent else palette.specialKey
                val enterTint = if (settings.accentEnterKey) palette.onAccent else palette.keyText
                ModifierKeyVisual(
                    bgColor = enterNormalBg,
                    pressedColor = palette.keyPressed,
                    isPressed = { pressedKeyIds.containsKey(enterHit.id) },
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

        // Always-mounted GPU floating key preview bubble (zero layout/slot-table churn per tap!)
        KeyPreviewBubble(
            visibleState = previewVisibleState,
            labelState = previewLabelState,
            anchorState = previewAnchorState,
            settings = settings,
            palette = palette
        )

        // Gboard-style multi-row long-press character selector with 1:1 coordinate accuracy
        val altLayout = activeAltPopupLayout
        if (altLayout != null) {
            AltPopupOverlay(
                layout = altLayout,
                selectedSlot = activeAltSelectedSlot,
                palette = palette
            )
        }
    }
}

@Composable
private fun AltPopupOverlay(
    layout: AltPopupLayout,
    selectedSlot: Int,
    palette: ResolvedKeyboardPalette
) {
    val density = LocalDensity.current
    val cellWDp = with(density) { layout.cellW.toDp() }
    val cellHDp = with(density) { layout.cellH.toDp() }
    val gapXDp = with(density) { layout.gapX.toDp() }
    val gapYDp = with(density) { layout.gapY.toDp() }
    val padHDp = with(density) { layout.padH.toDp() }
    val padVDp = with(density) { layout.padV.toDp() }
    val popupShape = RoundedCornerShape(16.dp)
    val cellShape = RoundedCornerShape(11.dp)

    Column(
        modifier = Modifier
            .zIndex(20f)
            .graphicsLayer {
                translationX = layout.leftX
                translationY = layout.topY
            }
            .shadow(10.dp, popupShape)
            .clip(popupShape)
            .background(palette.specialKey)
            .border(1.dp, palette.keyBorder.copy(alpha = 0.6f), popupShape)
            .padding(horizontal = padHDp, vertical = padVDp),
        verticalArrangement = Arrangement.spacedBy(gapYDp)
    ) {
        for (r in 0 until layout.rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(gapXDp)) {
                for (c in 0 until layout.columns) {
                    val slotIdx = r * layout.columns + c
                    val glyph = layout.slots.getOrNull(slotIdx)
                    val isSelected = glyph != null && slotIdx == selectedSlot
                    val isPrimary = glyph != null && slotIdx == layout.defaultSlot && !isSelected
                    Box(
                        modifier = Modifier
                            .size(width = cellWDp, height = cellHDp)
                            .clip(cellShape)
                            .background(
                                when {
                                    isSelected -> palette.accent
                                    isPrimary -> palette.keySurface.copy(alpha = 0.55f)
                                    else -> Color.Transparent
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (glyph != null) {
                            Text(
                                text = glyph,
                                color = if (isSelected) palette.onAccent else palette.keyText,
                                fontSize = if (isSelected) 22.sp else 20.sp,
                                fontFamily = palette.fontFamily,
                                fontWeight = if (isSelected || slotIdx == layout.defaultSlot) FontWeight.SemiBold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    // Small pointer caret connecting the popup to the held key center when floating above it
    if (layout.topY + layout.stripH <= layout.anchorTopY + 2f * density.density) {
        val caretW = 14f * density.density
        val caretH = 7f * density.density
        Canvas(
            modifier = Modifier
                .zIndex(19f)
                .size(width = with(density) { caretW.toDp() }, height = with(density) { caretH.toDp() })
                .graphicsLayer {
                    translationX = (layout.anchorCenterX - caretW / 2f)
                        .coerceIn(layout.leftX + 12f * density.density, layout.leftX + layout.stripW - caretW - 12f * density.density)
                    translationY = layout.topY + layout.stripH - 1f
                }
        ) {
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(path = path, color = palette.specialKey)
        }
    }
}

@Composable
private fun KeyPreviewBubble(
    visibleState: androidx.compose.runtime.State<Boolean>,
    labelState: androidx.compose.runtime.State<String>,
    anchorState: androidx.compose.runtime.State<Rect>,
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette
) {
    val density = LocalDensity.current
    val bubbleW = with(density) { 52.dp.toPx() }
    val bubbleH = with(density) { 58.dp.toPx() }
    val liftPx = with(density) { 6.dp.toPx() }
    Box(
        modifier = Modifier
            .zIndex(10f)
            .size(width = 52.dp, height = 58.dp)
            .graphicsLayer {
                val visible = visibleState.value
                val rect = anchorState.value
                alpha = if (visible) 1f else 0f
                translationX = rect.center.x - bubbleW / 2f
                translationY = rect.top - bubbleH - liftPx
            }
            .clip(RoundedCornerShape(14.dp))
            .background(palette.specialKey)
            .border(1.dp, palette.keyBorder.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = labelState.value,
            color = palette.keyText,
            fontSize = (settings.keyFontSizeSp + 8f).sp,
            fontFamily = palette.fontFamily,
            fontWeight = FontWeight.Normal
        )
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
    isPressed: () -> Boolean,
    modifier: Modifier = Modifier
) {
    val normalBg = if (settings.keyVisualStyle == KeyVisualStyle.GHOST) Color.Transparent else bgColor
    val pressedBg = palette.keyPressed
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
            .drawBehind {
                // Reading pressed state strictly in draw phase avoids recomposing sibling keys!
                drawRect(if (isPressed()) pressedBg else normalBg)
            }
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
    pressedColor: Color,
    isPressed: () -> Boolean,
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
            .drawBehind {
                drawRect(if (isPressed()) pressedColor else bgColor)
            }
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
