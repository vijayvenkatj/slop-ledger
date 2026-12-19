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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Type
import com.paperledger.core.money.Money
import java.time.LocalDate
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

import java.time.format.TextStyle as JavaTextStyle

@Composable
fun DailyColumns(
    year: Int,
    month: Int,
    dailyTotals: List<Long>,
    dailyCounts: List<Int>,
    elapsedDays: Int,
    averagePaise: Long,
    totalPaise: Long,
    heaviestDay: Int?,
    heaviestPaise: Long,
    todayDay: Int?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    selectedDay: Int? = null,
    onSelectDay: (Int) -> Unit = {},
    onOpenDay: ((Int) -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    periodKey: Any? = year * 12 + month,
) {
    val haptics = LocalHaptics.current
    val dayCount = dailyTotals.size
    val cols = dayCount.coerceAtLeast(1)
    val values = remember(dailyTotals, dayCount) { List(dayCount) { dailyTotals.getOrElse(it) { 0L } } }
    val grow = remember { Animatable(0f) }
    val morph = remember { Animatable(1f) }
    var fromValues by remember { mutableStateOf(values) }
    var toValues by remember { mutableStateOf(values) }
    var lastPeriod by remember { mutableStateOf(periodKey) }
    var started by remember { mutableStateOf(false) }
    val totalGrowMs = PaperMotion.CHART_GROW_MS + ((dayCount - 1).coerceAtLeast(0) * PaperMotion.CHART_STAGGER_MS)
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
        if (values.size != toValues.size) {
            fromValues = values
            toValues = values
            morph.snapTo(1f)
            return@LaunchedEffect
        }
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
    val activeSelected = selectedDay?.takeIf { it in 1..elapsedDays && it <= dayCount }
    val plotHeight: Dp = if (compact) 56.dp else 104.dp
    val barWidth: Dp = if (compact) 5.dp else 6.dp
    val headroom = 4.dp
    val minBar = 4.dp
    val labelDays = remember(dayCount) { listOf(1, 8, 15, 22, 29).filter { it <= dayCount } }
    val footStyle = cappedChartStyle(Type.monoSmall.copy(color = Ledger.Muted))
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
    val todayTotal = todayDay?.let { day -> dailyTotals.getOrElse(day - 1) { 0L } } ?: 0L
    val summary = dailyColumnsSummary(
        year = year,
        month = month,
        totalPaise = totalPaise,
        averagePaise = averagePaise,
        heaviestDay = heaviestDay,
        heaviestPaise = heaviestPaise,
        todayDay = todayDay,
        todayTotalPaise = todayTotal,
        compact = compact,
    )
    Column(modifier.fillMaxWidth()) {
        ChartWell(
            padding = PaddingValues(
                start = 12.dp,
                top = if (compact) 10.dp else 12.dp,
                end = 12.dp,
                bottom = 8.dp,
            ),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val plotWidth = maxWidth
                val gestureModifier = if (!compact && dayCount > 0) {
                    Modifier.pointerInput(dayCount, elapsedDays, activeSelected, haptics) {
                        detectTapGestures { pos ->
                            val colW = size.width / dayCount.toFloat()
                            if (colW > 0f) {
                                val idx = (pos.x / colW).toInt().coerceIn(0, dayCount - 1)
                                val day = idx + 1
                                if (day <= elapsedDays) {
                                    if (activeSelected == day) {
                                        if (onOpenDay != null) {
                                            haptics.select()
                                            onOpenDay(day)
                                        } else {
                                            haptics.tick()
                                        }
                                    } else {
                                        haptics.tick()
                                        onSelectDay(day)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
                val plotModifier = Modifier
                    .fillMaxWidth()
                    .then(gestureModifier)
                    .semantics {
                        if (compact) {
                            contentDescription = summary
                        } else {
                            chartStepper(
                                summary = summary,
                                unit = "day",
                                available = elapsedDays.coerceAtMost(dayCount),
                                selected = activeSelected,
                                selectedDescription = activeSelected?.let { day ->
                                    "$day ${Dates.monthName(month)}, " +
                                        tooltipValueLabel(dailyTotals.getOrElse(day - 1) { 0L }, dailyCounts.getOrElse(day - 1) { 0 })
                                },
                                onSelect = onSelectDay,
                                openLabel = activeSelected?.let { "Open day $it" },
                                onOpen = onOpenDay,
                            )
                        }
                    }
                Column(plotModifier) {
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
                            val elapsed = elapsedDays.coerceIn(0, dayCount)
                            val step = w / cols.toFloat()
                            val bw = barWidth.toPx()

                            drawLine(
                                color = Ledger.LineStrong,
                                start = Offset(0f, h - 0.5f.dp.toPx()),
                                end = Offset(w, h - 0.5f.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )

                            val shown = FloatArray(dayCount) { i ->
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
                            val usable = (h - headroomPx).coerceAtLeast(1f)

                            if (elapsed > 0 && averagePaise > 0L && maxV > 0f) {
                                val avgFraction = (averagePaise.toFloat() / maxV).coerceIn(0f, 1f)
                                val lineY = baseY - avgFraction * (h - headroomPx).coerceAtLeast(1f)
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
                                    val bgLeft = (w - avgLayout.size.width - avgPadPx * 2f).coerceAtLeast(0f)
                                    drawRect(
                                        color = Ledger.Wash,
                                        topLeft = Offset(bgLeft, top),
                                        size = Size(avgLayout.size.width + avgPadPx * 2f, avgLayout.size.height.toFloat()),
                                    )
                                    drawText(
                                        textLayoutResult = avgLayout,
                                        topLeft = Offset((w - avgLayout.size.width - avgPadPx).coerceAtLeast(0f), top),
                                    )
                                }
                            }

                            val totalMs = totalGrowMs.toFloat().coerceAtLeast(1f)
                            val growMs = PaperMotion.CHART_GROW_MS.toFloat()
                            val staggerMs = PaperMotion.CHART_STAGGER_MS.toFloat()
                            val elapsedMs = growValue * totalMs
                            val growAlpha = growValue.coerceIn(0f, 1f)

                            for (i in 0 until dayCount) {
                                val day = i + 1
                                val isFuture = day > elapsed
                                val isToday = todayDay == day
                                val v = shown[i]
                                val xCenter = step * (i + 0.5f)
                                val x = xCenter - bw / 2f
                                val local = ((elapsedMs - i * staggerMs) / growMs).coerceIn(0f, 1f)
                                val barEase = FastOutSlowInEasing.transform(local)
                                val selectionAlpha = if (compact || activeSelected == null || activeSelected == day || isFuture) {
                                    1f
                                } else {
                                    0.28f
                                }
                                val color: Color
                                val fullHeight: Float
                                val scaled: Float
                                when {
                                    isFuture -> {
                                        color = Ledger.BarFuture
                                        fullHeight = tickHeightPx
                                        scaled = fullHeight
                                    }
                                    isToday -> {
                                        color = Ledger.Clay
                                        if (v <= 0f) {
                                            fullHeight = tickHeightPx
                                            scaled = fullHeight
                                        } else {
                                            fullHeight = max(minBarPx, (v / maxV) * usable)
                                            scaled = fullHeight * barEase
                                        }
                                    }
                                    v <= 0f -> {
                                        color = Ledger.BarZero
                                        fullHeight = tickHeightPx
                                        scaled = fullHeight
                                    }
                                    else -> {
                                        color = Ledger.Ink
                                        fullHeight = max(minBarPx, (v / maxV) * usable)
                                        scaled = fullHeight * barEase
                                    }
                                }
                                val drawn = if (isFuture || v <= 0f) fullHeight else scaled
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
                    Layout(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clearAndSetSemantics {},
                        content = {
                            labelDays.forEach { day ->
                                Text(
                                    text = day.toString(),
                                    style = footStyle,
                                    maxLines = 1,
                                )
                            }
                        },
                    ) { measurables, constraints ->
                        val width = constraints.maxWidth
                        val placeables = measurables.map { it.measure(Constraints()) }
                        val height = placeables.maxOfOrNull { it.height } ?: 0
                        layout(width, height) {
                            placeables.forEachIndexed { i, p ->
                                val day = labelDays[i]
                                val center = (day - 0.5f) / cols.toFloat() * width
                                val x = (center - p.width / 2f).roundToInt()
                                    .coerceIn(0, (width - p.width).coerceAtLeast(0))
                                p.place(x, 0)
                            }
                        }
                    }
                }
                if (!compact) {
                    val hasSelection = activeSelected != null
                    val value = activeSelected?.let { dailyTotals.getOrElse(it - 1) { 0L } } ?: 0L
                    val maxLong = dailyTotals.take(elapsedDays.coerceAtMost(dayCount)).maxOrNull() ?: 0L
                    val barHeight = if (hasSelection) barHeightDp(value, maxLong, plotHeight) else plotHeight
                    val anchorX = activeSelected?.let {
                        plotWidth * ((it - 0.5f) / cols.toFloat())
                    } ?: 0.dp
                    val anchorTop = if (hasSelection) plotHeight - barHeight else plotHeight
                    ChartTooltip(
                        eyebrow = activeSelected?.let { dayTooltipEyebrow(year, month, it) },
                        value = if (activeSelected != null) {
                            tooltipValueLabel(value, dailyCounts.getOrElse(activeSelected - 1) { 0 })
                        } else {
                            ""
                        },
                        visible = hasSelection,
                        anchorX = anchorX,
                        anchorTop = anchorTop,
                        boundsWidth = plotWidth,
                    )
                }
            }
        }
        if (!compact) {
            if (activeSelected != null && onOpenDay != null) {
                ChartFoot(
                    helper = "Tap a day to inspect",
                    openLabel = "Open $activeSelected ${Dates.monthShort(month)} ›",
                    onOpen = {
                        haptics.select()
                        onOpenDay(activeSelected)
                    },
                    onClear = onClear?.let { clear ->
                        {
                            haptics.settle()
                            clear()
                        }
                    },
                )
            } else {
                ChartFoot(helper = "Tap a day to inspect")
            }
        }
    }
}

internal fun dayTooltipEyebrow(year: Int, month: Int, day: Int): String {
    val date = LocalDate.of(year, month, day)
    val weekday = date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.US).uppercase(Locale.US)
    val monthShort = Dates.monthShort(month).uppercase(Locale.US)
    return "$weekday · $day $monthShort"
}

internal fun barHeightDp(valuePaise: Long, maxPaise: Long, plotHeight: Dp, minBar: Dp = 4.dp): Dp {
    if (valuePaise <= 0L || maxPaise <= 0L) return 2.dp
    val usable = (plotHeight - 4.dp).coerceAtLeast(0.dp)
    val fraction = (valuePaise.toDouble() / maxPaise.toDouble()).toFloat().coerceIn(0f, 1f)
    return maxOf(minBar, usable * fraction)
}

internal fun dailyColumnsSummary(
    year: Int,
    month: Int,
    totalPaise: Long,
    averagePaise: Long,
    heaviestDay: Int?,
    heaviestPaise: Long,
    todayDay: Int?,
    todayTotalPaise: Long,
    compact: Boolean,
    suffix: String = "",
): String {
    val monthName = Dates.monthName(month)
    val builder = StringBuilder()
    builder.append("Daily spending for $monthName $year.")
    builder.append(" Total ${Money.formatRupees(totalPaise)}.")
    builder.append(" Average ${Money.formatRupees(averagePaise)} a day.")
    if (heaviestDay != null && heaviestPaise > 0L) {
        builder.append(" Heaviest day $heaviestDay $monthName, ${Money.formatRupees(heaviestPaise)}.")
    }
    if (todayDay != null) {
        if (compact) {
            builder.append(" Today, ${Money.formatRupees(todayTotalPaise)}.")
        } else {
            builder.append(" Today, $todayDay $monthName, ${Money.formatRupees(todayTotalPaise)}.")
        }
    }
    if (compact) {
        builder.append(" Double-tap to open The Month.")
    }
    if (suffix.isNotEmpty()) {
        builder.append(' ').append(suffix)
    }
    return builder.toString()
}
