package com.paperledger.core.designsystem.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Type
import com.paperledger.core.money.Money
import kotlin.math.roundToLong

@Immutable
data class RibbonSlice(
    val label: String,
    val paise: Long,
    val percent: Int,
)

@Composable
fun ShareRibbon(
    slices: List<RibbonSlice>,
    year: Int,
    modifier: Modifier = Modifier,
    periodKey: Any? = year,
) {
    val labels = remember(slices) { slices.map { it.label } }
    val weights = remember(slices) { slices.map { it.paise } }
    val grow = remember { Animatable(0f) }
    val morph = remember { Animatable(1f) }
    var fromWeights by remember { mutableStateOf(weights) }
    var toWeights by remember { mutableStateOf(weights) }
    var lastPeriod by remember { mutableStateOf(periodKey) }
    var lastLabels by remember { mutableStateOf(labels) }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(periodKey) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(PaperMotion.BAR_EXPAND_MS, easing = FastOutSlowInEasing))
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
    val summary = if (slices.isEmpty()) {
        "Spending by category for $year."
    } else {
        "Spending by category for $year: " +
            slices.joinToString(", ") { "${it.label} ${it.percent}%" } + "."
    }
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
    Column(modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .graphicsLayer {
                    scaleX = grow.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .semantics { contentDescription = summary },
        ) {
            val w = size.width
            val h = size.height
            val n = slices.size
            if (n <= 0 || w <= 0f) return@Canvas
            val from = fromWeights
            val to = toWeights
            val m = morph.value.coerceIn(0f, 1f)
            val current = FloatArray(n) { i ->
                val start = from.getOrElse(i) { 0L }.toFloat()
                val end = to.getOrElse(i) { 0L }.toFloat()
                (start + (end - start) * m).coerceAtLeast(0f)
            }
            val gap = 3.dp.toPx()
            val available = (w - gap * (n - 1).coerceAtLeast(0)).coerceAtLeast(0f)
            val widths = segmentWidths(current, available, 6.dp.toPx())
            var x = 0f
            for (i in 0 until n) {
                val segmentWidth = widths[i]
                if (segmentWidth > 0f) {
                    drawRoundRect(
                        color = Ledger.series(i),
                        topLeft = Offset(x, 0f),
                        size = Size(segmentWidth, h),
                        cornerRadius = CornerRadius(h / 2f),
                    )
                }
                x += segmentWidth + gap
            }
        }
        Spacer(Modifier.height(16.dp))
        ChartLegendGrid(count = slices.size) { index ->
            val slice = slices[index]
            val color = Ledger.series(index)
            Column(modifier = Modifier.fillMaxWidth()) {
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
                    text = "${slice.percent}% of the year",
                    style = Type.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 15.dp),
                )
            }
        }
    }
}
