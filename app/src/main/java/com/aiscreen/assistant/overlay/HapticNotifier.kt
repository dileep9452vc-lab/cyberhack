package com.aiscreen.assistant.overlay

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object HapticNotifier {
    fun pulse(context: Context, isUncertain: Boolean = false) {
        runCatching {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (!vibrator.hasVibrator()) return@runCatching
            val duration = if (isUncertain) 55L else 32L
            val amplitude = if (isUncertain) 90 else 150
            vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude))
        }
    }
}