package com.paperledger.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.domain.MonthReport
import com.paperledger.core.money.Money
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.remember
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The month pulse: one hairline bar per day, today in terracotta, zero/future days as
 * 2dp ticks, dashed average line. Used small on Home and large on The Month.
 */
@Composable
fun MonthPulse(
    report: MonthReport,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    headLeft: String = "The month, day by day",
    headRight: @Composable () -> Unit = {},
    onClick: (() -> Unit)? = null,
    onDayClick: ((Int) -> Unit)? = null,
) {
    val haptics = LocalHaptics.current
    val plotHeight: Dp = if (large) 58.dp else 34.dp
    val barWidth: Dp = if (large) 5.dp else 4.dp
    // First appearance: bars breathe in from the baseline once (460ms small / 620ms large).
    // Afterwards, when the month's data changes (a payment saved or deleted), bar heights morph
    // from what is currently drawn to the new figures over 320ms instead of replaying the
    // entrance. Both values are read only in the draw phase, so neither animation recomposes.
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(if (large) 620 else 460, easing = FastOutSlowInEasing))
    }
    val morph = remember { Animatable(1f) }
    var fromTotals by remember { mutableStateOf(report.dailyTotals) }
    var toTotals by remember { mutableStateOf(report.dailyTotals) }
    LaunchedEffect(report.dailyTotals) {
        val next = report.dailyTotals
        if (next == toTotals) return@LaunchedEffect
        if (next.size != toTotals.size) {
            // Different month shape: snap quietly; the entrance animation owns first appearance.
            fromTotals = next
            toTotals = next
            morph.snapTo(1f)
            return@LaunchedEffect
        }
        // Begin from whatever is on screen right now (a second change mid-morph retargets cleanly).
        val t = morph.value.coerceIn(0f, 1f)
        fromTotals = toTotals.indices.map { i -> fromTotals[i] + ((toTotals[i] - fromTotals[i]) * t).roundToInt().toLong() }
        toTotals = next
        morph.snapTo(0f)
        morph.animateTo(1f, tween(PaperMotion.PULSE_MORPH_MS, easing = FastOutSlowInEasing))
    }
    val labels = MonthMath.pulseFootLabels(report.year, report.month)
    val labelDays = remember(report.year, report.month) { MonthMath.pulseFootDays(report.year, report.month) }

    val baseModifier = modifier.fillMaxWidth()
    val clickable = if (onClick != null) {
        baseModifier.tap(role = Role.Button) { haptics.select(); onClick() }
    } else baseModifier

    Column(clickable) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Label(headLeft)
            headRight()
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(plotHeight + 1.dp)
                .then(
                    if (onDayClick != null) {
                        Modifier.pointerInput(report, onDayClick) {
                            detectTapGestures { pos ->
                                // Nearest bar to the finger; only elapsed days respond.
                                val n = report.dayCount
                                val bw = barWidth.toPx()
                                val step = if (n > 1) (size.width - bw) / (n - 1) else 1f
                                val idx = ((pos.x - bw / 2f) / step).roundToInt().coerceIn(0, n - 1)
                                val day = idx + 1
                                if (day <= report.elapsedDays) {
                                    haptics.select()
                                    onDayClick(day)
                                }
                            }
                        }
                    } else Modifier
                )
                .semantics {
                    contentDescription = "Daily spending for ${report.month}/${report.year}, average " +
                        Money.formatRupees(report.avgPerElapsedDayPaise) + " a day"
                },
        ) {
            val w = size.width
            val h = plotHeight.toPx()
            val bw = barWidth.toPx()
            val n = report.dayCount
            val grow = reveal.value.coerceIn(0f, 1f)
            val usable = h - 2.dp.toPx()
            // What each bar shows right now: the morph between the previous figures and the
            // latest ones (draw-phase read only, so morphing never recomposes).
            val m = morph.value.coerceIn(0f, 1f)
            val shown = FloatArray(n) { i ->
                if (i < toTotals.size && i < fromTotals.size) {
                    fromTotals[i] + (toTotals[i] - fromTotals[i]) * m
                } else 0f
            }
            val maxV = max(1f, shown.maxOrNull() ?: 1f)
            val elapsed = report.elapsedDays.coerceIn(0, n)

            // Dashed average line (only when there is an elapsed period and spend).
            if (elapsed > 0 && report.totalPaise > 0) {
                val avgBottom = (report.avgPerElapsedDayPaise.toFloat() / 100f) / (maxV / 100f) * usable
                val y = (h - avgBottom).coerceIn(1.dp.toPx(), h - 1.dp.toPx())
                drawLine(
                    color = Ledger.AvgLine.copy(alpha = Ledger.AvgLine.alpha * grow),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()), 0f),
                )
            }

            // Bars, laid out like CSS space-between: first flush left, last flush right.
            val step = if (n > 1) (w - bw) / (n - 1) else 0f
            for (i in 0 until n) {
                val day = i + 1
                val v = shown[i]
                val x = i * step
                // report.isToday is false for completed months, so a past month never
                // paints its last day as "today".
                val isToday = report.isToday(day)
                val isFuture = report.isFutureDay(day)
                val color: Color
                val height: Float
                when {
                    isFuture -> {
                        color = Ledger.BarFuture
                        height = 2.dp.toPx()
                    }
                    v <= 0f -> {
                        color = if (isToday) Ledger.Accent.copy(alpha = 0.55f) else Ledger.BarZero
                        height = 2.dp.toPx()
                    }
                    isToday -> {
                        color = Ledger.Accent
                        height = max(3.dp.toPx(), v / maxV * usable)
                    }
                    else -> {
                        color = Ledger.Ink.copy(alpha = 0.8f)
                        height = max(3.dp.toPx(), v / maxV * usable)
                    }
                }
                // Value bars grow in; zero/future ticks are part of the baseline and stay put.
                val drawn = if (isFuture || v <= 0f) height else height * grow
                if (drawn > 0.5f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, h - drawn),
                        size = Size(bw, drawn),
                        cornerRadius = CornerRadius(if (drawn <= 3.dp.toPx()) 1.dp.toPx() else 1.5.dp.toPx()),
                    )
                }
            }
            // Baseline hairline under the bars.
            drawLine(Ledger.Line, Offset(0f, h), Offset(w, h), strokeWidth = 1.dp.toPx())
        }
        Spacer(Modifier.height(5.dp))
        // Each tick label sits under the centre of its own day's bar (the first and last
        // labels clamp to the edges), instead of being spread evenly across the width.
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                labels.forEach { label ->
                    Text(
                        text = label,
                        style = Type.tiny.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.2.sp,
                            lineHeight = 13.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Ledger.Muted,
                    )
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val bw = barWidth.toPx()
            val n = report.dayCount
            val step = if (n > 1) (width - bw) / (n - 1) else 0f
            val placeables = measurables.map { it.measure(Constraints()) }
            val height = placeables.maxOfOrNull { it.height } ?: 0
            val gap = 4.dp.toPx()
            // A label may slide at most this far from its bar before it is dropped instead of
            // colliding with the wide "31 Dec" (so 29 is skipped and every shown tick is honest).
            val maxShift = 10.dp.toPx()
            val xs = IntArray(placeables.size)
            val keep = BooleanArray(placeables.size) { true }
            for (i in placeables.indices) {
                val p = placeables[i]
                val day = labelDays.getOrElse(i) { 1 }
                val barCenter = (day - 1) * step + bw / 2f
                xs[i] = (barCenter - p.width / 2f).roundToInt().coerceIn(0, (width - p.width).coerceAtLeast(0))
            }
            // Right-to-left pass: if the next kept label would be overlapped, either nudge this
            // one a little left or drop it.
            for (i in placeables.size - 2 downTo 0) {
                var next = i + 1
                while (next < placeables.size && !keep[next]) next++
                if (next >= placeables.size) continue
                val limit = xs[next] - placeables[i].width - gap
                if (xs[i] > limit) {
                    if (xs[i] - limit <= maxShift) xs[i] = limit.roundToInt().coerceAtLeast(0) else keep[i] = false
                }
            }
            layout(width, height) {
                // Absolute placement, matching the Canvas bars (which are also laid out left-to-right).
                placeables.forEachIndexed { i, p -> if (keep[i]) p.place(xs[i], 0) }
            }
        }
    }
}
