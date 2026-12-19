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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.money.Money

@Composable
fun AllocationBar(
    incomePaise: Long,
    spentPaise: Long,
    keptPaise: Long,
    modifier: Modifier = Modifier,
    periodKey: Any? = null,
    summarize: Boolean = true,
) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(periodKey, incomePaise, spentPaise, keptPaise) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(PaperMotion.BAR_EXPAND_MS, easing = FastOutSlowInEasing))
    }
    val negative = keptPaise < 0L
    val keptPercent = if (incomePaise > 0L && keptPaise >= 0L) {
        Math.round(keptPaise * 100.0 / incomePaise).toInt()
    } else {
        0
    }
    val spentPercent = if (incomePaise > 0L) {
        if (!negative) 100 - keptPercent else Math.round(spentPaise * 100.0 / incomePaise).toInt()
    } else {
        0
    }
    val hundred = Money.formatRupees(10_000L)
    val summary = buildString {
        append("Money in and out. Received ${Money.formatRupees(incomePaise)}. ")
        append("Spent ${Money.formatRupees(spentPaise)}. ")
        if (negative) {
            append("Kept −${Money.formatRupees(-keptPaise)}.")
        } else {
            append("Kept ${Money.formatRupees(keptPaise)}, $keptPercent percent of income.")
        }
    }
    val captionStyle = Type.meta.copy(lineHeight = 18.sp)
    val rootModifier = if (summarize) {
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = summary }
    } else {
        modifier.fillMaxWidth()
    }
    Column(modifier = rootModifier) {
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
            if (incomePaise <= 0L || w <= 0f) return@Canvas
            if (keptPaise < 0L) {
                drawRoundRect(
                    color = Ledger.Clay,
                    topLeft = Offset(0f, 0f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(h / 2f),
                )
                return@Canvas
            }
            val keptValue = keptPaise.toFloat().coerceAtLeast(0f)
            val spentValue = spentPaise.toFloat().coerceAtLeast(0f)
            val total = keptValue + spentValue
            if (total <= 0f) return@Canvas
            val gap = 3.dp.toPx()
            val bothPositive = keptValue > 0f && spentValue > 0f
            val available = (w - if (bothPositive) gap else 0f).coerceAtLeast(0f)
            val widths = segmentWidths(floatArrayOf(keptValue, spentValue), available, 3.dp.toPx())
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
        Spacer(Modifier.height(8.dp))
        if (!negative) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(Ledger.Ink, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = "Kept $keptPercent%", style = Type.caption, maxLines = 1)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Spent $spentPercent%", style = Type.caption, maxLines = 1)
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(Ledger.Clay, CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Of every $hundred that came in, ${Money.formatRupees(keptPercent * 100L)} stayed.",
                style = captionStyle,
            )
        } else {
            Text(
                text = "Spending ran ${Money.formatRupees(-keptPaise)} past income this year.",
                style = captionStyle.copy(color = Ledger.ClayInk, fontWeight = FontWeight.Medium),
            )
        }
    }
}

@Composable
fun TargetMeter(
    savingsTargetPaise: Long,
    keptPaise: Long,
    modifier: Modifier = Modifier,
    periodKey: Any? = null,
) {
    if (savingsTargetPaise <= 0L) return
    val grow = remember { Animatable(0f) }
    LaunchedEffect(periodKey, keptPaise, savingsTargetPaise) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(PaperMotion.BAR_EXPAND_MS, easing = FastOutSlowInEasing))
    }
    val negative = keptPaise < 0L
    val percent = if (!negative) Math.round(keptPaise * 100.0 / savingsTargetPaise).toInt() else 0
    val targetText = Money.formatRupees(savingsTargetPaise)
    val fillFraction = if (!negative) {
        (keptPaise.toDouble() / savingsTargetPaise.toDouble()).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }
    val meterText = buildString {
        append("Savings target $targetText, $percent percent. ")
        if (negative) {
            append("No savings counted toward your $targetText target yet.")
        } else {
            append("Kept ${Money.formatRupees(keptPaise)} of your $targetText target so far.")
        }
    }
    val captionStyle = Type.meta.copy(lineHeight = 18.sp)
    val labelText = buildAnnotatedString {
        withStyle(SpanStyle(color = Ledger.Ink, fontWeight = FontWeight.SemiBold)) {
            append("Savings target")
        }
        append(" · ")
        append(targetText)
    }
    val captionText = buildAnnotatedString {
        if (negative) {
            withStyle(SpanStyle(color = Ledger.ClayInk, fontWeight = FontWeight.Medium)) {
                append("No savings counted toward your $targetText target yet.")
            }
        } else {
            append("Kept ")
            withStyle(SpanStyle(color = Ledger.Ink, fontWeight = FontWeight.Medium)) {
                append(Money.formatRupees(keptPaise))
            }
            append(" of your ")
            append(targetText)
            append(" target so far.")
        }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
        ) {
            Text(text = labelText, style = Type.meta, maxLines = 1)
            Text(
                text = "$percent%",
                style = cappedChartStyle(Type.mono.copy(color = Ledger.Ink)),
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(Ledger.Track, Radius.pill)
                .semantics {
                    contentDescription = meterText
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = keptPaise.coerceIn(0L, savingsTargetPaise).toFloat(),
                        range = 0f..savingsTargetPaise.toFloat(),
                    )
                },
        ) {
            if (fillFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fillFraction)
                        .height(8.dp)
                        .background(Ledger.Ink, Radius.pill)
                        .graphicsLayer {
                            scaleX = grow.value.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = captionText,
            style = if (negative) captionStyle.copy(color = Ledger.ClayInk) else captionStyle,
        )
    }
}

