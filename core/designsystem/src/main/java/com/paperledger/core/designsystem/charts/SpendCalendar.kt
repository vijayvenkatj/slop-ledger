package com.paperledger.core.designsystem.charts

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.ChartMath
import com.paperledger.core.money.Money
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private val CalendarL1 = Color(0xFFF4E3D6)
private val CalendarL2 = Color(0xFFEBC8B2)
private val CalendarLevelColors = listOf(Ledger.Track, CalendarL1, CalendarL2, Ledger.CalendarWarm, Ledger.Clay)
private val CalendarCellShape = RoundedCornerShape(10.dp)
private val CalendarWeekdayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
fun SpendCalendar(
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
    selectedDay: Int? = null,
    onSelectDay: (Int) -> Unit = {},
    onOpenDay: ((Int) -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    periodKey: Any? = year * 12 + month,
) {
    val haptics = LocalHaptics.current
    val dayCount = YearMonth.of(year, month).lengthOfMonth()
    val grid = remember(periodKey, year, month) { ChartMath.monthGridCells(year, month) }
    val rows = remember(grid) { grid.chunked(7) }
    val activeSelected = selectedDay?.takeIf { it in 1..elapsedDays && it <= dayCount }
    val maxDay = remember(dailyTotals, elapsedDays, dayCount) {
        dailyTotals.take(elapsedDays.coerceAtMost(dayCount)).maxOrNull() ?: 0L
    }
    val leading = remember(grid) { ChartMath.monthGridLeadingBlanks(YearMonth.of(year, month)) }
    val monthName = Dates.monthName(month)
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
        compact = false,
        suffix = "Calendar view.",
    )
    val weekdayStyle = cappedChartStyle(
        Type.monoSmall.copy(
            fontSize = 9.sp,
            lineHeight = 11.sp,
            letterSpacing = 0.06.em,
            color = Ledger.Muted,
        ),
    )
    val dayNumberStyle = cappedChartStyle(
        Type.metaStrong.copy(
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.01).em,
        ),
        maxScale = 1.2f,
    )
    val legendStyle = cappedChartStyle(
        Type.monoSmall.copy(
            fontSize = 9.sp,
            lineHeight = 11.sp,
            letterSpacing = 0.04.em,
            color = Ledger.Muted,
        ),
    )
    Column(modifier.fillMaxWidth()) {
        ChartWell {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val contentWidth = maxWidth
                val cellGap = 4.dp
                val cellWidth = ((contentWidth - cellGap * 6) / 7).coerceAtLeast(1.dp)
                val headerHeight = 16.dp
                val rowHeight = 48.dp
                val visualInset = 4.dp
                val dayColumn = Column(
                    Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentDescription = summary
                            if (activeSelected != null && onOpenDay != null) {
                                customActions = listOf(
                                    CustomAccessibilityAction("Open day $activeSelected") {
                                        onOpenDay(activeSelected)
                                        true
                                    },
                                )
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(headerHeight),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(cellGap),
                    ) {
                        CalendarWeekdayLabels.forEach { label ->
                            Text(
                                text = label,
                                style = weekdayStyle,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier
                                    .weight(1f)
                                    .clearAndSetSemantics {},
                            )
                        }
                    }
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(cellGap),
                        ) {
                            for (column in 0 until 7) {
                                val day = row.getOrNull(column)
                                if (day == null) {
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .height(rowHeight)
                                            .clearAndSetSemantics {},
                                    )
                                } else if (day > elapsedDays) {
                                    CalendarFutureCell(
                                        day = day,
                                        monthName = monthName,
                                        dayStyle = dayNumberStyle,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(rowHeight),
                                    )
                                } else {
                                    val value = dailyTotals.getOrElse(day - 1) { 0L }
                                    val count = dailyCounts.getOrElse(day - 1) { 0 }
                                    val isSelected = activeSelected == day
                                    CalendarDayCell(
                                        day = day,
                                        value = value,
                                        count = count,
                                        level = ChartMath.calendarLevel(value, maxDay),
                                        isToday = todayDay == day,
                                        isSelected = isSelected,
                                        dimmed = activeSelected != null && !isSelected,
                                        dayStyle = dayNumberStyle,
                                        monthName = monthName,
                                        month = month,
                                        year = year,
                                        onClick = {
                                            if (isSelected) {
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
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(rowHeight),
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clearAndSetSemantics {},
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp),
                    ) {
                        Text(text = "Less", style = legendStyle, maxLines = 1)
                        CalendarLevelColors.forEach { color ->
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .background(color, RoundedCornerShape(3.dp)),
                            )
                        }
                        Text(text = "More", style = legendStyle, maxLines = 1)
                    }
                }
                val hasSelection = activeSelected != null
                val anchorX: androidx.compose.ui.unit.Dp
                val anchorTop: androidx.compose.ui.unit.Dp
                val tooltipValue: String
                if (activeSelected != null) {
                    val gridIndex = leading + activeSelected - 1
                    val row = gridIndex / 7
                    val column = gridIndex % 7
                    anchorX = (cellWidth + cellGap) * column.toFloat() + cellWidth / 2
                    anchorTop = headerHeight + rowHeight * row.toFloat() + visualInset
                    val value = dailyTotals.getOrElse(activeSelected - 1) { 0L }
                    val count = dailyCounts.getOrElse(activeSelected - 1) { 0 }
                    tooltipValue = tooltipValueLabel(value, count)
                } else {
                    anchorX = 0.dp
                    anchorTop = 0.dp
                    tooltipValue = ""
                }
                ChartTooltip(
                    eyebrow = activeSelected?.let { dayTooltipEyebrow(year, month, it) },
                    value = tooltipValue,
                    visible = hasSelection,
                    anchorX = anchorX,
                    anchorTop = anchorTop,
                    boundsWidth = contentWidth,
                )
            }
        }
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

@Composable
private fun CalendarDayCell(
    day: Int,
    value: Long,
    count: Int,
    level: Int,
    isToday: Boolean,
    isSelected: Boolean,
    dimmed: Boolean,
    dayStyle: androidx.compose.ui.text.TextStyle,
    monthName: String,
    month: Int,
    year: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fill = CalendarLevelColors[level.coerceIn(0, CalendarLevelColors.lastIndex)]
    val textColor = if (level == 4) Ledger.Paper else Ledger.Ink
    val description = if (value > 0L) {
        "$day $monthName, ${Money.formatRupees(value)}, ${paymentCountLabel(count)}"
    } else {
        "$day $monthName, no spending"
    }
    val weekday = LocalDate.of(year, month, day)
        .dayOfWeek
        .getDisplayName(JavaTextStyle.FULL, Locale.US)
    val alpha = animateFloatAsState(
        targetValue = if (dimmed) 0.4f else 1f,
        animationSpec = tween(PaperMotion.CHART_SELECT_MS, easing = FastOutSlowInEasing),
        label = "calendarCellAlpha",
    )
    Box(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha.value }
            .then(
                Modifier
                    .tap(role = Role.Button, onClick = onClick)
                    .semantics {
                        contentDescription = "$weekday, $description"
                        selected = isSelected
                    },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(fill, CalendarCellShape)
                .drawBehind {
                    if (isToday) {
                        val inset = if (isSelected) 1.5.dp.toPx() else 1.dp.toPx()
                        val stroke = if (isSelected) 3.dp.toPx() else 2.dp.toPx()
                        drawRoundRect(
                            color = Ledger.Ink,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2f, size.height - inset * 2f),
                            cornerRadius = CornerRadius(10.dp.toPx() - inset),
                            style = Stroke(stroke),
                        )
                    } else if (isSelected) {
                        val expand = 2.dp.toPx()
                        drawRoundRect(
                            color = Ledger.Ink,
                            topLeft = Offset(-expand, -expand),
                            size = Size(size.width + expand * 2f, size.height + expand * 2f),
                            cornerRadius = CornerRadius(12.dp.toPx()),
                            style = Stroke(2.dp.toPx()),
                        )
                    }
                },
        ) {
            Text(
                text = day.toString(),
                style = dayStyle,
                color = textColor,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 5.dp, top = 4.dp)
                    .clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun CalendarFutureCell(
    day: Int,
    monthName: String,
    dayStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clearAndSetSemantics {
                contentDescription = "$day $monthName, not yet"
                disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .drawBehind {
                    drawRoundRect(
                        color = Ledger.LineStrong,
                        topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                        size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                        cornerRadius = CornerRadius(10.dp.toPx()),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()), 0f),
                        ),
                    )
                },
        ) {
            Text(
                text = day.toString(),
                style = dayStyle.copy(fontWeight = FontWeight.Medium),
                color = Ledger.Faint,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 5.dp, top = 4.dp),
            )
        }
    }
}
