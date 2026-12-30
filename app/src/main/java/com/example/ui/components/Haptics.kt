package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Light, tactile navigation feedback respecting Android system touch-feedback settings.
 */
fun View.ptaskNavTick() {
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        HapticFeedbackConstants.CLOCK_TICK
    } else {
        HapticFeedbackConstants.KEYBOARD_TAP
    }
    performHapticFeedback(code)
}

/**
 * Crisp tap confirmation when opening sheets, overlays, or primary navigation actions.
 */
fun View.ptaskActionTap() {
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        HapticFeedbackConstants.CONTEXT_CLICK
    } else {
        HapticFeedbackConstants.KEYBOARD_TAP
    }
    performHapticFeedback(code)
}
