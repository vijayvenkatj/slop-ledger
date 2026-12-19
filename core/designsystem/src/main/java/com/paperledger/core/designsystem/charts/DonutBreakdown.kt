package com.paperledger.core.designsystem.charts

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.money.Money
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sqrt

@Immutable
data class DonutSlice(
    val label: String,
    val paise: Long,
    val count: Int,
    val percent: Int,
    val budgetPaise: Long? = null,
)

@Composable
fun DonutBreakdown(
    slices: List<DonutSlice>,
    year: Int,
    month: Int,
    modifier: Modifier = Modifier,
    periodKey: Any? = year * 12 + month,
    onOpenCategory: ((Int) -> Unit)? = null,
    onEditBudget: ((Int) -> Unit)? = null,
) {
    val haptics = LocalHaptics.current
    val totalPaise = remember(slices) { slices.sumOf { it.paise } }
    val totalCount = remember(slices) { slices.sumOf { it.count } }
    val labels = remember(slices) { slices.map { it.label } }
    val weights = remember(slices) { slices.map { it.paise } }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var lastPeriod by remember { mutableStateOf(periodKey) }
    var lastLabels by remember { mutableStateOf(labels) }
    val sweep = remember { Animatable(0f) }
    val morph = remember { Animatable(1f) }
    var fromWeights by remember { mutableStateOf(weights) }
    var toWeights by remember { mutableStateOf(weights) }
    var started by remember { mutableStateOf(false) }
    var lastSweepPeriod by remember { mutableStateOf(periodKey) }
    var lastSweepLabels by remember { mutableStateOf(labels) }
    LaunchedEffect(periodKey, labels) {
        val periodChanged = periodKey != lastSweepPeriod
        val labelsChanged = labels != lastSweepLabels
        if (periodChanged || labelsChanged) {
            lastSweepPeriod = periodKey
            lastSweepLabels = labels
            selectedIndex = null
        }
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween(PaperMotion.DONUT_SWEEP_MS, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(periodKey, labels, weights) {
        val periodChanged = periodKey != lastPeriod
        val labelsChanged = labels != lastLabels
        if (!started || periodChanged || labelsChanged) {
            started = true
            lastPeriod = periodKey
            lastLabels = labels
            fromWeights = weights
            toWeights = weights
            morph.snapTo(1f)
            return@LaunchedEffect
        }
        if (weights == toWeights) return@LaunchedEffect
        if (weights.size != toWeights.size) {
            fromWeights = weights
            toWeights = weights
            morph.snapTo(1f)
            return@LaunchedEffect
        }
        val t = morph.value.coerceIn(0f, 1f)
        val oldFrom = fromWeights
        val oldTo = toWeights
        fromWeights = oldTo.indices.map { i ->
            (oldFrom[i] + (oldTo[i] - oldFrom[i]) * t).roundToLong()
        }
        toWeights = weights
        morph.snapTo(0f)
        morph.animateTo(1f, tween(PaperMotion.CHART_MORPH_MS, easing = FastOutSlowInEasing))
    }
    val selectionAlphas = slices.indices.map { index ->
        animateFloatAsState(
            targetValue = if (selectedIndex == null || selectedIndex == index) 1f else 0.32f,
            animationSpec = tween(PaperMotion.CHART_SELECT_MS, easing = FastOutSlowInEasing),
            label = "donutSegmentAlpha$index",
        )
    }
    val summary = "Spending by category, ${Dates.monthName(month)} $year, total " +
        "${Money.formatRupees(totalPaise)} across ${paymentCountLabel(totalCount)}."
    val selectedSlice = selectedIndex?.let { slices.getOrNull(it) }
    val centreValueStyle = cappedChartStyle(
        Type.statValue.copy(
            fontSize = 17.sp,
            lineHeight = 21.sp,
            letterSpacing = (-0.02).em,
            color = Ledger.Ink,
        ),
        maxScale = 1.2f,
    )
    val centreNameStyle = cappedChartStyle(
        Type.bodyStrong.copy(
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = Ledger.Ink,
        ),
        maxScale = 1.2f,
    )
    val centreMetaStyle = cappedChartStyle(
        Type.caption.copy(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = Ledger.Muted,
        ),
        maxScale = 1.2f,
    )
    val legendNameStyle = Type.bodyStrong.copy(
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.005).em,
        color = Ledger.Ink,
    )
    val legendAmountStyle = Type.bodyStrong.copy(
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.01).em,
        color = Ledger.Ink,
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(152.dp)
                .semantics { contentDescription = summary },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(slices, selectedIndex) {
                        detectTapGestures { pos ->
                            val centre = Offset(size.width / 2f, size.height / 2f)
                            val dx = pos.x - centre.x
                            val dy = pos.y - centre.y
                            val distance = sqrt(dx * dx + dy * dy)
                            val inner = 44.dp.toPx()
                            val outer = 76.dp.toPx()
                            if (distance < inner) {
                                if (selectedIndex != null) {
                                    haptics.settle()
                                    selectedIndex = null
                                }
                                return@detectTapGestures
                            }
                            if (distance > outer || slices.isEmpty()) return@detectTapGestures
                            val total = slices.sumOf { it.paise }
                            if (total <= 0L) return@detectTapGestures
                            val degrees = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI + 90.0 + 360.0) % 360.0)
                            var cursor = 0.0
                            var hit = -1
                            for (i in slices.indices) {
                                val span = slices[i].paise.toDouble() / total.toDouble() * 360.0
                                if (degrees >= cursor && degrees < cursor + span) {
                                    hit = i
                                    break
                                }
                                cursor += span
                            }
                            if (hit >= 0) {
                                if (selectedIndex == hit) {
                                    haptics.settle()
                                    selectedIndex = null
                                } else {
                                    haptics.tick()
                                    selectedIndex = hit
                                }
                            }
                        }
                    },
            ) {
                val centre = Offset(size.width / 2f, size.height / 2f)
                val radius = 60.dp.toPx()
                val strokeWidth = 16.dp.toPx()
                val arcTopLeft = Offset(centre.x - radius, centre.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                drawArc(
                    color = Ledger.Track,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                )
                val from = fromWeights
                val to = toWeights
                val m = morph.value.coerceIn(0f, 1f)
                val n = minOf(slices.size, from.size, to.size)
                val current = DoubleArray(n) { i ->
                    from[i].toDouble() + (to[i].toDouble() - from[i].toDouble()) * m
                }
                val total = current.sum()
                if (n > 0 && total > 0.0) {
                    val revealSweep = sweep.value.coerceIn(0f, 1f) * 360f
                    var cursor = 0f
                    for (i in 0 until n) {
                        val share = (current[i] / total).toFloat().coerceAtLeast(0f)
                        val nominalSweep = share * 360f
                        val gapDegrees = if (n <= 1) {
                            0f
                        } else {
                            val arcLength = nominalSweep * (PI.toFloat() / 180f) * radius
                            val gapLength = min(3.dp.toPx(), 0.25f * arcLength)
                            gapLength / radius * (180f / PI.toFloat())
                        }
                        val relativeStart = cursor + gapDegrees / 2f
                        val drawSweep = (nominalSweep - gapDegrees).coerceAtLeast(0f)
                        val revealLeft = revealSweep - relativeStart
                        if (revealLeft > 0f && drawSweep > 0f) {
                            val sweepClamped = min(drawSweep, revealLeft)
                            drawArc(
                                color = Ledger.series(i).copy(alpha = selectionAlphas.getOrNull(i)?.value ?: 1f),
                                startAngle = -90f + relativeStart,
                                sweepAngle = sweepClamped,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                            )
                        }
                        cursor += nominalSweep
                    }
                }
            }
            Column(
                modifier = Modifier
                    .widthIn(max = 104.dp)
                    .semantics {
                        if (selectedSlice != null) {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = "${selectedSlice.label}, ${selectedSlice.percent} percent"
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Crossfade(
                    targetState = selectedSlice,
                    animationSpec = tween(PaperMotion.CHART_SELECT_MS, easing = FastOutSlowInEasing),
                    label = "donutCentre",
                ) { slice ->
                    if (slice == null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AutoShrinkText(
                                text = Money.formatRupees(totalPaise),
                                style = centreValueStyle,
                                minScale = 0.72f,
                                color = Ledger.Ink,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 104.dp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = paymentCountLabel(totalCount),
                                style = centreMetaStyle,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = slice.label,
                                style = centreNameStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 104.dp),
                            )
                            Spacer(Modifier.height(1.dp))
                            AutoShrinkText(
                                text = "${slice.percent}%",
                                style = centreValueStyle,
                                minScale = 0.72f,
                                color = Ledger.Ink,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 104.dp),
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                text = "${Money.formatRupees(slice.paise)} · ${paymentCountLabel(slice.count)}",
                                style = centreMetaStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 104.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        ChartLegendGrid(count = slices.size) { index ->
            val slice = slices[index]
            val color = Ledger.series(index)
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .tap(role = Role.Button) {
                            haptics.select()
                            onOpenCategory?.invoke(index)
                        }
                        .semantics {
                            contentDescription = "${slice.label}, ${slice.percent} percent, " +
                                "${Money.formatRupees(slice.paise)}, ${paymentCountLabel(slice.count)}, " +
                                "open in Activity"
                        },
                    verticalArrangement = Arrangement.Center,
                ) {
                    Column(modifier = Modifier.clearAndSetSemantics {}) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .background(color, CircleShape),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = slice.label,
                                style = legendNameStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(6.dp))
                            AutoShrinkText(
                                text = Money.formatRupees(slice.paise),
                                style = legendAmountStyle,
                                modifier = Modifier.widthIn(max = 112.dp),
                                minScale = 0.8f,
                                color = Ledger.Ink,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.End,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${slice.percent}% · ${paymentCountLabel(slice.count)}",
                            style = Type.caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 15.dp),
                        )
                    }
                }
                val budget = slice.budgetPaise
                if (budget != null) {
                    val over = slice.paise > budget
                    val caption = if (over) {
                        "${Money.formatRupees(slice.paise - budget)} over budget"
                    } else {
                        "Within budget"
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .tap(role = Role.Button) {
                                haptics.select()
                                onEditBudget?.invoke(index)
                            }
                            .semantics { contentDescription = "Edit ${slice.label} budget" },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = caption,
                            style = Type.caption.copy(
                                color = if (over) Ledger.ClayInk else Ledger.Muted,
                                fontWeight = if (over) FontWeight.Medium else FontWeight.Normal,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(start = 15.dp)
                                .clearAndSetSemantics {},
                        )
                    }
                }
            }
        }
    }
}
