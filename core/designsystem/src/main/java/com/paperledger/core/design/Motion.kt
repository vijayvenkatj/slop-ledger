package com.paperledger.core.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One motion vocabulary for the whole app — calm, paper-like, and consistent across navigation,
 * sheets, dialogs, tabs and the FAB. Values follow the Material 3 "standard" motion scheme
 * (crisp decelerate for arrivals, spring settle for direct manipulation, linear only where a
 * transition is seeked by the finger so predictive back tracks 1:1).
 */
object PaperMotion {
    /** A pushed page slides the full width; the page underneath recedes by this fraction. */
    const val UNDER_PARALLAX = 0.28f

    /** …and settles to this opacity (reads as receding into the paper, never a dark scrim). */
    const val UNDER_ALPHA = 0.82f

    const val PAGE_MS = 320

    /** Tab switches are a fade-through: 90ms out, 210ms in after a 90ms beat. */
    const val TAB_OUT_MS = 90
    const val TAB_IN_MS = 210
    const val TAB_IN_DELAY_MS = 90

    /** Forward arrival (push) — decelerating, never seeked. */
    val pageArrive: FiniteAnimationSpec<IntOffset> = tween(PAGE_MS, easing = FastOutSlowInEasing)

    /**
     * Pop, and predictive-back seeking, share this exact linear spec for both pages so releasing
     * the back gesture continues the finger's motion without a jump.
     */
    val pageSeek: FiniteAnimationSpec<IntOffset> = tween(PAGE_MS, easing = LinearEasing)

    /** Opacity partners of the two page specs (alpha never springs/overshoots). */
    val pageFadeArrive: FiniteAnimationSpec<Float> = tween(PAGE_MS, easing = FastOutSlowInEasing)
    val pageFadeSeek: FiniteAnimationSpec<Float> = tween(PAGE_MS, easing = LinearEasing)

    /** Sheets: rise with a soft settle, leave quickly; dragged sheets settle back like paper. */
    val sheetEnter: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.9f,
        stiffness = 400f,
        visibilityThreshold = 0.002f,
    )
    val sheetSettle: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.82f,
        stiffness = 520f,
        visibilityThreshold = 0.002f,
    )
    val sheetExit: FiniteAnimationSpec<Float> = tween(220, easing = FastOutLinearInEasing)

    /** Dialog card: quick scale/rise in, short fade out. */
    val dialogEnter: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 480f,
        visibilityThreshold = 0.002f,
    )
    val dialogExit: FiniteAnimationSpec<Float> = tween(160, easing = FastOutLinearInEasing)

    /** FAB: firm press down, small springy release. */
    val fabPress: FiniteAnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 900f)
    val fabRelease: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.42f, stiffness = 520f)

    /** Active-tab dot pop and small control presses. */
    val dotPop: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.42f,
        stiffness = 520f,
        visibilityThreshold = 0.01f,
    )
    val pressScale: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.6f, stiffness = 700f)

    /** Predictive-back progress is eased before it drives translation (M3 guidance). */
    val backProgressEase = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

    /**
     * Press feedback: small controls (chips, pills, steppers) give 4% under the finger with the
     * shared press spring; big ink buttons barely move (1.5%) — weight, not bounce.
     */
    const val CHIP_PRESS_SCALE = 0.96f
    const val BUTTON_PRESS_SCALE = 0.985f
    const val PILL_PRESS_SCALE = 0.96f
    const val STEP_PRESS_SCALE = 0.96f

    /** Selection colours crossfade rather than snap (chips, segments, toggles, thumbs). */
    const val COLOR_MS = 160

    /** A segmented thumb glides between options (no overshoot); its label colour follows. */
    const val SEGMENT_MS = 200
    const val SEGMENT_LABEL_MS = 140

    /** A hero figure counts to its new value; pulse bars morph between shapes on data changes. */
    const val COUNT_MS = 400
    const val PULSE_MORPH_MS = 320

    const val CHART_GROW_MS = 600
    const val CHART_STAGGER_MS = 14
    const val CHART_MORPH_MS = 320
    const val DONUT_SWEEP_MS = 720
    const val DONUT_SEGMENT_DELAY_MS = 60
    const val BAR_EXPAND_MS = 560
    const val CHART_SELECT_MS = 180
    const val TOOLTIP_MS = 140
    const val SNACKBAR_MS = 240
    const val DIALOG_MS = 220
    const val MARK_MS = 280
}

/**
 * A one-time entrance for editorial content: fades in and rises a few dp into place when it first
 * appears. Both values are read inside the graphics layer, so the motion never recomposes the
 * content; Compose's motion scale (system "Remove animations") shortens it automatically.
 */
@Composable
fun Modifier.entrance(offsetY: Dp = 8.dp, durationMs: Int = 340, delayMs: Int = 0): Modifier {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        reveal.animateTo(1f, tween(durationMs, delayMillis = delayMs, easing = FastOutSlowInEasing))
    }
    return this.graphicsLayer {
        alpha = reveal.value
        translationY = (1f - reveal.value) * offsetY.toPx()
    }
}
