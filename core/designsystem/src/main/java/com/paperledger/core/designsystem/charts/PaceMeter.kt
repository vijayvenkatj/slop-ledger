package com.paperledger.core.designsystem.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.ChartMath
import com.paperledger.core.money.Money
import java.time.YearMonth

@Composable
fun PaceMeter(
    spentPaise: Long,
    budgetPaise: Long,
    modifier: Modifier = Modifier,
    tickFraction: Float? = null,
    periodKey: Any? = null,
    contentDescription: String? = null,
) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(periodKey, spentPaise, budgetPaise) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(PaperMotion.BAR_EXPAND_MS, easing = FastOutSlowInEasing))
    }
    val fillFraction = if (budgetPaise > 0L) {
        (spentPaise.toDouble() / budgetPaise.toDouble()).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }
    val over = budgetPaise > 0L && spentPaise > budgetPaise
    val meterHeight = if (tickFraction != null) 16.dp else 10.dp
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(meterHeight)
            .semantics {
                progressBarRangeInfo = if (budgetPaise > 0L) {
                    ProgressBarRangeInfo(
                        current = spentPaise.coerceIn(0L, budgetPaise).toFloat(),
                        range = 0f..budgetPaise.toFloat(),
                    )
                } else {
                    ProgressBarRangeInfo(0f, 0f..1f)
                }
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            },
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f) return@Canvas
        val trackHeight = 10.dp.toPx()
        val trackTop = (h - trackHeight) / 2f
        val radius = CornerRadius(trackHeight / 2f)
        drawRoundRect(
            color = Ledger.Track,
            topLeft = Offset(0f, trackTop),
            size = Size(w, trackHeight),
            cornerRadius = radius,
        )
        val progress = grow.value.coerceIn(0f, 1f)
        val fillWidth = w * fillFraction * progress
        if (fillWidth > 0.5f) {
            drawRoundRect(
                color = if (over) Ledger.Clay else Ledger.Ink,
                topLeft = Offset(0f, trackTop),
                size = Size(fillWidth.coerceAtMost(w), trackHeight),
                cornerRadius = radius,
            )
        }
        if (tickFraction != null) {
            val haloHalf = 2.5.dp.toPx()
            val barHalf = 1.dp.toPx()
            val tickCenter = (w * tickFraction.coerceIn(0f, 1f)).coerceIn(haloHalf, (w - haloHalf).coerceAtLeast(haloHalf))
            drawRoundRect(
                color = Ledger.Paper,
                topLeft = Offset(tickCenter - haloHalf, 0f),
                size = Size(haloHalf * 2f, h),
                cornerRadius = CornerRadius(haloHalf),
            )
            drawRoundRect(
                color = Ledger.InkSoft,
                topLeft = Offset(tickCenter - barHalf, 0f),
                size = Size(barHalf * 2f, h),
                cornerRadius = CornerRadius(barHalf),
            )
        }
    }
}

