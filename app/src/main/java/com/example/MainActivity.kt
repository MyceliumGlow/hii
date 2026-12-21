package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appcheck.configureAppCheck
import com.example.data.model.ThemeBrightnessMode
import com.example.ui.screens.KeyCraftApp
import com.example.ui.screens.KeyCraftViewModel
import com.example.ui.theme.KeyCraftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val viewModel: KeyCraftViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (settings.brightnessMode) {
                ThemeBrightnessMode.SYSTEM -> systemDark
                ThemeBrightnessMode.LIGHT -> false
                ThemeBrightnessMode.DARK, ThemeBrightnessMode.AMOLED -> true
            }
            val isAmoled = settings.brightnessMode == ThemeBrightnessMode.AMOLED

            KeyCraftTheme(
                darkTheme = isDark,
                dynamicColor = settings.useDynamicColor,
                amoledBlack = isAmoled
            ) {
                KeyCraftApp(viewModel = viewModel)
            }
        }
    }
}
