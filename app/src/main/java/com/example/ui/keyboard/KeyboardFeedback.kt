package com.example.ui.keyboard

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.model.KeyboardSettings

class KeyboardFeedback(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun performKeyFeedback(settings: KeyboardSettings, isSpecial: Boolean = false) {
        if (settings.hapticEnabled) {
            val ms = (settings.hapticDurationMs.toLong() + if (isSpecial) 4L else 0L).coerceIn(5L, 60L)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(ms)
                }
            } catch (_: Exception) {
                // Ignore vibration failures on devices without haptic actuator
            }
        }

        if (settings.soundEnabled) {
            val effect = if (isSpecial) {
                AudioManager.FX_KEYPRESS_SPACEBAR
            } else {
                AudioManager.FX_KEYPRESS_STANDARD
            }
            try {
                audioManager?.playSoundEffect(effect, settings.soundVolume.coerceIn(0.05f, 1f))
            } catch (_: Exception) {
                // Ignore audio feedback failures
            }
        }
    }
}
