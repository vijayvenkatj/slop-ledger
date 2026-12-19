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

object PaperMotion {
    const val UNDER_PARALLAX = 0.28f

    const val UNDER_ALPHA = 0.82f

    const val PAGE_MS = 320

    const val TAB_OUT_MS = 90
    const val TAB_IN_MS = 210
    const val TAB_IN_DELAY_MS = 90

    val pageArrive: FiniteAnimationSpec<IntOffset> = tween(PAGE_MS, easing = FastOutSlowInEasing)

    val pageSeek: FiniteAnimationSpec<IntOffset> = tween(PAGE_MS, easing = LinearEasing)

    val pageFadeArrive: FiniteAnimationSpec<Float> = tween(PAGE_MS, easing = FastOutSlowInEasing)
    val pageFadeSeek: FiniteAnimationSpec<Float> = tween(PAGE_MS, easing = LinearEasing)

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

    val dialogEnter: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 480f,
        visibilityThreshold = 0.002f,
    )
    val dialogExit: FiniteAnimationSpec<Float> = tween(160, easing = FastOutLinearInEasing)

    val fabPress: FiniteAnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 900f)
    val fabRelease: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.42f, stiffness = 520f)

    val dotPop: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.42f,
        stiffness = 520f,
        visibilityThreshold = 0.01f,
    )
    val pressScale: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.6f, stiffness = 700f)

    val backProgressEase = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

    const val CHIP_PRESS_SCALE = 0.96f
    const val BUTTON_PRESS_SCALE = 0.985f
    const val PILL_PRESS_SCALE = 0.96f
    const val STEP_PRESS_SCALE = 0.96f

    const val COLOR_MS = 160

    const val SEGMENT_MS = 200
    const val SEGMENT_LABEL_MS = 140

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
