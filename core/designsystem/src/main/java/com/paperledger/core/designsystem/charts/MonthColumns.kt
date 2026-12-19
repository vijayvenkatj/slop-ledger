package com.paperledger.core.designsystem.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Type
import com.paperledger.core.money.Money
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

@Composable
fun MonthColumns(
    year: Int,
    monthTotals: List<Long>,
    monthCounts: List<Int>,
    elapsedMonths: Int,
    averagePaise: Long,
    totalPaise: Long,
    heaviestMonth: Int?,
    heaviestMonthPaise: Long,
    currentMonth: Int?,
    modifier: Modifier = Modifier,
    selectedMonth: Int? = null,
    onSelectMonth: (Int) -> Unit = {},
    onOpenMonth: ((Int) -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    periodKey: Any? = year,
) {
    val haptics = LocalHaptics.current
    val values = remember(monthTotals) { List(12) { monthTotals.getOrElse(it) { 0L } } }
    val counts = remember(monthCounts) { List(12) { monthCounts.getOrElse(it) { 0 } } }
    val grow = remember { Animatable(0f) }
    val morph = remember { Animatable(1f) }
    var fromValues by remember { mutableStateOf(values) }
    var toValues by remember { mutableStateOf(values) }
    var lastPeriod by remember { mutableStateOf(periodKey) }
    var started by remember { mutableStateOf(false) }
    val totalGrowMs = PaperMotion.CHART_GROW_MS + 11 * PaperMotion.CHART_STAGGER_MS
    LaunchedEffect(periodKey) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(totalGrowMs, easing = LinearEasing))
    }
    LaunchedEffect(periodKey, values) {
        if (!started || periodKey != lastPeriod) {
            started = true
            lastPeriod = periodKey
            fromValues = values
            toValues = values
            morph.snapTo(1f)
            return@LaunchedEffect
        }
        if (values == toValues) return@LaunchedEffect
        val t = morph.value.coerceIn(0f, 1f)
        val oldFrom = fromValues
        val oldTo = toValues
        fromValues = oldTo.indices.map { i ->
            (oldFrom[i] + (oldTo[i] - oldFrom[i]) * t).roundToLong()
        }
        toValues = values
        morph.snapTo(0f)
        morph.animateTo(1f, tween(PaperMotion.CHART_MORPH_MS, easing = FastOutSlowInEasing))
    }
    val elapsed = elapsedMonths.coerceIn(0, 12)
    val activeSelected = selectedMonth?.takeIf { it in 1..elapsed }
    val plotHeight = 112.dp
    val barWidth = 14.dp
    val headroom = 4.dp
    val minBar = 5.dp
    val labels = remember { (1..12).map { Dates.monthShort(it).first().toString() } }
    val footStyle = cappedChartStyle(Type.monoSmall.copy(color = Ledger.Muted))
    val currentFootStyle = cappedChartStyle(
        Type.monoSmall.copy(
            color = Ledger.Ink,
            fontWeight = FontWeight.SemiBold,
        ),
    )
    val futureFootStyle = cappedChartStyle(Type.monoSmall.copy(color = Ledger.Faint))
    val avgStyle = cappedChartStyle(Type.monoSmall.copy(color = Ledger.Muted))
    val avgText = "avg ${Money.formatRupees(averagePaise)}"
    val measurer = rememberTextMeasurer()
    val avgLayout = remember(avgText, avgStyle, measurer) { measurer.measure(avgText, avgStyle) }
    val density = LocalDensity.current
    val barRadiusPx = with(density) { (barWidth / 2).toPx() }
    val tickHeightPx = with(density) { 2.dp.toPx() }
    val headroomPx = with(density) { headroom.toPx() }
    val minBarPx = with(density) { minBar.toPx() }
    val avgGapPx = with(density) { 2.dp.toPx() }
    val avgPadPx = with(density) { 3.dp.toPx() }
    val currentTotal = currentMonth?.let { m -> values.getOrElse(m - 1) { 0L } } ?: 0L
    val summary = monthColumnsSummary(
        year = year,
        totalPaise = totalPaise,
        averagePaise = averagePaise,
        heaviestMonth = heaviestMonth,
        heaviestMonthPaise = heaviestMonthPaise,
        currentMonth = currentMonth,
        currentTotalPaise = currentTotal,
    )
    Column(modifier.fillMaxWidth()) {
        ChartWell {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val plotWidth = maxWidth
                val gestureModifier = Modifier.pointerInput(12, elapsed, activeSelected, haptics) {
                    detectTapGestures { pos ->
                        val colW = size.width / 12f
                        if (colW > 0f) {
                            val month = (pos.x / colW).toInt().coerceIn(0, 11) + 1
                            if (month <= elapsed) {
                                if (activeSelected == month) {
                                    if (onOpenMonth != null) {
                                        haptics.select()
                                        onOpenMonth(month)
                                    } else {
                                        haptics.tick()
                                    }
                                } else {
                                    haptics.tick()
                                    onSelectMonth(month)
                                }
                            }
                        }
                    }
                }
                val chartModifier = Modifier
                    .fillMaxWidth()
                    .then(gestureModifier)
                    .semantics {
                        chartStepper(
                            summary = summary,
                            unit = "month",
                            available = elapsed,
                            selected = activeSelected,
                            selectedDescription = activeSelected?.let { month ->
                                "${Dates.monthName(month)}, " +
                                    tooltipValueLabel(values.getOrElse(month - 1) { 0L }, counts.getOrElse(month - 1) { 0 })
                            },
                            onSelect = onSelectMonth,
                            openLabel = activeSelected?.let { "Open ${Dates.monthName(it)}" },
                            onOpen = onOpenMonth,
                        )
                    }
                Column(chartModifier) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(plotHeight),
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val baseY = h - 1.dp.toPx()
                            val growValue = grow.value.coerceIn(0f, 1f)
                            val m = morph.value.coerceIn(0f, 1f)
                            val from = fromValues
                            val to = toValues
                            val step = w / 12f
                            val bw = barWidth.toPx()
                            val usable = (h - headroomPx).coerceAtLeast(1f)

                            drawLine(
                                color = Ledger.LineStrong,
                                start = Offset(0f, h - 0.5f.dp.toPx()),
                                end = Offset(w, h - 0.5f.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )

                            val shown = FloatArray(12) { i ->
                                if (i < from.size && i < to.size) {
                                    from[i] + (to[i] - from[i]) * m
                                } else {
                                    to.getOrElse(i) { 0L }.toFloat()
                                }
                            }
                            var maxV = 0f
                            for (i in 0 until elapsed) {
                                if (shown[i] > maxV) maxV = shown[i]
                            }

                            if (elapsed > 0 && averagePaise > 0L && maxV > 0f) {
                                val avgFraction = (averagePaise.toFloat() / maxV).coerceIn(0f, 1f)
                                val lineY = baseY - avgFraction * usable
                                drawLine(
                                    color = Ledger.AvgLine.copy(alpha = Ledger.AvgLine.alpha * growValue),
                                    start = Offset(0f, lineY),
                                    end = Offset(w, lineY),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(3.dp.toPx(), 3.dp.toPx()),
                                        0f,
                                    ),
                                )
                                if (avgFraction <= 0.86f) {
                                    val top = (lineY - avgLayout.size.height - avgGapPx).coerceAtLeast(0f)
                                    val tagBottom = top + avgLayout.size.height + avgGapPx
                                    val rightTextLeft = (w - avgLayout.size.width - avgPadPx).coerceAtLeast(0f)
                                    val leftTextLeft = avgPadPx.coerceAtMost((w - avgLayout.size.width - avgPadPx).coerceAtLeast(0f))
                                    val chosenTextLeft = when {
                                        !monthTagCollides(
                                            shown, elapsed, maxV, minBarPx, usable, baseY, step, bw,
                                            rightTextLeft - avgPadPx,
                                            rightTextLeft + avgLayout.size.width + avgPadPx,
                                            tagBottom,
                                        ) -> rightTextLeft
                                        !monthTagCollides(
                                            shown, elapsed, maxV, minBarPx, usable, baseY, step, bw,
                                            leftTextLeft - avgPadPx,
                                            leftTextLeft + avgLayout.size.width + avgPadPx,
                                            tagBottom,
                                        ) -> leftTextLeft
                                        else -> null
                                    }
                                    if (chosenTextLeft != null) {
                                        val bgLeft = (chosenTextLeft - avgPadPx).coerceAtLeast(0f)
                                        drawRect(
                                            color = Ledger.Wash,
                                            topLeft = Offset(bgLeft, top),
                                            size = Size(avgLayout.size.width + avgPadPx * 2f, avgLayout.size.height.toFloat()),
                                        )
                                        drawText(
                                            textLayoutResult = avgLayout,
                                            topLeft = Offset(chosenTextLeft, top),
                                        )
                                    }
                                }
                            }

                            val totalMs = totalGrowMs.toFloat().coerceAtLeast(1f)
                            val growMs = PaperMotion.CHART_GROW_MS.toFloat()
                            val staggerMs = PaperMotion.CHART_STAGGER_MS.toFloat()
                            val elapsedMs = growValue * totalMs

                            for (i in 0 until 12) {
                                val monthNumber = i + 1
                                val isFuture = monthNumber > elapsed
                                val isCurrent = currentMonth == monthNumber
                                val v = shown[i]
                                val xCenter = step * (i + 0.5f)
                                val x = xCenter - bw / 2f
                                val local = ((elapsedMs - i * staggerMs) / growMs).coerceIn(0f, 1f)
                                val barEase = FastOutSlowInEasing.transform(local)
                                val selectionAlpha = if (activeSelected == null || activeSelected == monthNumber || isFuture) {
                                    1f
                                } else {
                                    0.28f
                                }
                                val color: Color
                                val drawn: Float
                                when {
                                    isFuture -> {
                                        color = Ledger.BarFuture
                                        drawn = tickHeightPx
                                    }
                                    isCurrent -> {
                                        color = Ledger.Clay
                                        drawn = if (v <= 0f) tickHeightPx else max(minBarPx, (v / maxV) * usable) * barEase
                                    }
                                    v <= 0f -> {
                                        color = Ledger.BarZero
                                        drawn = tickHeightPx
                                    }
                                    else -> {
                                        color = Ledger.Ink
                                        drawn = max(minBarPx, (v / maxV) * usable) * barEase
                                    }
                                }
                                if (drawn > 0.5f) {
                                    drawRoundRect(
                                        color = color.copy(alpha = color.alpha * selectionAlpha),
                                        topLeft = Offset(x, baseY - drawn),
                                        size = Size(bw, drawn),
                                        cornerRadius = CornerRadius(minOf(barRadiusPx, drawn / 2f)),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clearAndSetSemantics {},
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        labels.forEachIndexed { index, label ->
                            val monthNumber = index + 1
                            val style = when {
                                monthNumber == currentMonth -> currentFootStyle
                                monthNumber > elapsed -> futureFootStyle
                                else -> footStyle
                            }
                            Text(
                                text = label,
                                style = style,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                val hasSelection = activeSelected != null
                val value = activeSelected?.let { values.getOrElse(it - 1) { 0L } } ?: 0L
                val count = activeSelected?.let { counts.getOrElse(it - 1) { 0 } } ?: 0
                val maxMonth = values.take(elapsed).maxOrNull() ?: 0L
                val barHeight = if (hasSelection) barHeightDp(value, maxMonth, plotHeight, minBar) else plotHeight
                val anchorX = activeSelected?.let {
                    plotWidth * ((it - 0.5f) / 12f)
                } ?: 0.dp
                val anchorTop = if (hasSelection) plotHeight - barHeight else plotHeight
                ChartTooltip(
                    eyebrow = activeSelected?.let { "${Dates.monthShort(it).uppercase(Locale.US)} $year" },
                    value = if (activeSelected != null) tooltipValueLabel(value, count) else "",
                    visible = hasSelection,
                    anchorX = anchorX,
                    anchorTop = anchorTop,
                    boundsWidth = plotWidth,
                )
            }
        }
        if (activeSelected != null && onOpenMonth != null) {
            ChartFoot(
                helper = "Tap a month to inspect",
                openLabel = "Open ${Dates.monthName(activeSelected)} ›",
                onOpen = {
                    haptics.select()
                    onOpenMonth(activeSelected)
                },
                onClear = onClear?.let { clear ->
                    {
                        haptics.settle()
                        clear()
                    }
                },
            )
        } else {
            ChartFoot(helper = "Tap a month to inspect")
        }
    }
}

private fun monthTagCollides(
    shown: FloatArray,
    elapsed: Int,
    maxV: Float,
    minBarPx: Float,
    usable: Float,
    baseY: Float,
    step: Float,
    barWidthPx: Float,
    bgLeft: Float,
    bgRight: Float,
    tagBottom: Float,
): Boolean {
    if (maxV <= 0f) return false
    for (i in 0 until 12) {
        if (i >= elapsed || shown[i] <= 0f) continue
        val barHeight = max(minBarPx, (shown[i] / maxV) * usable)
        val barTop = baseY - barHeight
        val center = step * (i + 0.5f)
        if (center + barWidthPx / 2f >= bgLeft && center - barWidthPx / 2f <= bgRight && barTop < tagBottom) {
            return true
        }
    }
    return false
}

internal fun monthColumnsSummary(
    year: Int,
    totalPaise: Long,
    averagePaise: Long,
    heaviestMonth: Int?,
    heaviestMonthPaise: Long,
    currentMonth: Int?,
    currentTotalPaise: Long,
): String {
    val builder = StringBuilder()
    builder.append("Monthly spending for $year.")
    builder.append(" Total ${Money.formatRupees(totalPaise)}.")
    builder.append(" Average ${Money.formatRupees(averagePaise)} a month.")
    if (heaviestMonth != null && heaviestMonthPaise > 0L) {
        builder.append(" Heaviest month, ${Dates.monthName(heaviestMonth)}, ${Money.formatRupees(heaviestMonthPaise)}.")
    }
    if (currentMonth != null) {
        builder.append(" ${Dates.monthName(currentMonth)} so far, ${Money.formatRupees(currentTotalPaise)}.")
    }
    return builder.toString()
}
