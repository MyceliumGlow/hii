package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

enum class AppDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    PLAY("Play", Icons.Rounded.Keyboard, Icons.Outlined.Keyboard),
    THEMES("Themes", Icons.Rounded.Palette, Icons.Outlined.Palette),
    CUSTOMIZE("Customize", Icons.Rounded.Tune, Icons.Outlined.Tune),
    PINBOARD("Pinboard", Icons.Rounded.ContentPaste, Icons.Outlined.ContentPaste)
}

@Composable
fun KeyCraftApp(
    viewModel: KeyCraftViewModel = viewModel()
) {
    var currentTab by rememberSaveable { mutableStateOf(AppDestination.PLAY) }

    if (currentTab != AppDestination.PLAY) {
        BackHandler { currentTab = AppDestination.PLAY }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val screenContent: @Composable (Modifier) -> Unit = { contentMod ->
            Box(modifier = contentMod.fillMaxSize()) {
                when (currentTab) {
                    AppDestination.PLAY -> PlaygroundScreen(
                        viewModel = viewModel,
                        onNavigateToThemes = { currentTab = AppDestination.THEMES },
                        onNavigateToCustomize = { currentTab = AppDestination.CUSTOMIZE }
                    )
                    AppDestination.THEMES -> ThemesScreen(viewModel = viewModel)
                    AppDestination.CUSTOMIZE -> CustomizeScreen(viewModel = viewModel)
                    AppDestination.PINBOARD -> PinboardScreen(
                        viewModel = viewModel,
                        onPasteToPlayground = { item ->
                            viewModel.pastePinboardItem(item)
                            currentTab = AppDestination.PLAY
                        }
                    )
                }
            }
        }

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                    AppDestination.entries.forEach { dest ->
                        val selected = dest == currentTab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = dest },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label
                                )
                            },
                            label = { Text(dest.label) },
                            modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                        )
                    }
                }
                screenContent(Modifier.weight(1f))
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                screenContent(Modifier.padding(innerPadding))
            }
        }
    }
}
