package com.paperledger.core.designsystem.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Type
import com.paperledger.core.money.Money
import kotlin.math.roundToInt

@Composable
fun SplitBar(
    committedPaise: Long,
    everydayPaise: Long,
    committedPercent: Int,
    modifier: Modifier = Modifier,
    everydayPercent: Int = 100 - committedPercent,
    committedCount: Int? = null,
    everydayCount: Int? = null,
    periodKey: Any? = null,
) {
    val grow = remember { Animatable(0f) }
    val morph = remember { Animatable(1f) }
    var fromCommitted by remember { mutableStateOf(committedPaise) }
    var fromEveryday by remember { mutableStateOf(everydayPaise) }
    var toCommitted by remember { mutableStateOf(committedPaise) }
    var toEveryday by remember { mutableStateOf(everydayPaise) }
    var lastPeriod by remember { mutableStateOf(periodKey) }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(periodKey) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(PaperMotion.BAR_EXPAND_MS, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(periodKey, committedPaise, everydayPaise) {
        val periodChanged = periodKey != lastPeriod
        if (!started || periodChanged) {
            started = true
            lastPeriod = periodKey
            fromCommitted = committedPaise
            fromEveryday = everydayPaise
            toCommitted = committedPaise
            toEveryday = everydayPaise
            morph.snapTo(1f)
            return@LaunchedEffect
        }
        if (committedPaise == toCommitted && everydayPaise == toEveryday) return@LaunchedEffect
        val t = morph.value.coerceIn(0f, 1f)
        fromCommitted = (fromCommitted + (toCommitted - fromCommitted) * t).roundToInt().toLong()
        fromEveryday = (fromEveryday + (toEveryday - fromEveryday) * t).roundToInt().toLong()
        toCommitted = committedPaise
        toEveryday = everydayPaise
        morph.snapTo(0f)
        morph.animateTo(1f, tween(PaperMotion.CHART_MORPH_MS, easing = FastOutSlowInEasing))
    }
    val committedClause = buildString {
        append("Autopay ${Money.formatRupees(committedPaise)}, $committedPercent percent")
        if (committedCount != null) append(", ${paymentCountLabel(committedCount)}")
        append(".")
    }
    val everydayClause = buildString {
        append("Everyday ${Money.formatRupees(everydayPaise)}, $everydayPercent percent")
        if (everydayCount != null) append(", ${paymentCountLabel(everydayCount)}")
        append(".")
    }
    val summary = "Committed and everyday spending. $committedClause $everydayClause"
    val labelStyle = Type.bodyStrong.copy(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = Ledger.Muted,
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = summary },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .graphicsLayer {
                    scaleX = grow.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                },
        ) {
            val w = size.width
            val h = size.height
            val m = morph.value.coerceIn(0f, 1f)
            val currentCommitted = (fromCommitted + (toCommitted - fromCommitted) * m).coerceAtLeast(0f)
            val currentEveryday = (fromEveryday + (toEveryday - fromEveryday) * m).coerceAtLeast(0f)
            val total = currentCommitted + currentEveryday
            if (total <= 0f || w <= 0f) return@Canvas
            val gap = 3.dp.toPx()
            val bothPositive = currentCommitted > 0f && currentEveryday > 0f
            val available = (w - if (bothPositive) gap else 0f).coerceAtLeast(0f)
            val widths = segmentWidths(floatArrayOf(currentCommitted, currentEveryday), available, 3.dp.toPx())
            var x = 0f
            val colors = listOf(Ledger.Ink, Ledger.Clay)
            for (i in 0..1) {
                val width = widths[i]
                if (width > 0f) {
                    drawRoundRect(
                        color = colors[i],
                        topLeft = Offset(x, 0f),
                        size = Size(width, h),
                        cornerRadius = CornerRadius(h / 2f),
                    )
                    x += width + if (bothPositive) gap else 0f
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            SplitLegendColumn(
                color = Ledger.Ink,
                label = "Autopay",
                valuePaise = committedPaise,
                percent = committedPercent,
                count = committedCount,
                labelStyle = labelStyle,
                modifier = Modifier.weight(1f),
            )
            SplitLegendColumn(
                color = Ledger.Clay,
                label = "Everyday",
                valuePaise = everydayPaise,
                percent = everydayPercent,
                count = everydayCount,
                labelStyle = labelStyle,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SplitLegendColumn(
    color: Color,
    label: String,
    valuePaise: Long,
    percent: Int,
    count: Int?,
    labelStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Box(
                Modifier
                    .size(8.dp)
                    .background(color, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
            Text(text = label, style = labelStyle, maxLines = 1)
        }
        Spacer(Modifier.height(3.dp))
        AutoShrinkText(
            text = Money.formatRupees(valuePaise),
            style = Type.amountDisplay.copy(color = Ledger.Ink),
            modifier = Modifier.fillMaxWidth(),
            minScale = 0.8f,
            color = Ledger.Ink,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (count != null) "$percent% · ${paymentCountLabel(count)}" else "$percent%",
            style = Type.caption,
            maxLines = 1,
        )
    }
}
