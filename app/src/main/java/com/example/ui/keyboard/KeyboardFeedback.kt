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

    fun performKeyFeedback(settings: KeyboardSettings, isSpecial: Boolean = false, includeHaptic: Boolean = true) {
        if (includeHaptic && settings.hapticEnabled) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val effectId = if (isSpecial) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
                    vibrator?.vibrate(VibrationEffect.createPredefined(effectId))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val ms = (settings.hapticDurationMs.toLong() + if (isSpecial) 3L else 0L).coerceIn(4L, 40L)
                    vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    val ms = (settings.hapticDurationMs.toLong() + if (isSpecial) 3L else 0L).coerceIn(4L, 40L)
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
