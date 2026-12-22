package com.example.ui.util

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Tactile haptic helper using Android's built-in View haptic constants (zero extra permissions).
 */
object OkudumHaptics {

    /**
     * Subtle mechanical tick triggered whenever the 3D roller snaps to a new tracker item.
     */
    fun wheelTick(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            HapticFeedbackConstants.TEXT_HANDLE_MOVE
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    /**
     * Stronger distinct haptic pulse when landing on the '+' Add New Tracker slot.
     */
    fun plusSlotPulse(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    /**
     * Crisp tactile feedback at the moment the pill button finishes morphing into the date circle.
     */
    fun morphToCircleComplete(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_END
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }

    /**
     * Distinct, crisp confirmation feedback the instant the date circle locks into the calendar grid.
     */
    fun calendarArrivalLock(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        view.performHapticFeedback(constant)
    }

    /**
     * Light tactile press feedback for interactive controls.
     */
    fun softTap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
}
