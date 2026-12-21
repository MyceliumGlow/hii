package com.example.ui.keyboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.example.data.content.KeyboardLayouts
import com.example.data.model.KeyVisualStyle
import com.example.data.model.KeyboardSettings
import kotlinx.coroutines.delay
import kotlin.math.abs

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

    val glidePoints = remember { mutableStateListOf<Offset>() }

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hGap)
                .then(
                    if (settings.glideTypingTrail && keyPage == KeyPage.LETTERS) {
                        Modifier.pointerInput(settings.glideTypingTrail) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                glidePoints.clear()
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull()
                                    if (change != null && change.pressed) {
                                        if (glidePoints.size > 2 ||
                                            (change.position - change.previousPosition).getDistance() > 8f
                                        ) {
                                            glidePoints.add(change.position)
                                            if (glidePoints.size > 40) glidePoints.removeAt(0)
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                                glidePoints.clear()
                            }
                        }
                    } else Modifier
                ),
            verticalArrangement = Arrangement.spacedBy(vGap)
        ) {
            if (settings.showNumberRow && keyPage == KeyPage.LETTERS) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(hGap)
                ) {
                    KeyboardLayouts.numberRow.forEach { spec ->
                        TactileKey(
                            label = spec.label,
                            hint = null,
                            alternates = spec.alternates,
                            settings = settings,
                            palette = palette,
                            shape = keyShape,
                            height = (keyHeight * 0.78f).coerceAtLeast(36.dp),
                            isSpecial = false,
                            modifier = Modifier.weight(1f),
                            onTap = { onTextCommit(spec.label) },
                            onAltPick = { onTextCommit(it) }
                        )
                    }
                }
            }

            val rows = when (keyPage) {
                KeyPage.LETTERS -> KeyboardLayouts.getLetterRows(settings.layoutType)
                KeyPage.SYMBOLS_1 -> KeyboardLayouts.symbolsPage1
                KeyPage.SYMBOLS_2 -> KeyboardLayouts.symbolsPage2
            }

            // Row 1 (with crisp superscript 1-0 hints on top-right when number row is hidden)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap)
            ) {
                rows[0].forEach { spec ->
                    val display = if (keyPage == KeyPage.LETTERS && shiftState != ShiftState.OFF) {
                        spec.label.uppercase()
                    } else {
                        spec.label
                    }
                    TactileKey(
                        label = display,
                        hint = if (settings.showHintSymbols && !settings.showNumberRow) spec.hint else null,
                        alternates = if (shiftState != ShiftState.OFF) spec.alternates.map { it.uppercase() } else spec.alternates,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        isSpecial = false,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("key_${spec.label}"),
                        onTap = { onTextCommit(display) },
                        onAltPick = { onTextCommit(it) }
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
                    } else {
                        spec.label
                    }
                    TactileKey(
                        label = display,
                        hint = if (settings.showHintSymbols) spec.hint else null,
                        alternates = if (shiftState != ShiftState.OFF) spec.alternates.map { it.uppercase() } else spec.alternates,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        isSpecial = false,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("key_${spec.label}"),
                        onTap = { onTextCommit(display) },
                        onAltPick = { onTextCommit(it) }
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
                var lastShiftTap by remember { mutableStateOf(0L) }
                SpecialIconKey(
                    palette = palette,
                    settings = settings,
                    shape = keyShape,
                    height = keyHeight,
                    highlighted = keyPage == KeyPage.LETTERS && shiftState != ShiftState.OFF,
                    modifier = Modifier
                        .weight(1.48f)
                        .testTag("key_shift"),
                    onClick = {
                        when (keyPage) {
                            KeyPage.LETTERS -> {
                                val now = System.currentTimeMillis()
                                if (now - lastShiftTap < 340L) onToggleCapsLock() else onToggleShift()
                                lastShiftTap = now
                            }
                            KeyPage.SYMBOLS_1 -> onSetKeyPage(KeyPage.SYMBOLS_2)
                            KeyPage.SYMBOLS_2 -> onSetKeyPage(KeyPage.SYMBOLS_1)
                        }
                    }
                ) { tint ->
                    when (keyPage) {
                        KeyPage.LETTERS -> when (shiftState) {
                            ShiftState.OFF -> OutlinedShiftIcon(tint = tint)
                            ShiftState.SHIFTED -> Icon(
                                imageVector = Icons.Rounded.KeyboardCapslock,
                                contentDescription = "Shift active",
                                tint = tint,
                                modifier = Modifier.size(23.dp)
                            )
                            ShiftState.CAPS_LOCK -> Icon(
                                imageVector = Icons.Rounded.KeyboardDoubleArrowUp,
                                contentDescription = "Caps lock",
                                tint = tint,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        KeyPage.SYMBOLS_1 -> Text("=\\<", color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = palette.fontFamily)
                        KeyPage.SYMBOLS_2 -> Text("?123", color = tint, fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = palette.fontFamily)
                    }
                }

                rows[2].forEach { spec ->
                    val display = if (keyPage == KeyPage.LETTERS && shiftState != ShiftState.OFF) {
                        spec.label.uppercase()
                    } else {
                        spec.label
                    }
                    TactileKey(
                        label = display,
                        hint = null,
                        alternates = if (shiftState != ShiftState.OFF) spec.alternates.map { it.uppercase() } else spec.alternates,
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        isSpecial = false,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("key_${spec.label}"),
                        onTap = { onTextCommit(display) },
                        onAltPick = { onTextCommit(it) }
                    )
                }

                BackspaceKey(
                    palette = palette,
                    settings = settings,
                    shape = keyShape,
                    height = keyHeight,
                    modifier = Modifier
                        .weight(1.48f)
                        .testTag("key_backspace"),
                    onBackspace = onBackspace,
                    onDeleteWord = onDeleteWord
                )
            }

            // Bottom Row matching reference: [ ?123 pill ] [ Emoji/, ] [ Globe ] [ Space ] [ . ] [ ↵ pill ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpecialIconKey(
                    palette = palette,
                    settings = settings,
                    shape = pillShape,
                    height = keyHeight,
                    highlighted = false,
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("key_symbols_toggle"),
                    onClick = {
                        onSetKeyPage(if (keyPage == KeyPage.LETTERS) KeyPage.SYMBOLS_1 else KeyPage.LETTERS)
                    }
                ) { tint ->
                    Text(
                        text = if (keyPage == KeyPage.LETTERS) "?123" else "ABC",
                        color = tint,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = palette.fontFamily
                    )
                }

                if (settings.combinedEmojiCommaKey && settings.showEmojiKey) {
                    CombinedEmojiCommaKey(
                        palette = palette,
                        settings = settings,
                        shape = keyShape,
                        height = keyHeight,
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("key_emoji_comma"),
                        onCommaTap = { onTextCommit(",") },
                        onEmojiLongPress = onOpenEmoji
                    )
                } else {
                    TactileKey(
                        label = ",",
                        hint = null,
                        alternates = KeyboardLayouts.alternatesMap[","].orEmpty(),
                        settings = settings,
                        palette = palette,
                        shape = keyShape,
                        height = keyHeight,
                        isSpecial = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("key_comma"),
                        onTap = { onTextCommit(",") },
                        onAltPick = { onTextCommit(it) }
                    )

                    if (settings.showEmojiKey) {
                        SpecialIconKey(
                            palette = palette,
                            settings = settings,
                            shape = keyShape,
                            height = keyHeight,
                            highlighted = false,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("key_emoji"),
                            onClick = onOpenEmoji
                        ) { tint ->
                            Icon(
                                imageVector = Icons.Outlined.SentimentSatisfied,
                                contentDescription = "Open emoji picker",
                                tint = tint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                if (settings.showGlobeKey) {
                    SpecialIconKey(
                        palette = palette,
                        settings = settings,
                        shape = keyShape,
                        height = keyHeight,
                        highlighted = false,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("key_globe"),
                        onClick = onSwitchLanguage
                    ) { tint ->
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = "Switch layout or language",
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                val spaceWeight = when {
                    settings.combinedEmojiCommaKey && settings.showGlobeKey -> 4.3f
                    !settings.combinedEmojiCommaKey && settings.showEmojiKey && settings.showGlobeKey -> 3.4f
                    else -> 4.8f
                }
                SpacebarKey(
                    label = if (settings.layoutType.name == "QWERTY") "English" else settings.layoutType.displayName,
                    palette = palette,
                    settings = settings,
                    shape = keyShape,
                    height = keyHeight,
                    modifier = Modifier
                        .weight(spaceWeight)
                        .testTag("key_space"),
                    onSpace = onSpace,
                    onMoveCursorBy = onMoveCursorBy
                )

                TactileKey(
                    label = ".",
                    hint = null,
                    alternates = KeyboardLayouts.alternatesMap["."].orEmpty(),
                    settings = settings,
                    palette = palette,
                    shape = keyShape,
                    height = keyHeight,
                    isSpecial = true,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("key_period"),
                    onTap = { onTextCommit(".") },
                    onAltPick = { onTextCommit(it) }
                )

                // Capsule Enter Pill matching modern Material You Gboard
                val enterBg = if (settings.accentEnterKey) palette.accent else palette.specialKey
                val enterTint = if (settings.accentEnterKey) palette.onAccent else palette.keyText
                Box(
                    modifier = Modifier
                        .weight(1.5f)
                        .height(keyHeight)
                        .then(
                            if (settings.keyShadowEnabled && settings.keyVisualStyle != KeyVisualStyle.GHOST) {
                                Modifier.shadow(1.5.dp, pillShape)
                            } else Modifier
                        )
                        .clip(pillShape)
                        .background(enterBg)
                        .clickable(onClick = onEnter)
                        .testTag("key_enter"),
                    contentAlignment = Alignment.Center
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
                    color = palette.keyText.copy(alpha = 0.5f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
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
private fun CombinedEmojiCommaKey(
    palette: ResolvedKeyboardPalette,
    settings: KeyboardSettings,
    shape: RoundedCornerShape,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onCommaTap: () -> Unit,
    onEmojiLongPress: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    var triggeredEmoji by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            triggeredEmoji = false
            delay(280L)
            if (isPressed) {
                triggeredEmoji = true
                onEmojiLongPress()
            }
        }
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(
                when {
                    isPressed -> palette.keyPressed
                    settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.specialKey.copy(alpha = 0.25f)
                    else -> palette.specialKey
                }
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    isPressed = true
                    var up = false
                    while (!up) {
                        val ev = awaitPointerEvent()
                        if (ev.changes.none { it.pressed }) up = true
                    }
                    isPressed = false
                    if (!triggeredEmoji) {
                        onCommaTap()
                    }
                }
            },
        contentAlignment = Alignment.Center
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

@Composable
private fun TactileKey(
    label: String,
    hint: String?,
    alternates: List<String>,
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette,
    shape: RoundedCornerShape,
    height: androidx.compose.ui.unit.Dp,
    isSpecial: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onAltPick: (String) -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    var showAlternates by remember { mutableStateOf(false) }

    val baseBg = when {
        settings.keyVisualStyle == KeyVisualStyle.GHOST -> Color.Transparent
        isSpecial -> palette.specialKey
        else -> palette.keySurface
    }
    val bg = if (isPressed) palette.keyPressed else baseBg
    val borderWidth = when {
        settings.keyVisualStyle == KeyVisualStyle.OUTLINED -> 1.5.dp
        settings.keyVisualStyle == KeyVisualStyle.GHOST -> 0.dp
        settings.keyBordersEnabled -> 0.75.dp
        else -> 0.dp
    }
    val shadowElev = if (settings.keyShadowEnabled && settings.keyVisualStyle != KeyVisualStyle.GHOST) 1.5.dp else 0.dp

    LaunchedEffect(isPressed) {
        if (isPressed && alternates.isNotEmpty()) {
            delay(360L)
            if (isPressed) showAlternates = true
        }
    }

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
            )
            .pointerInput(label, alternates) {
                awaitEachGesture {
                    awaitFirstDown()
                    isPressed = true
                    var up = false
                    while (!up) {
                        val event = awaitPointerEvent()
                        if (event.changes.none { it.pressed }) up = true
                    }
                    isPressed = false
                    if (!showAlternates) onTap()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (hint != null) {
            Text(
                text = hint,
                color = palette.keyText.copy(alpha = 0.76f),
                fontSize = 10.sp,
                lineHeight = 10.sp,
                fontFamily = palette.fontFamily,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 4.dp)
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

        if (isPressed && !showAlternates && settings.keyPopupPreview && label.length == 1) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -145)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.specialKey,
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(width = 50.dp, height = 58.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            color = palette.keyText,
                            fontSize = (settings.keyFontSizeSp + 8f).sp,
                            fontFamily = palette.fontFamily,
                            fontWeight = FontWeight.Normal
                        )
                    }
                }
            }
        }

        if (showAlternates && alternates.isNotEmpty()) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -135),
                onDismissRequest = { showAlternates = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.specialKey,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        alternates.take(8).forEach { alt ->
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onAltPick(alt)
                                        showAlternates = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = alt,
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
    }
}

@Composable
private fun SpecialIconKey(
    palette: ResolvedKeyboardPalette,
    settings: KeyboardSettings,
    shape: androidx.compose.ui.graphics.Shape,
    height: androidx.compose.ui.unit.Dp,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit
) {
    val bg = when {
        highlighted -> palette.keyPressed.copy(alpha = 0.72f)
        settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.specialKey.copy(alpha = 0.25f)
        else -> palette.specialKey
    }
    val tint = palette.keyText
    Box(
        modifier = modifier
            .height(height)
            .then(
                if (settings.keyShadowEnabled && settings.keyVisualStyle != KeyVisualStyle.GHOST) {
                    Modifier.shadow(1.dp, shape)
                } else Modifier
            )
            .clip(shape)
            .background(bg)
            .border(
                width = if (settings.keyVisualStyle == KeyVisualStyle.OUTLINED) 1.25.dp else 0.dp,
                color = if (settings.keyVisualStyle == KeyVisualStyle.OUTLINED) palette.keyBorder else Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content(tint)
    }
}

@Composable
private fun BackspaceKey(
    palette: ResolvedKeyboardPalette,
    settings: KeyboardSettings,
    shape: RoundedCornerShape,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit
) {
    var swipeAccum by remember { mutableFloatStateOf(0f) }
    var holding by remember { mutableStateOf(false) }

    LaunchedEffect(holding) {
        if (holding) {
            delay(380L)
            while (holding) {
                onBackspace()
                delay(75L)
            }
        }
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(
                if (settings.keyVisualStyle == KeyVisualStyle.GHOST) palette.specialKey.copy(alpha = 0.25f)
                else palette.specialKey
            )
            .pointerInput(settings.backspaceSwipeDelete) {
                detectHorizontalDragGestures(
                    onDragStart = { swipeAccum = 0f },
                    onDragEnd = {
                        if (settings.backspaceSwipeDelete && swipeAccum < -65f) onDeleteWord()
                        swipeAccum = 0f
                    },
                    onHorizontalDrag = { _, dragAmount -> swipeAccum += dragAmount }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    holding = true
                    var up = false
                    while (!up) {
                        val ev = awaitPointerEvent()
                        if (ev.changes.none { it.pressed }) up = true
                    }
                    holding = false
                    if (abs(swipeAccum) < 25f) onBackspace()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.Backspace,
            contentDescription = "Backspace",
            tint = palette.keyText,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun SpacebarKey(
    label: String,
    palette: ResolvedKeyboardPalette,
    settings: KeyboardSettings,
    shape: RoundedCornerShape,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onSpace: () -> Unit,
    onMoveCursorBy: (Int) -> Unit
) {
    var dragAccum by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val bg = when {
        settings.accentSpacebarPill -> palette.accent.copy(alpha = 0.35f)
        settings.keyVisualStyle == KeyVisualStyle.GHOST -> palette.keySurface.copy(alpha = 0.35f)
        else -> palette.keySurface
    }
    Box(
        modifier = modifier
            .height(height)
            .then(
                if (settings.keyShadowEnabled && settings.keyVisualStyle != KeyVisualStyle.GHOST) {
                    Modifier.shadow(1.dp, shape)
                } else Modifier
            )
            .clip(shape)
            .background(if (isDragging) palette.keyPressed else bg)
            .border(
                width = if (settings.keyBordersEnabled || settings.keyVisualStyle == KeyVisualStyle.OUTLINED) 0.75.dp else 0.dp,
                color = if (settings.keyBordersEnabled || settings.keyVisualStyle == KeyVisualStyle.OUTLINED) palette.keyBorder else Color.Transparent,
                shape = shape
            )
            .pointerInput(settings.spacebarCursorControl) {
                if (settings.spacebarCursorControl) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragAccum = 0f
                            isDragging = true
                        },
                        onDragEnd = {
                            dragAccum = 0f
                            isDragging = false
                        },
                        onDragCancel = {
                            dragAccum = 0f
                            isDragging = false
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccum += dragAmount
                            val step = 22f
                            while (dragAccum >= step) {
                                onMoveCursorBy(1)
                                dragAccum -= step
                            }
                            while (dragAccum <= -step) {
                                onMoveCursorBy(-1)
                                dragAccum += step
                            }
                        }
                    )
                }
            }
            .clickable(onClick = onSpace),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isDragging) "◂  Cursor  ▸" else label,
            color = palette.keyText.copy(alpha = if (isDragging) 1f else 0.88f),
            fontSize = 14.sp,
            fontFamily = palette.fontFamily,
            fontWeight = FontWeight.Normal,
            maxLines = 1
        )
    }
}
