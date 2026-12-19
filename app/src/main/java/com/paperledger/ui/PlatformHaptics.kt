package com.paperledger.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.paperledger.core.haptics.Haptics
import com.paperledger.core.haptics.HapticsController

/**
 * Pixel-first haptics: Compose's [LocalHapticFeedback] routes to `View.performHapticFeedback`,
 * which plays the Pixel linear-motor-tuned constants (KEYBOARD_TAP, SEGMENT_TICK,
 * SEGMENT_FREQUENT_TICK, CONFIRM, REJECT, GESTURE_THRESHOLD_ACTIVATE, GESTURE_END, LONG_PRESS,
 * TEXT_HANDLE_MOVE …) and falls back gracefully on older releases. The platform itself honours
 * the user's system touch-feedback setting; we only check the in-app toggle.
 */
@Composable
fun rememberPlatformHaptics(controller: HapticsController): Haptics {
    val platform = LocalHapticFeedback.current
    return remember(platform, controller) {
        object : Haptics {
            private fun play(type: HapticFeedbackType) {
                if (!controller.userEnabled) return
                try {
                    platform.performHapticFeedback(type)
                } catch (_: Throwable) {
                    // Haptics must never break an interaction.
                }
            }

            override fun tick() = play(HapticFeedbackType.VirtualKey)
            override fun key() = play(HapticFeedbackType.KeyboardTap)
            override fun select() = play(HapticFeedbackType.SegmentTick)
            override fun step() = play(HapticFeedbackType.SegmentFrequentTick)
            override fun confirm() = play(HapticFeedbackType.Confirm)
            override fun reject() = play(HapticFeedbackType.Reject)
            override fun toggle(on: Boolean) =
                play(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)

            override fun threshold() = play(HapticFeedbackType.GestureThresholdActivate)
            override fun handle() = play(HapticFeedbackType.TextHandleMove)
            override fun settle() = play(HapticFeedbackType.GestureEnd)
            override fun longPress() = play(HapticFeedbackType.LongPress)
        }
    }
}