@Composable
fun PaceMeterCompact(
    spentPaise: Long,
    budgetPaise: Long,
    modifier: Modifier = Modifier,
    periodKey: Any? = null,
) {
    if (budgetPaise <= 0L) return
    val over = spentPaise > budgetPaise
    val percent = Math.round(spentPaise * 100.0 / budgetPaise).toInt()
    val leftLabel = if (!over) {
        "${Money.formatRupees(budgetPaise - spentPaise)} left of ${Money.formatRupees(budgetPaise)}"
    } else {
        "${Money.formatRupees(spentPaise - budgetPaise)} over"
    }
    val summary = if (!over) {
        "Monthly budget. ${Money.formatRupees(budgetPaise - spentPaise)} left of " +
            "${Money.formatRupees(budgetPaise)}, $percent percent used."
    } else {
        "Monthly budget. ${Money.formatRupees(spentPaise - budgetPaise)} over, $percent percent used."
    }
    val monoStyle = cappedChartStyle(Type.mono)
    Column(modifier = modifier.fillMaxWidth()) {
        PaceMeter(
            spentPaise = spentPaise,
            budgetPaise = budgetPaise,
            tickFraction = null,
            periodKey = periodKey,
            contentDescription = summary,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
        ) {
            Text(
                text = leftLabel,
                style = Type.metaStrong.copy(color = if (over) Ledger.ClayInk else Ledger.Ink),
                maxLines = 1,
            )
            Text(
                text = "$percent%",
                style = monoStyle,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun PaceMeterCard(
    spentPaise: Long,
    budgetPaise: Long,
    projectedTotalPaise: Long,
    elapsedDays: Int,
    dayCount: Int,
    year: Int,
    month: Int,
    isCurrentMonth: Boolean,
    modifier: Modifier = Modifier,
    periodKey: Any? = null,
    onEditBudget: (() -> Unit)? = null,
) {
    if (budgetPaise <= 0L) return
    val haptics = LocalHaptics.current
    val over = spentPaise > budgetPaise
    val percent = Math.round(spentPaise * 100.0 / budgetPaise).toInt()
    val majorLabel = if (!over) {
        "${Money.formatRupees(budgetPaise - spentPaise)} left"
    } else {
        "${Money.formatRupees(spentPaise - budgetPaise)} over"
    }
    val tickFraction = if (isCurrentMonth && elapsedDays > 0 && dayCount > 0) {
        ChartMath.paceFraction(elapsedDays, dayCount)
    } else {
        null
    }
    val showProjection = isCurrentMonth && elapsedDays > 0 && spentPaise > 0L && projectedTotalPaise > 0L
    val summary = buildString {
        append("Monthly budget. ")
        if (!over) {
            append("${Money.formatRupees(budgetPaise - spentPaise)} left of ${Money.formatRupees(budgetPaise)}, $percent percent used.")
        } else {
            append("${Money.formatRupees(spentPaise - budgetPaise)} over, $percent percent used of ${Money.formatRupees(budgetPaise)}.")
        }
        if (showProjection) {
            append(' ')
            append(projectionSummaryText(projectedTotalPaise, budgetPaise, year, month))
        }
        if (onEditBudget != null) {
            append(" Edit monthly budget.")
        }
    }
    val monoStyle = cappedChartStyle(Type.mono)
    val baseModifier = modifier
        .fillMaxWidth()
        .background(Ledger.Paper, Radius.card)
        .border(1.dp, Ledger.CardEdge, Radius.card)
    val cardModifier = if (onEditBudget != null) {
        baseModifier
            .tap(role = Role.Button) {
                haptics.select()
                onEditBudget()
            }
            .semantics { contentDescription = summary }
    } else {
        baseModifier
    }
    Column(
        modifier = cardModifier.padding(start = 18.dp, end = 18.dp, top = 15.dp, bottom = 15.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
        ) {
            Text(text = "MONTHLY BUDGET", style = Type.labelSmall, maxLines = 1)
            Text(text = Money.formatRupees(budgetPaise), style = monoStyle, maxLines = 1)
        }
        Spacer(Modifier.height(12.dp))
        PaceMeter(
            spentPaise = spentPaise,
            budgetPaise = budgetPaise,
            tickFraction = tickFraction,
            periodKey = periodKey,
            contentDescription = if (onEditBudget == null) summary else null,
        )
        Spacer(Modifier.height(11.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
        ) {
            Text(
                text = majorLabel,
                style = Type.delta.copy(color = if (over) Ledger.ClayInk else Ledger.Ink),
                maxLines = 1,
            )
            Text(text = "$percent% used", style = monoStyle, maxLines = 1)
        }
        if (showProjection) {
            Spacer(Modifier.height(7.dp))
            ProjectionCaption(
                projectedTotalPaise = projectedTotalPaise,
                budgetPaise = budgetPaise,
                year = year,
                month = month,
            )
        }
    }
}

@Composable
fun ProjectionCaption(
    projectedTotalPaise: Long,
    budgetPaise: Long,
    year: Int,
    month: Int,
    modifier: Modifier = Modifier,
) {
    if (projectedTotalPaise <= 0L) return
    val lastDay = YearMonth.of(year, month).lengthOfMonth()
    val monthName = Dates.monthName(month)
    val projected = Money.formatRupees(projectedTotalPaise)
    val style = Type.body.copy(fontSize = 13.sp, lineHeight = 19.sp, color = Ledger.Muted)
    val text = buildAnnotatedString {
        append("At this pace, about ")
        withStyle(SpanStyle(color = Ledger.Ink, fontWeight = FontWeight.SemiBold)) {
            append(projected)
        }
        append(" by $lastDay $monthName")
        if (budgetPaise > 0L) {
            append(" — ")
            when {
                projectedTotalPaise > budgetPaise -> {
                    withStyle(SpanStyle(color = Ledger.ClayInk, fontWeight = FontWeight.SemiBold)) {
                        append("${Money.formatRupees(projectedTotalPaise - budgetPaise)} over budget")
                    }
                }
                projectedTotalPaise < budgetPaise -> {
                    withStyle(SpanStyle(color = Ledger.Ink, fontWeight = FontWeight.SemiBold)) {
                        append("${Money.formatRupees(budgetPaise - projectedTotalPaise)} under budget")
                    }
                }
                else -> {
                    withStyle(SpanStyle(color = Ledger.Ink, fontWeight = FontWeight.SemiBold)) {
                        append("right on budget")
                    }
                }
            }
            append('.')
        } else {
            append('.')
        }
    }
    Text(text = text, style = style, modifier = modifier)
}

internal fun projectionSummaryText(
    projectedTotalPaise: Long,
    budgetPaise: Long,
    year: Int,
    month: Int,
): String {
    val lastDay = YearMonth.of(year, month).lengthOfMonth()
    val monthName = Dates.monthName(month)
    val builder = StringBuilder()
    builder.append("At this pace, about ${Money.formatRupees(projectedTotalPaise)} by $lastDay $monthName")
    if (budgetPaise > 0L) {
        builder.append(", ")
        builder.append(
            when {
                projectedTotalPaise > budgetPaise -> "${Money.formatRupees(projectedTotalPaise - budgetPaise)} over budget"
                projectedTotalPaise < budgetPaise -> "${Money.formatRupees(budgetPaise - projectedTotalPaise)} under budget"
                else -> "right on budget"
            },
        )
    }
    builder.append('.')
    return builder.toString()
}
