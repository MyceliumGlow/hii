package com.example.ime

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager

object KeyboardSystemBridge {

    fun isKeyboardEnabled(ctx: Context): Boolean {
        val manager = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            ?: return false
        return manager.enabledInputMethodList.any { info ->
            info.packageName == ctx.packageName
        }
    }

    fun isKeyboardActive(ctx: Context): Boolean {
        val current = Settings.Secure.getString(
            ctx.contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD
        ).orEmpty()
        return current.startsWith(ctx.packageName)
    }

    fun launchKeyboardSettings(ctx: Context) {
        val settingsIntent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { ctx.startActivity(settingsIntent) }
    }

    fun openPicker(ctx: Context) {
        val manager = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        manager?.showInputMethodPicker()
    }
}
