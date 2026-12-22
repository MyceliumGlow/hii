package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BackdropFocus
import com.example.data.model.BackdropStyle
import com.example.data.model.CustomThemeEntity
import com.example.data.model.ImageApiSource
import com.example.data.model.KeyVisualStyle
import com.example.data.model.KeyboardSettings
import com.example.data.model.KeyboardThemePreset
import com.example.data.model.KeyboardThemePresets
import com.example.data.model.ThemeBrightnessMode
import com.example.data.repository.RandomThemeRepository
import com.example.ui.keyboard.rememberResolvedKeyboardPalette

@Composable
fun ThemesScreen(
    viewModel: KeyCraftViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customThemes by viewModel.customThemes.collectAsStateWithLifecycle()
    val isShufflingTheme by viewModel.isShufflingTheme.collectAsStateWithLifecycle()
    val palette = rememberResolvedKeyboardPalette(settings)

    var showSaveDialog by remember { mutableStateOf(false) }

    val previewCustomBitmap = remember(settings.customBackdropUri, settings.backdropStyle) {
        if (settings.backdropStyle == BackdropStyle.CUSTOM_PHOTO && !settings.customBackdropUri.isNullOrBlank()) {
            RandomThemeRepository.decodeBackdropBitmap(context, settings.customBackdropUri)?.asImageBitmap()
        } else null
    }
    val previewAlignment = when (settings.backdropFocus) {
        BackdropFocus.TOP -> Alignment.TopCenter
        BackdropFocus.CENTER -> Alignment.Center
        BackdropFocus.BOTTOM -> Alignment.BottomCenter
    }
    val previewBlur = if (settings.backdropBlurDp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(settings.backdropBlurDp.dp)
    } else Modifier

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.saveCustomBackdropFromUri(uri)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Theme Studio",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Material You wallpaper sync, curated palettes & custom backdrops",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live miniature keyboard preview card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Brush.verticalGradient(listOf(palette.bgStart, palette.bgEnd)))
                    )
                    if (previewCustomBitmap != null) {
                        Image(
                            bitmap = previewCustomBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = previewAlignment,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(24.dp))
                                .then(previewBlur)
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
                            alignment = previewAlignment,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(24.dp))
                                .then(previewBlur)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    (if (palette.isDark) Color.Black else Color.White)
                                        .copy(alpha = palette.backdropDimAlpha)
                                )
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MiniKeyRow(listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"), palette, settings)
                        MiniKeyRow(listOf("A", "S", "D", "F", "G", "H", "J", "K", "L"), palette, settings, inset = true)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val cornerActionShape = if (settings.pillCornerActionKeys) CircleShape
                                else RoundedCornerShape(settings.keyCornerRadiusDp.dp.coerceAtMost(14.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(26.dp)
                                    .clip(cornerActionShape)
                                    .background(palette.specialKey),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("?123", color = palette.keyText, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(4.2f)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(settings.keyCornerRadiusDp.dp.coerceAtMost(14.dp)))
                                    .background(if (settings.accentSpacebarPill) palette.accent.copy(alpha = 0.25f) else palette.keySurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(settings.layoutType.shortLabel, color = palette.keyHint, fontSize = 9.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(26.dp)
                                    .clip(cornerActionShape)
                                    .background(if (settings.accentEnterKey) palette.accent else palette.specialKey),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("↵", color = if (settings.accentEnterKey) palette.onAccent else palette.keyText, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Material You Dynamic Color Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Android Dynamic Theme",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Automatically matches your wallpaper palette",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Switch(
                            checked = settings.useDynamicColor && settings.themeId == "dynamic_you",
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings {
                                    it.copy(
                                        useDynamicColor = enabled,
                                        themeId = if (enabled) "dynamic_you" else "pixel_mist",
                                        backdropStyle = if (enabled) BackdropStyle.SOLID else it.backdropStyle
                                    )
                                }
                            },
                            modifier = Modifier.testTag("dynamic_theme_switch")
                        )
                    }

                    // Live dynamic swatches
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary,
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        ).forEach { color ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape)
                            )
                        }
                    }

                    // Brightness mode chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeBrightnessMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.brightnessMode == mode,
                                onClick = { viewModel.updateSettings { it.copy(brightnessMode = mode) } },
                                label = { Text(mode.displayName) },
                                modifier = Modifier.testTag("brightness_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Random Adaptive Themes (Customizable Multi-Site Shuffler)
        item {
            ShufflerSitesCard(
                settings = settings,
                isShufflingTheme = isShufflingTheme,
                onShuffleNow = { viewModel.shuffleRandomTheme() },
                onSaveOffline = { showSaveDialog = true },
                onToggleSite = viewModel::toggleShufflerSite,
                onUpsertSite = viewModel::upsertShufflerSite,
                onDeleteSite = viewModel::deleteShufflerSite,
                onRestoreDefaults = viewModel::restoreDefaultShufflerSites,
                onTogglePreferLandscape = { enabled ->
                    viewModel.updateSettings { it.copy(preferLandscapeShuffler = enabled) }
                },
                onTestSite = viewModel::testShufflerSite
            )
        }

        // Curated Presets Grid
        item {
            Text(
                text = "Curated Themes",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KeyboardThemePresets.all.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { preset ->
                            PresetThemeTile(
                                preset = preset,
                                selected = settings.themeId == preset.id,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_preset_${preset.id}"),
                                onClick = {
                                    viewModel.updateSettings {
                                        it.copy(
                                            themeId = preset.id,
                                            useDynamicColor = preset.isDynamic,
                                            backdropStyle = preset.backdropStyle,
                                            keyVisualStyle = preset.keyVisualStyle,
                                            keySurfaceOpacity = preset.keyOpacity,
                                            backdropDimAlpha = preset.dimAlpha,
                                            customAccentArgb = preset.accentArgb,
                                            customBgStartArgb = preset.bgStartArgb,
                                            customBgEndArgb = preset.bgEndArgb,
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
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Backdrops & Photo Picker
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Wallpaper, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Keyboard Backdrop",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BackdropStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.backdropStyle == style,
                                onClick = {
                                    if (style == BackdropStyle.CUSTOM_PHOTO) {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    } else {
                                        viewModel.updateSettings {
                                            it.copy(
                                                backdropStyle = style,
                                                keySurfaceOpacity = if (style in listOf(BackdropStyle.AURORA, BackdropStyle.DUNES, BackdropStyle.FOREST)) 0.72f else 0.94f
                                            )
                                        }
                                    }
                                },
                                label = { Text(style.displayName) },
                                modifier = Modifier.testTag("backdrop_${style.name.lowercase()}")
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_photo_backdrop_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Photo from Gallery")
                    }

                    SliderRow(
                        label = "Backdrop Dim",
                        valueText = "${(settings.backdropDimAlpha * 100).toInt()}%",
                        value = settings.backdropDimAlpha,
                        range = 0f..0.85f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(backdropDimAlpha = v) } }
                    )

                    SliderRow(
                        label = "Backdrop Blur",
                        valueText = if (settings.backdropBlurDp < 0.5f) "Off" else "${settings.backdropBlurDp.toInt()} dp",
                        value = settings.backdropBlurDp,
                        range = 0f..16f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(backdropBlurDp = v) } }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Framing",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        BackdropFocus.entries.forEach { focus ->
                            FilterChip(
                                selected = settings.backdropFocus == focus,
                                onClick = { viewModel.updateSettings { it.copy(backdropFocus = focus) } },
                                label = { Text(focus.displayName) },
                                modifier = Modifier.testTag("backdrop_focus_${focus.name.lowercase()}")
                            )
                        }
                    }

                    SliderRow(
                        label = "Key Surface Opacity",
                        valueText = "${(settings.keySurfaceOpacity * 100).toInt()}%",
                        value = settings.keySurfaceOpacity,
                        range = 0.25f..1f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(keySurfaceOpacity = v) } }
                    )
                }
            }
        }

        // Full per-slot RGB & Hex Color Editor
        item {
            CustomColorPaletteCard(
                settings = settings,
                palette = palette,
                onUpdateSettings = { transform -> viewModel.updateSettings(transform) }
            )
        }

        // Custom Accent & Key Visual Style Builder
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Custom Accent & Key Style",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KeyboardThemePresets.accentSwatches.forEach { argb ->
                            val selected = settings.customAccentArgb == argb && settings.themeId == "custom"
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Black.copy(alpha = 0.12f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        viewModel.updateSettings {
                                            it.copy(
                                                themeId = "custom",
                                                useDynamicColor = false,
                                                customAccentArgb = argb
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KeyVisualStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.keyVisualStyle == style,
                                onClick = { viewModel.updateSettings { it.copy(keyVisualStyle = style) } },
                                label = { Text(style.displayName) }
                            )
                        }
                    }

                    SliderRow(
                        label = "Key Corner Radius",
                        valueText = "${settings.keyCornerRadiusDp.toInt()} dp",
                        value = settings.keyCornerRadiusDp,
                        range = 2f..20f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(keyCornerRadiusDp = v) } }
                    )

                    ToggleSettingRow(
                        title = "Key Borders",
                        checked = settings.keyBordersEnabled,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(keyBordersEnabled = c) } }
                    )
                    ToggleSettingRow(
                        title = "Key Elevation Shadow",
                        checked = settings.keyShadowEnabled,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(keyShadowEnabled = c) } }
                    )
                    ToggleSettingRow(
                        title = "Accent Enter Key",
                        checked = settings.accentEnterKey,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(accentEnterKey = c) } }
                    )
                    ToggleSettingRow(
                        title = "Tinted Spacebar Pill",
                        checked = settings.accentSpacebarPill,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(accentSpacebarPill = c) } }
                    )

                    Button(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_custom_theme_button")
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save as Custom Theme")
                    }
                }
            }
        }

        // Saved Custom Themes
        if (customThemes.isNotEmpty()) {
            item {
                Text(
                    text = "Saved Custom Themes",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    customThemes.forEach { saved ->
                        SavedThemeRow(
                            theme = saved,
                            onApply = { viewModel.applyCustomTheme(saved) },
                            onDelete = { viewModel.deleteCustomTheme(saved.id) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Theme") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Theme name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentAsCustomTheme(name)
                        showSaveDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MiniKeyRow(
    labels: List<String>,
    palette: com.example.ui.keyboard.ResolvedKeyboardPalette,
    settings: KeyboardSettings,
    inset: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (inset) Spacer(Modifier.weight(0.4f))
        labels.forEach { label ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
                    .clip(RoundedCornerShape(settings.keyCornerRadiusDp.dp.coerceAtMost(12.dp)))
                    .background(palette.keySurface)
                    .border(
                        if (settings.keyBordersEnabled) 0.5.dp else 0.dp,
                        if (settings.keyBordersEnabled) palette.keyBorder else Color.Transparent,
                        RoundedCornerShape(settings.keyCornerRadiusDp.dp.coerceAtMost(12.dp))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = palette.keyText,
                    fontSize = 10.sp,
                    fontFamily = palette.fontFamily,
                    fontWeight = if (settings.boldKeyLabels) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
        if (inset) Spacer(Modifier.weight(0.4f))
    }
}

@Composable
private fun PresetThemeTile(
    preset: KeyboardThemePreset,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgRes = when (preset.backdropStyle) {
        BackdropStyle.AURORA -> R.drawable.img_theme_backdrop_aurora_1797888478786
        BackdropStyle.DUNES -> R.drawable.img_theme_backdrop_dunes_1797888493296
        BackdropStyle.FOREST -> R.drawable.img_theme_backdrop_forest_1797888494009
        else -> null
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
            ) {
                if (bgRes != null) {
                    Image(
                        painter = painterResource(id = bgRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        if (preset.isDynamic) MaterialTheme.colorScheme.primaryContainer else Color(preset.bgStartArgb),
                                        if (preset.isDynamic) MaterialTheme.colorScheme.secondaryContainer else Color(preset.bgEndArgb)
                                    )
                                )
                            )
                    )
                }

                // Miniature key row inside card
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    repeat(5) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (idx == 4) {
                                        if (preset.isDynamic) MaterialTheme.colorScheme.primary else Color(preset.accentArgb)
                                    } else {
                                        if (preset.isDynamic) MaterialTheme.colorScheme.surfaceContainerLowest
                                        else Color(preset.keySurfaceArgb).copy(alpha = preset.keyOpacity)
                                    }
                                )
                        )
                    }
                }

                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SavedThemeRow(
    theme: CustomThemeEntity,
    onApply: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val thumb = remember(theme.customBackdropUri) {
        RandomThemeRepository.decodeBackdropBitmap(context, theme.customBackdropUri)?.asImageBitmap()
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onApply)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.5.dp, Color(theme.accentArgb), RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(theme.accentArgb))
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = theme.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    if (theme.sourceLabel.isNotBlank()) {
                        append(theme.sourceLabel)
                        append(" · Cached")
                    } else {
                        append(theme.keyStyleName.lowercase().replaceFirstChar { it.uppercase() })
                        append(" · ")
                        append(theme.backdropStyleName.lowercase().replaceFirstChar { it.uppercase() })
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, "Delete theme", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
fun ToggleSettingRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