@Composable
fun MoneyInOutCard(
    incomePaise: Long,
    spentPaise: Long,
    keptPaise: Long,
    modifier: Modifier = Modifier,
    savingsTargetPaise: Long = 0L,
    periodKey: Any? = null,
) {
    if (incomePaise <= 0L) return
    val negative = keptPaise < 0L
    val keptPct = if (incomePaise > 0L && keptPaise >= 0L) {
        Math.round(keptPaise * 100.0 / incomePaise).toInt()
    } else {
        null
    }
    val keptDisplay = if (negative) "−${Money.formatRupees(-keptPaise)}" else Money.formatRupees(keptPaise)
    val targetPct = if (savingsTargetPaise > 0L && !negative) {
        Math.round(keptPaise * 100.0 / savingsTargetPaise).toInt()
    } else {
        0
    }
    val summary = buildString {
        append("Money in and out. Received ${Money.formatRupees(incomePaise)}. ")
        append("Spent ${Money.formatRupees(spentPaise)}. ")
        if (negative) {
            append("Kept $keptDisplay.")
        } else {
            append("Kept ${Money.formatRupees(keptPaise)}, ${keptPct ?: 0} percent of income.")
        }
        if (savingsTargetPaise > 0L) {
            append(" Savings target ${Money.formatRupees(savingsTargetPaise)}, $targetPct percent.")
        }
    }
    ChartCard(
        title = "Money in and out",
        modifier = modifier,
        trailing = {
            if (negative) {
                Text(
                    text = "Over income",
                    style = Type.metaStrong.copy(
                        color = Ledger.ClayInk,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                )
            } else {
                Text(
                    text = "${keptPct ?: 0}% kept",
                    style = cappedChartStyle(Type.mono.copy(color = Ledger.Ink)),
                    maxLines = 1,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = summary },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                MoneyInOutStatColumn(
                    label = "RECEIVED",
                    value = Money.formatRupees(incomePaise),
                    color = Ledger.Ink,
                    modifier = Modifier.weight(1f),
                )
                MoneyInOutStatColumn(
                    label = "SPENT",
                    value = Money.formatRupees(spentPaise),
                    color = Ledger.Ink,
                    modifier = Modifier.weight(1f),
                )
                MoneyInOutStatColumn(
                    label = "KEPT",
                    value = keptDisplay,
                    color = if (negative) Ledger.ClayInk else Ledger.Ink,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
            AllocationBar(
                incomePaise = incomePaise,
                spentPaise = spentPaise,
                keptPaise = keptPaise,
                periodKey = periodKey,
                summarize = false,
            )
            if (savingsTargetPaise > 0L) {
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Ledger.Line),
                )
                Spacer(Modifier.height(12.dp))
                TargetMeter(
                    savingsTargetPaise = savingsTargetPaise,
                    keptPaise = keptPaise,
                    periodKey = periodKey,
                )
            }
        }
    }
}

@Composable
private fun MoneyInOutStatColumn(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(text = label, style = Type.labelSmall, maxLines = 1)
        Spacer(Modifier.height(5.dp))
        AutoShrinkText(
            text = value,
            style = Type.amountDisplay.copy(color = color),
            modifier = Modifier.fillMaxWidth(),
            minScale = 0.8f,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
