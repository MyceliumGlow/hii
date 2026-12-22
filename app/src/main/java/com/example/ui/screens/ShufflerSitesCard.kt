package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.KeyboardSettings
import com.example.data.model.ShufflerSite
import com.example.data.model.ShufflerSiteKind
import com.example.data.repository.RandomThemeRepository
import java.util.UUID

@Composable
fun ShufflerSitesCard(
    settings: KeyboardSettings,
    isShufflingTheme: Boolean,
    onShuffleNow: () -> Unit,
    onSaveOffline: () -> Unit,
    onToggleSite: (String) -> Unit,
    onUpsertSite: (ShufflerSite) -> Unit,
    onDeleteSite: (String) -> Unit,
    onRestoreDefaults: () -> Unit,
    onTogglePreferLandscape: (Boolean) -> Unit,
    onTestSite: suspend (ShufflerSite) -> Result<Int>,
    modifier: Modifier = Modifier
) {
    var editingSite by remember { mutableStateOf<ShufflerSite?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val enabledCount = settings.shufflerSites.count { it.enabled }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Random Adaptive Themes",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = if (enabledCount == 0) "No sites enabled — enable or add one below"
                        else "$enabledCount ${if (enabledCount == 1) "site" else "sites"} active · auto-matches key colors",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f)
                    )
                }
            }

            // Current attribution banner when a random/custom image theme is active
            if (settings.activeRandomTitle.isNotBlank() && settings.themeId == "random_adaptive") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.activeRandomTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (settings.activeRandomSource.isNotBlank()) {
                                Text(
                                    text = settings.activeRandomSource,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Primary shuffle + save row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onShuffleNow,
                    enabled = !isShufflingTheme && (enabledCount > 0 || settings.offlineOnlyMode),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shuffle_random_theme_button")
                ) {
                    if (isShufflingTheme) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Fetching…")
                    } else {
                        Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (settings.offlineOnlyMode) "Cycle Local" else "Shuffle Theme")
                    }
                }

                if (settings.themeId == "random_adaptive") {
                    OutlinedButton(
                        onClick = onSaveOffline,
                        modifier = Modifier.testTag("save_random_offline_button")
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            }

            // Landscape toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Prefer Wide / Landscape",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Turn off for more anime character variety (pair with Top framing)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = settings.preferLandscapeShuffler,
                    onCheckedChange = onTogglePreferLandscape,
                    modifier = Modifier.testTag("prefer_landscape_switch")
                )
            }

            // Header for customizable sites list
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shuffler Sites",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRestoreDefaults,
                    modifier = Modifier.testTag("restore_default_sites_button")
                ) {
                    Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Defaults")
                }
            }

            // Customizable site rows
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.shufflerSites.forEach { site ->
                    ShufflerSiteRow(
                        site = site,
                        onToggle = { onToggleSite(site.id) },
                        onEdit = { editingSite = site },
                        onDelete = { onDeleteSite(site.id) }
                    )
                }
                if (settings.shufflerSites.isEmpty()) {
                    Text(
                        text = "All sites removed. Add your own HTTPS source or tap Defaults.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_shuffler_site_button")
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Custom Site / Anime Feed")
            }
        }
    }

    if (showAddDialog) {
        ShufflerSiteDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onTestSite = onTestSite,
            onSave = { site ->
                onUpsertSite(site)
                showAddDialog = false
            }
        )
    }

    editingSite?.let { current ->
        ShufflerSiteDialog(
            initial = current,
            onDismiss = { editingSite = null },
            onTestSite = onTestSite,
            onSave = { updated ->
                onUpsertSite(updated)
                editingSite = null
            }
        )
    }
}

