package com.paperledger.core.haptics

/**
 * The in-app haptic switch. Owned by the container and kept in sync with the settings toggle
 * (set synchronously by the ViewModel so the very next tap already honours it).
 */
class HapticsController {
    @Volatile
    var userEnabled: Boolean = true
}

/**
 * Semantic haptics vocabulary for the whole app — callers never choose durations or amplitudes.
 *
 * The implementation (see `rememberPlatformHaptics` in the UI layer) routes every call through
 * the platform's View haptic feedback, so a Pixel plays its tuned HapticFeedbackConstants
 * (CONFIRM, REJECT, SEGMENT_TICK, TOGGLE_ON/OFF, GESTURE_THRESHOLD_ACTIVATE …), the system
 * "Touch feedback" setting is honoured automatically, and no VIBRATE permission is needed.
 */
interface Haptics {
    /**
     * Ultra-light tap: scrim taps, backspace deleting a digit, a quiet acknowledgement.
     * Maps to `VIRTUAL_KEY`.
     */
    fun tick()

    /**
     * Keypad digit: a crisp, keyboard-like click tuned for rapid typing. Maps to `KEYBOARD_TAP`.
     */
    fun key()

    /** Category chip, tab, row, link. Maps to `SEGMENT_TICK`. */
    fun select()

    /**
     * Stepper arrows and repeated ± detents (renewal day, hour, minute, month, year).
     * Maps to `SEGMENT_FREQUENT_TICK`.
     */
    fun step()

    /** Save payment, mark paid, edit saved: the action committed. Maps to `CONFIRM`. */
    fun confirm()

    /** Invalid input, or confirming a destructive action. Maps to `REJECT`. */
    fun reject()

    /** A switch flipped: distinct soft ticks for on and off. Maps to `TOGGLE_ON` / `TOGGLE_OFF`. */
    fun toggle(on: Boolean)

    /** A sheet or back gesture crossed its dismiss threshold. Maps to `GESTURE_THRESHOLD_ACTIVATE`. */
    fun threshold()

    /** A finger caught a drag handle. Maps to `TEXT_HANDLE_MOVE` — the subtlest tick Pixel plays. */
    fun handle()

    /**
     * A drag or back gesture finished committing and the sheet falls away.
     * Maps to `GESTURE_END` on Android 14+ (Pixel's tuned release thunk).
     */
    fun settle()

    /** A hold gesture completed: long-press. Maps to `LONG_PRESS`. */
    fun longPress()
}
