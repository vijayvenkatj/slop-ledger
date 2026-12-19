package com.paperledger.ui

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.paperledger.core.haptics.Haptics
import com.paperledger.core.haptics.HapticsController

@Composable
fun rememberPlatformHaptics(controller: HapticsController): Haptics {
    val context = LocalContext.current.applicationContext
    val fallback = LocalHapticFeedback.current
    return remember(context, fallback, controller) {
        val rich = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RichHaptics.create(context) else null
        LedgerHaptics(controller, fallback, rich)
    }
}

private class LedgerHaptics(
    private val controller: HapticsController,
    private val fallback: HapticFeedback,
    private val rich: RichHaptics?,
) : Haptics {

    private fun play(effect: HapticEffect, type: HapticFeedbackType) {
        if (!controller.userEnabled) return
        try {
            if (rich?.play(effect) != true) fallback.performHapticFeedback(type)
        } catch (_: Throwable) {
        }
    }

    override fun tick() = play(HapticEffect.Tick, HapticFeedbackType.VirtualKey)
    override fun key() = play(HapticEffect.Key, HapticFeedbackType.KeyboardTap)
    override fun select() = play(HapticEffect.Select, HapticFeedbackType.SegmentTick)
    override fun step() = play(HapticEffect.Step, HapticFeedbackType.SegmentFrequentTick)
    override fun confirm() = play(HapticEffect.Confirm, HapticFeedbackType.Confirm)
    override fun reject() = play(HapticEffect.Reject, HapticFeedbackType.Reject)
    override fun toggle(on: Boolean) = if (on) {
        play(HapticEffect.ToggleOn, HapticFeedbackType.ToggleOn)
    } else {
        play(HapticEffect.ToggleOff, HapticFeedbackType.ToggleOff)
    }

    override fun threshold() = play(HapticEffect.Threshold, HapticFeedbackType.GestureThresholdActivate)
    override fun handle() = play(HapticEffect.Handle, HapticFeedbackType.TextHandleMove)
    override fun settle() = play(HapticEffect.Settle, HapticFeedbackType.GestureEnd)
    override fun longPress() = play(HapticEffect.LongPress, HapticFeedbackType.LongPress)
}

private enum class HapticEffect(vararg val steps: Step) {
    Tick(Step(Composition.PRIMITIVE_TICK, 0.45f)),
    Key(Step(Composition.PRIMITIVE_CLICK, 0.5f)),
    Select(Step(Composition.PRIMITIVE_CLICK, 0.65f)),
    Step(Step(Composition.PRIMITIVE_LOW_TICK, 0.8f)),
    Confirm(Step(Composition.PRIMITIVE_CLICK, 0.85f), Step(Composition.PRIMITIVE_TICK, 0.6f, 70)),
    Reject(Step(Composition.PRIMITIVE_CLICK, 0.9f), Step(Composition.PRIMITIVE_CLICK, 0.9f, 90)),
    ToggleOn(Step(Composition.PRIMITIVE_QUICK_RISE, 0.45f), Step(Composition.PRIMITIVE_CLICK, 0.7f)),
    ToggleOff(Step(Composition.PRIMITIVE_QUICK_FALL, 0.5f)),
    Threshold(Step(Composition.PRIMITIVE_CLICK, 1f)),
    Handle(Step(Composition.PRIMITIVE_TICK, 0.3f)),
    Settle(Step(Composition.PRIMITIVE_QUICK_FALL, 0.35f)),
    LongPress(Step(Composition.PRIMITIVE_THUD, 0.5f)),
}

private class Step(val primitive: Int, val scale: Float, val delayMs: Int = 0)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class RichHaptics(private val vibrator: Vibrator) {
    private val attributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
    private val effects: Map<HapticEffect, VibrationEffect> = HapticEffect.entries
        .filter { effect -> vibrator.areAllPrimitivesSupported(*effect.steps.map { it.primitive }.toIntArray()) }
        .associateWith { effect ->
            VibrationEffect.startComposition()
                .apply { effect.steps.forEach { addPrimitive(it.primitive, it.scale, it.delayMs) } }
                .compose()
        }

    fun play(effect: HapticEffect): Boolean {
        val composed = effects[effect] ?: return false
        vibrator.vibrate(composed, attributes)
        return true
    }

    companion object {
        fun create(context: Context): RichHaptics? {
            val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return null
            if (!vibrator.hasVibrator()) return null
            return RichHaptics(vibrator).takeIf { it.effects.isNotEmpty() }
        }
    }
}