@Composable
private fun ShufflerSiteRow(
    site: ShufflerSite,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val bgColor = if (site.enabled) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
    }
    val borderColor = if (site.enabled) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 2.dp)
            .testTag("shuffler_site_row_${site.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Check badge
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    if (site.enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainerHighest
                ),
            contentAlignment = Alignment.Center
        ) {
            if (site.enabled) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Enabled",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = site.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (site.enabled) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = site.kind.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                if (site.apiKey.isNotBlank() || site.userId.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = "Auth",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            val meta = when {
                site.tags.isNotBlank() -> "Tags: ${site.tags}"
                site.endpoint.isNotBlank() -> site.endpoint.removePrefix("https://")
                else -> site.kind.displayName
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onEdit,
            modifier = Modifier.testTag("edit_site_${site.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit ${site.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_site_${site.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete ${site.name}",
                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun ShufflerSiteDialog(
    initial: ShufflerSite?,
    onDismiss: () -> Unit,
    onTestSite: suspend (ShufflerSite) -> Result<Int>,
    onSave: (ShufflerSite) -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedKind by remember { mutableStateOf(initial?.kind ?: ShufflerSiteKind.CUSTOM_JSON) }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var endpoint by remember { mutableStateOf(initial?.endpoint ?: "") }
    var tags by remember { mutableStateOf(initial?.tags ?: "") }
    var jsonFieldHint by remember { mutableStateOf(initial?.jsonFieldHint ?: "") }
    var apiKey by remember { mutableStateOf(initial?.apiKey ?: "") }
    var userId by remember { mutableStateOf(initial?.userId ?: "") }
    var showApiKey by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var testSuccess by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }

    val availableKinds = listOf(
        ShufflerSiteKind.WAIFU_PICS,
        ShufflerSiteKind.NEKOS_BEST,
        ShufflerSiteKind.WAIFU_IM,
        ShufflerSiteKind.SAFEBOORU,
        ShufflerSiteKind.CUSTOM_JSON,
        ShufflerSiteKind.CUSTOM_IMAGE,
        ShufflerSiteKind.PICSUM,
        ShufflerSiteKind.ARTIC,
        ShufflerSiteKind.NASA,
        ShufflerSiteKind.WIKIMEDIA
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Shuffler Site" else "Edit Site") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Source Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableKinds.forEach { kind ->
                        FilterChip(
                            selected = selectedKind == kind,
                            onClick = {
                                selectedKind = kind
                                errorText = null
                                if (name.isBlank()) name = kind.displayName
                            },
                            label = { Text(kind.displayName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Site name") },
                    placeholder = { Text(selectedKind.displayName) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("site_dialog_name_input")
                )

                if (selectedKind.requiresEndpoint) {
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = {
                            endpoint = it
                            errorText = null
                        },
                        label = {
                            Text(
                                if (selectedKind == ShufflerSiteKind.CUSTOM_IMAGE) "Direct HTTPS Image URL"
                                else "HTTPS JSON / XML / Web URL"
                            )
                        },
                        placeholder = {
                            Text(
                                if (selectedKind == ShufflerSiteKind.CUSTOM_IMAGE) "https://example.com/wallpaper.jpg"
                                else "https://example.com/api?tags={tag}&page={page}"
                            )
                        },
                        supportingText = {
                            Text(
                                if (selectedKind == ShufflerSiteKind.CUSTOM_IMAGE) "Must be a direct HTTPS image link"
                                else "Auto-parses JSON, XML/RSS & HTML · supports {tag} and {page}"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("site_dialog_endpoint_input")
                    )
                }

                if (selectedKind != ShufflerSiteKind.CUSTOM_IMAGE && selectedKind != ShufflerSiteKind.PICSUM) {
                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text("Tags / Categories (comma-separated)") },
                        placeholder = {
                            Text(
                                when (selectedKind) {
                                    ShufflerSiteKind.WAIFU_PICS -> "waifu, neko, shinobu, megumin"
                                    ShufflerSiteKind.NEKOS_BEST -> "neko, waifu, kitsune"
                                    ShufflerSiteKind.WAIFU_IM -> "waifu, maid, uniform"
                                    ShufflerSiteKind.SAFEBOORU -> "scenery, cherry_blossoms, blue_sky"
                                    else -> "optional keywords"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("site_dialog_tags_input")
                    )
                }

                if (selectedKind == ShufflerSiteKind.CUSTOM_JSON) {
                    OutlinedTextField(
                        value = jsonFieldHint,
                        onValueChange = { jsonFieldHint = it },
                        label = { Text("JSON path hint (optional)") },
                        placeholder = { Text("e.g. url or posts.file_url") },
                        supportingText = { Text("Leave blank to auto-detect images across JSON, XML or HTML") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (selectedKind.requiresEndpoint) {
                    OutlinedTextField(
                        value = userId,
                        onValueChange = { userId = it },
                        label = { Text("User ID (optional)") },
                        placeholder = { Text("Sent as user_id= or {user_id}") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("site_dialog_userid_input")
                    )

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key (optional)") },
                        placeholder = { Text("Sent as api_key= or {api_key}") },
                        supportingText = { Text("Stored locally on this device · sent only to this endpoint") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showApiKey) "Hide API key" else "Show API key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("site_dialog_apikey_input")
                    )
                }

                OutlinedButton(
                    onClick = {
                        errorText = null
                        testStatus = null
                        if (selectedKind.requiresEndpoint) {
                            val err = RandomThemeRepository.validateSiteUrl(
                                RandomThemeRepository.sanitizePlaceholders(endpoint)
                            )
                            if (err != null) {
                                errorText = err
                                return@OutlinedButton
                            }
                        }
                        val draft = ShufflerSite(
                            id = initial?.id ?: "draft_test",
                            name = name.trim().ifEmpty { selectedKind.displayName },
                            kind = selectedKind,
                            endpoint = if (selectedKind.requiresEndpoint) endpoint.trim() else "",
                            tags = tags.trim(),
                            jsonFieldHint = if (selectedKind == ShufflerSiteKind.CUSTOM_JSON) jsonFieldHint.trim() else "",
                            apiKey = if (selectedKind.requiresEndpoint) apiKey.trim() else "",
                            userId = if (selectedKind.requiresEndpoint) userId.trim() else "",
                            enabled = true,
                            isBuiltIn = false
                        )
                        isTesting = true
                        scope.launch {
                            val result = onTestSite(draft)
                            isTesting = false
                            result.onSuccess { count ->
                                testSuccess = count > 0
                                testStatus = if (count > 0) "Found $count image ${if (count == 1) "URL" else "URLs"}"
                                else "Connected, but no usable HTTPS images were found"
                            }.onFailure { ex ->
                                testSuccess = false
                                testStatus = ex.message ?: "Request failed"
                            }
                        }
                    },
                    enabled = !isTesting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("site_dialog_test_button")
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Testing source…")
                    } else {
                        Text("Test Source")
                    }
                }

                if (testStatus != null) {
                    Text(
                        text = testStatus.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (testSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedKind.requiresEndpoint) {
                        val err = RandomThemeRepository.validateSiteUrl(
                            RandomThemeRepository.sanitizePlaceholders(endpoint)
                        )
                        if (err != null) {
                            errorText = err
                            return@Button
                        }
                    }
                    val finalSite = ShufflerSite(
                        id = initial?.id ?: "site_${UUID.randomUUID().toString().take(8)}",
                        name = name.trim().ifEmpty { selectedKind.displayName },
                        kind = selectedKind,
                        endpoint = if (selectedKind.requiresEndpoint) endpoint.trim() else "",
                        tags = tags.trim(),
                        jsonFieldHint = if (selectedKind == ShufflerSiteKind.CUSTOM_JSON) jsonFieldHint.trim() else "",
                        apiKey = if (selectedKind.requiresEndpoint) apiKey.trim() else "",
                        userId = if (selectedKind.requiresEndpoint) userId.trim() else "",
                        enabled = initial?.enabled ?: true,
                        isBuiltIn = initial?.isBuiltIn ?: false
                    )
                    onSave(finalSite)
                },
                modifier = Modifier.testTag("site_dialog_save_button")
            ) {
                Text(if (initial == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
