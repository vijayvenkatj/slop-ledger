package com.paperledger.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale
import kotlin.math.min

fun Modifier.dottedUnderline(color: Color = Ledger.LineStrong): Modifier = drawWithContent {
    drawContent()
    val y = size.height - 0.5.dp.toPx().coerceAtLeast(0f)
    drawLine(
        color = color,
        start = androidx.compose.ui.geometry.Offset(0f, y),
        end = androidx.compose.ui.geometry.Offset(size.width, y),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 2.2.dp.toPx()), 0f),
    )
}

@Composable
fun WhenPickerSheet(
    initialMillis: Long,
    maxDate: LocalDate,
    showTime: Boolean,
    kicker: String,
    onDismiss: () -> Unit,
    onPicked: (Long) -> Unit,
    minDate: LocalDate? = null,
) {
    val haptics = LocalHaptics.current
    val nowMillis = remember { System.currentTimeMillis() }
    val todayRef = minDate ?: maxDate
    val initialDate = Dates.dateOfMillis(initialMillis).let { d ->
        when {
            d.isAfter(maxDate) -> maxDate
            minDate != null && d.isBefore(minDate) -> minDate
            else -> d
        }
    }
    val initialTime = Dates.timeOfMillis(initialMillis)
    var selectedDate by remember { mutableStateOf(initialDate) }
    var hour by remember { mutableStateOf(initialTime.hour) }
    var minute by remember { mutableStateOf(initialTime.minute) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(selectedDate)) }

    fun pickedDateLabel(date: LocalDate): String = when {
        date == todayRef -> "Today, ${Dates.formatDayMonth(date)}"
        minDate == null && date == todayRef.minusDays(1) -> "Yesterday, ${Dates.formatDayMonth(date)}"
        else -> {
            val year = if (date.year != todayRef.year) " ${date.year}" else ""
            "${Dates.formatDayMonth(date)}$year"
        }
    }

    var chosen by remember { mutableStateOf<Long?>(null) }
    var closeTick by remember { mutableIntStateOf(0) }

    val time = LocalTime.of(hour, minute)
    val clampedToNow = showTime && minDate == null && selectedDate == maxDate &&
        Dates.millisOf(selectedDate, time) > nowMillis

    fun bumpMinutes(delta: Int) {
        val total = Math.floorMod(hour * 60 + minute + delta, 24 * 60)
        hour = total / 60
        minute = total % 60
    }

    LedgerSheet(
        onDismissRequest = { chosen?.let(onPicked) ?: onDismiss() },
        closeSignal = closeTick,
        dragWholePanel = true,
        title = kicker,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = pickedDateLabel(selectedDate),
                style = Type.pushedTitle,
                color = Ledger.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (showTime) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = Dates.formatTime(Dates.millisOf(selectedDate, time)),
                    style = Type.meta.copy(fontSize = 14.sp, lineHeight = 19.sp),
                    color = Ledger.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
            val maxMonth = YearMonth.from(maxDate)
            val minMonth = minDate?.let { YearMonth.from(it) }
            val canNext = visibleMonth < maxMonth
            val canPrev = minMonth == null || visibleMonth > minMonth
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MonthNavButton(
                    enabled = canPrev,
                    contentDescription = "Previous month",
                    icon = LedgerIcons.ChevronLeft,
                    onClick = {
                        haptics.select()
                        visibleMonth = visibleMonth.minusMonths(1)
                    },
                )
                Text(
                    text = "${Dates.monthName(visibleMonth.monthValue)} ${visibleMonth.year}",
                    style = Type.sectionTitle,
                    color = Ledger.Ink,
                )
                MonthNavButton(
                    enabled = canNext,
                    contentDescription = "Next month",
                    icon = LedgerIcons.ChevronRight,
                    onClick = {
                        haptics.select()
                        visibleMonth = visibleMonth.plusMonths(1)
                    },
                )
            }
            val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
            Row(Modifier.fillMaxWidth()) {
                weekdays.forEach { day ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = day,
                            style = Type.monoSmall,
                            color = Ledger.Muted,
                        )
                    }
                }
            }
            val first = visibleMonth.atDay(1)
            val offset = first.dayOfWeek.value - 1
            val length = visibleMonth.lengthOfMonth()
            val rows = (offset + length + 6) / 7
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            ) {
                for (row in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (column in 0 until 7) {
                            val cellIndex = row * 7 + column
                            val day = cellIndex - offset + 1
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (day in 1..length) {
                                    val date = visibleMonth.atDay(day)
                                    val enabled = !date.isAfter(maxDate) &&
                                        (minDate == null || !date.isBefore(minDate))
                                    val isSelected = date == selectedDate
                                    val isToday = date == todayRef
                                    val cellLabel = buildString {
                                        append("$day ${Dates.monthName(visibleMonth.monthValue)} ${visibleMonth.year}")
                                        if (isToday) append(", today")
                                        if (!enabled) append(", unavailable")
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .semantics {
                                                selected = isSelected
                                                contentDescription = cellLabel
                                            }
                                            .tap(enabled = enabled) {
                                                if (!isSelected) haptics.select()
                                                selectedDate = date
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) Ledger.Ink else Color.Transparent),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = day.toString(),
                                                style = Type.body.copy(
                                                    fontSize = 13.5.sp,
                                                    lineHeight = 18.sp,
                                                    letterSpacing = 0.sp,
                                                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Medium,
                                                ),
                                                color = when {
                                                    isSelected -> Ledger.Paper
                                                    !enabled -> Ledger.Faint
                                                    isToday -> Ledger.Clay
                                                    else -> Ledger.Ink
                                                },
                                            )
                                            if (isToday && !isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .padding(bottom = 2.dp)
                                                        .size(3.dp)
                                                        .clip(CircleShape)
                                                        .background(Ledger.Clay),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (showTime) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Label(text = "Time")
                        Text(
                            text = Dates.formatTime(Dates.millisOf(selectedDate, time)),
                            style = Type.statValue.copy(fontSize = 20.sp, lineHeight = 25.sp),
                            color = Ledger.Ink,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Stepper(
                            label = "Hour",
                            value = "${((hour + 11) % 12) + 1} ${if (hour < 12) "AM" else "PM"}",
                            onMinus = {
                                haptics.step()
                                hour = (hour + 23) % 24
                            },
                            onPlus = {
                                haptics.step()
                                hour = (hour + 1) % 24
                            },
                        )
                        Stepper(
                            label = "Minute",
                            value = minute.toString().padStart(2, '0'),
                            onMinus = {
                                haptics.step()
                                bumpMinutes(-1)
                            },
                            onPlus = {
                                haptics.step()
                                bumpMinutes(1)
                            },
                        )
                    }
                }
            }
            if (clampedToNow) {
                Text(
                    text = "A payment can't be logged in the future — today's time will be used.",
                    style = Type.caption,
                    color = Ledger.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                )
            }
            if (selectedDate != todayRef && !todayRef.isAfter(maxDate) && (minDate == null || !todayRef.isBefore(minDate))) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextLink(
                        text = "Today",
                        onClick = {
                            selectedDate = todayRef
                            visibleMonth = YearMonth.from(todayRef)
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                text = "Done",
                onClick = {
                    val candidate = Dates.millisOf(selectedDate, time)
                    chosen = if (minDate == null) min(candidate, nowMillis) else candidate
                    closeTick += 1
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun MonthNavButton(
    enabled: Boolean,
    contentDescription: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription }
            .tap(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
                .clip(CircleShape)
                .background(Ledger.Paper)
                .border(1.dp, Ledger.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            LedgerIcon(
                icon = icon,
                contentDescription = null,
                size = 17.dp,
                tint = if (enabled) Ledger.Ink else Ledger.Faint,
            )
        }
    }
}

@Composable
private fun Stepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(Locale.ROOT),
            style = Type.labelSmall,
            color = Ledger.Muted,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepSymbolButton(symbol = "−", description = "Decrease $label", onClick = onMinus)
            Text(
                text = value,
                style = Type.cardTitle.copy(fontSize = 16.sp, lineHeight = 20.sp),
                color = Ledger.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(44.dp),
                maxLines = 1,
                softWrap = false,
            )
            StepSymbolButton(symbol = "+", description = "Increase $label", onClick = onPlus)
        }
    }
}

@Composable
private fun StepSymbolButton(
    symbol: String,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = description }
            .tap(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Ledger.Paper)
                .border(1.dp, Ledger.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = symbol,
                style = Type.cardTitle,
                color = Ledger.Ink,
                maxLines = 1,
            )
        }
    }
}
