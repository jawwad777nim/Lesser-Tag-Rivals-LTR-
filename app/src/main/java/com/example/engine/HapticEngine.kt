package com.example.engine

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class HapticEngine(context: Context) {
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Throwable) {
        null
    }

    var enabled: Boolean = true

    fun recoilPulse() {
        vibrateOneShot(32L, 190)
    }

    fun hitConfirm(isCrit: Boolean) {
        if (!enabled || vibrator?.hasVibrator() != true) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = if (isCrit) longArrayOf(0, 28, 30, 55) else longArrayOf(0, 24, 24, 24)
                val amps = if (isCrit) intArrayOf(0, 220, 0, 255) else intArrayOf(0, 170, 0, 200)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(45L)
            }
        } catch (_: Throwable) {
        }
    }

    fun damageImpact() {
        vibrateOneShot(180L, 255)
    }

    fun reloadClick() {
        vibrateOneShot(18L, 110)
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        if (!enabled || vibrator?.hasVibrator() != true) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }
}
