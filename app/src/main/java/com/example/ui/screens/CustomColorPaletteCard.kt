package com.example.ui.screens

import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BackdropStyle
import com.example.data.model.KeyboardSettings
import com.example.ui.keyboard.ResolvedKeyboardPalette
import kotlin.math.roundToInt

private enum class ThemeColorSlot(val label: String, val testTag: String, val nullable: Boolean) {
    ACCENT("Accent", "color_slot_accent", false),
    ON_ACCENT("On Accent", "color_slot_on_accent", true),
    BG_START("BG Top", "color_slot_bg_start", false),
    BG_END("BG Bottom", "color_slot_bg_end", false),
    KEY_SURFACE("Key Fill", "color_slot_key_surface", true),
    SPECIAL_KEY("Special Keys", "color_slot_special_key", true),
    KEY_TEXT("Key Text", "color_slot_key_text", true),
    KEY_HINT("Hint Text", "color_slot_key_hint", true)
}

@Composable
fun CustomColorPaletteCard(
    settings: KeyboardSettings,
    palette: ResolvedKeyboardPalette,
    onUpdateSettings: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSlot by remember { mutableStateOf<ThemeColorSlot?>(null) }

    fun currentArgb(slot: ThemeColorSlot): Long = when (slot) {
        ThemeColorSlot.ACCENT -> palette.accent.toArgb().toLong() and 0xFFFFFFFFL
        ThemeColorSlot.ON_ACCENT -> (settings.customOnAccentArgb ?: (palette.onAccent.toArgb().toLong() and 0xFFFFFFFFL))
        ThemeColorSlot.BG_START -> palette.bgStart.toArgb().toLong() and 0xFFFFFFFFL
        ThemeColorSlot.BG_END -> palette.bgEnd.toArgb().toLong() and 0xFFFFFFFFL
        ThemeColorSlot.KEY_SURFACE -> (settings.customKeySurfaceArgb ?: (palette.keySurface.copy(alpha = 1f).toArgb().toLong() and 0xFFFFFFFFL))
        ThemeColorSlot.SPECIAL_KEY -> (settings.customSpecialKeyArgb ?: (palette.specialKey.copy(alpha = 1f).toArgb().toLong() and 0xFFFFFFFFL))
        ThemeColorSlot.KEY_TEXT -> (settings.customKeyTextArgb ?: (palette.keyText.toArgb().toLong() and 0xFFFFFFFFL))
        ThemeColorSlot.KEY_HINT -> (settings.customKeyHintArgb ?: (palette.keyHint.toArgb().toLong() and 0xFFFFFFFFL))
    }

    fun applySlotColor(slot: ThemeColorSlot, argb: Long?) {
        onUpdateSettings { s ->
            val keepRandom = s.themeId == "random_adaptive"
            val nextThemeId = if (keepRandom) "random_adaptive" else "custom"
            val base = s.copy(
                themeId = nextThemeId,
                useDynamicColor = false,
                customBgStartArgb = if (s.themeId != "custom" && !keepRandom) palette.bgStart.toArgb().toLong() and 0xFFFFFFFFL else s.customBgStartArgb,
                customBgEndArgb = if (s.themeId != "custom" && !keepRandom) palette.bgEnd.toArgb().toLong() and 0xFFFFFFFFL else s.customBgEndArgb,
                customAccentArgb = if (s.themeId != "custom" && !keepRandom) palette.accent.toArgb().toLong() and 0xFFFFFFFFL else s.customAccentArgb
            )
            when (slot) {
                ThemeColorSlot.ACCENT -> base.copy(customAccentArgb = argb ?: base.customAccentArgb)
                ThemeColorSlot.ON_ACCENT -> base.copy(customOnAccentArgb = argb)
                ThemeColorSlot.BG_START -> base.copy(
                    customBgStartArgb = argb ?: base.customBgStartArgb,
                    backdropStyle = if (base.backdropStyle == BackdropStyle.SOLID) BackdropStyle.GRADIENT else base.backdropStyle
                )
                ThemeColorSlot.BG_END -> base.copy(
                    customBgEndArgb = argb ?: base.customBgEndArgb,
                    backdropStyle = if (base.backdropStyle == BackdropStyle.SOLID) BackdropStyle.GRADIENT else base.backdropStyle
                )
                ThemeColorSlot.KEY_SURFACE -> base.copy(customKeySurfaceArgb = argb)
                ThemeColorSlot.SPECIAL_KEY -> base.copy(customSpecialKeyArgb = argb)
                ThemeColorSlot.KEY_TEXT -> base.copy(customKeyTextArgb = argb)
                ThemeColorSlot.KEY_HINT -> base.copy(customKeyHintArgb = argb)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Colorize,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Full Color Editor",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any role to dial exact RGB or #HEX colors",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2-column grid of color role swatches
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeColorSlot.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { slot ->
                            ColorSlotTile(
                                label = slot.label,
                                argb = currentArgb(slot),
                                isOverridden = when (slot) {
                                    ThemeColorSlot.ON_ACCENT -> settings.customOnAccentArgb != null
                                    ThemeColorSlot.KEY_SURFACE -> settings.customKeySurfaceArgb != null
                                    ThemeColorSlot.SPECIAL_KEY -> settings.customSpecialKeyArgb != null
                                    ThemeColorSlot.KEY_TEXT -> settings.customKeyTextArgb != null
                                    ThemeColorSlot.KEY_HINT -> settings.customKeyHintArgb != null
                                    else -> settings.themeId == "custom" || settings.themeId == "random_adaptive"
                                },
                                onClick = { activeSlot = slot },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(slot.testTag)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val top = currentArgb(ThemeColorSlot.BG_START)
                        val bottom = currentArgb(ThemeColorSlot.BG_END)
                        onUpdateSettings { s ->
                            val keepRandom = s.themeId == "random_adaptive"
                            s.copy(
                                themeId = if (keepRandom) "random_adaptive" else "custom",
                                useDynamicColor = false,
                                backdropStyle = if (s.backdropStyle == BackdropStyle.SOLID) BackdropStyle.GRADIENT else s.backdropStyle,
                                customBgStartArgb = bottom,
                                customBgEndArgb = top
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("swap_bg_gradient_button")
                ) {
                    Icon(Icons.Rounded.SwapVert, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Swap BG", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        onUpdateSettings { s ->
                            s.copy(
                                customKeySurfaceArgb = null,
                                customSpecialKeyArgb = null,
                                customKeyTextArgb = null,
                                customKeyHintArgb = null,
                                customOnAccentArgb = null,
                                customThemeIsDark = null
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reset_color_overrides_button")
                ) {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Auto Match", maxLines = 1)
                }
            }
        }
    }

    activeSlot?.let { slot ->
        HexColorPickerDialog(
            title = "${slot.label} Color",
            initialArgb = currentArgb(slot),
            allowReset = slot.nullable,
            onDismiss = { activeSlot = null },
            onReset = {
                applySlotColor(slot, null)
                activeSlot = null
            },
            onApply = { picked ->
                applySlotColor(slot, picked)
                activeSlot = null
            }
        )
    }
}

@Composable
private fun ColorSlotTile(
    label: String,
    argb: Long,
    isOverridden: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hex = remember(argb) { formatHex(argb) }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = 1.dp,
                color = if (isOverridden) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(argb))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = hex,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HexColorPickerDialog(
    title: String,
    initialArgb: Long,
    allowReset: Boolean,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onApply: (Long) -> Unit
) {
    val initColorInt = initialArgb.toInt()
    var r by remember { mutableIntStateOf(AndroidColor.red(initColorInt)) }
    var g by remember { mutableIntStateOf(AndroidColor.green(initColorInt)) }
    var b by remember { mutableIntStateOf(AndroidColor.blue(initColorInt)) }
    var hexInput by remember { mutableStateOf(formatHex(initialArgb)) }
    var hexError by remember { mutableStateOf(false) }

    val currentArgb = remember(r, g, b) {
        (0xFFL shl 24) or ((r.toLong() and 0xFFL) shl 16) or ((g.toLong() and 0xFFL) shl 8) or (b.toLong() and 0xFFL)
    }

    val quickPalette = remember {
        listOf(
            0xFF000000L, 0xFF14161BL, 0xFF20242EL, 0xFF333947L,
            0xFFFFFFFFL, 0xFFF1F3F6L, 0xFFE53935L, 0xFFFF6D00L,
            0xFFFBC02DL, 0xFF43A047L, 0xFF00ACC1L, 0xFF1E88E5L,
            0xFF5E35B1L, 0xFFD81B60L
        )
    }

    fun syncHexFromRgb(nr: Int, ng: Int, nb: Int) {
        val packed = (0xFFL shl 24) or ((nr.toLong() and 0xFFL) shl 16) or ((ng.toLong() and 0xFFL) shl 8) or (nb.toLong() and 0xFFL)
        hexInput = formatHex(packed)
        hexError = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(currentArgb))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
                    Text(
                        text = formatHex(currentArgb),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (lum > 0.52) Color(0xFF14161B) else Color.White
                    )
                }

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw.take(9)
                        val parsed = parseHexColor(raw)
                        if (parsed != null) {
                            val c = parsed.toInt()
                            r = AndroidColor.red(c)
                            g = AndroidColor.green(c)
                            b = AndroidColor.blue(c)
                            hexError = false
                        } else {
                            hexError = raw.trim().isNotEmpty()
                        }
                    },
                    label = { Text("Hex Color (#RRGGBB)") },
                    isError = hexError,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hex_color_input")
                )

                RgbSlider("R", r, Color(0xFFE53935)) { nv ->
                    r = nv
                    syncHexFromRgb(nv, g, b)
                }
                RgbSlider("G", g, Color(0xFF43A047)) { nv ->
                    g = nv
                    syncHexFromRgb(r, nv, b)
                }
                RgbSlider("B", b, Color(0xFF1E88E5)) { nv ->
                    b = nv
                    syncHexFromRgb(r, g, nv)
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPalette.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (argb == currentArgb) 2.5.dp else 1.dp,
                                    color = if (argb == currentArgb) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    val c = argb.toInt()
                                    r = AndroidColor.red(c)
                                    g = AndroidColor.green(c)
                                    b = AndroidColor.blue(c)
                                    hexInput = formatHex(argb)
                                    hexError = false
                                }
                        )
                    }
                }
            }
        },
        dismissButton = {
            Row {
                if (allowReset) {
                    TextButton(onClick = onReset) { Text("Auto") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(currentArgb) },
                enabled = !hexError,
                modifier = Modifier.testTag("hex_color_apply_button")
            ) { Text("Apply") }
        }
    )
}

@Composable
private fun RgbSlider(
    channel: String,
    value: Int,
    tint: Color,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = channel,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
            color = tint,
            modifier = Modifier.width(16.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value.toString().padStart(3, ' '),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(28.dp)
        )
    }
}

private fun formatHex(argb: Long): String {
    val rgb = argb and 0xFFFFFFL
    return String.format("#%06X", rgb)
}

private fun parseHexColor(raw: String): Long? {
    val cleaned = raw.trim().removePrefix("#").uppercase()
    if (cleaned.length != 6 || !cleaned.all { it in '0'..'9' || it in 'A'..'F' }) return null
    return cleaned.toLongOrNull(16)?.let { 0xFF000000L or it }
}
