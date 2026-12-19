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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.BackChevronIcon
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.NextChevronIcon
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale
import kotlin.math.min
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.mutableIntStateOf
import com.paperledger.core.design.StepKey
import androidx.compose.foundation.layout.fillMaxSize

/** Dotted editor underline used on editable values (merchant, date/time). */
fun Modifier.dottedUnderline(color: Color = Color(0xFFC9C2B4)): Modifier = drawWithContent {
    drawContent()
    val y = size.height - 0.5.dp.toPx().coerceAtLeast(0f)
    drawLine(
        color = color,
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 2.2.dp.toPx()), 0f),
    )
}

/**
 * Compact paper-style date (and optional time) picker shown in a LedgerSheet.
 *
 * Payments: nothing after [maxDate] (today) can be chosen and a time later today clamps to now.
 * Future dates (e.g. a custom next-due date for an autopay): pass [minDate] = today and a
 * later [maxDate]; days before [minDate] and after [maxDate] are unavailable, and the pick is
 * returned unclamped.
 */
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
    // The day highlighted as "today": the latest date for payments, the earliest for future picking.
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

    // "Done" plays the sheet's slide-down first and only then reports the pick, so the picker
    // leaves with the same motion as every other dismissal.
    var chosen by remember { mutableStateOf<Long?>(null) }
    var closeTick by remember { mutableIntStateOf(0) }

    val time = LocalTime.of(hour, minute)
    val clampedToNow = showTime && minDate == null && selectedDate == maxDate && Dates.millisOf(selectedDate, time) > nowMillis

    fun bumpMinutes(delta: Int) {
        // Minutes wrap through the hour (10:59 + 1 → 11:00), not just modulo 60.
        val total = Math.floorMod(hour * 60 + minute + delta, 24 * 60)
        hour = total / 60
        minute = total % 60
    }

    LedgerSheet(
        onDismissRequest = { chosen?.let(onPicked) ?: onDismiss() },
        closeSignal = closeTick,
        dragWholePanel = true,
    ) {
        Label(kicker, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(8.dp))
        Text(
            text = pickedDateLabel(selectedDate),
            style = Type.serifTitleSheet.copy(fontSize = 24.sp),
            color = Ledger.Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (showTime) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = Dates.formatTime(Dates.millisOf(selectedDate, time)),
                style = Type.caption.copy(fontSize = 14.sp),
                color = Ledger.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(14.dp))

        // ---- month navigation
        val maxMonth = YearMonth.from(maxDate)
        val minMonth = minDate?.let { YearMonth.from(it) }
        val canNext = visibleMonth < maxMonth
        val canPrev = minMonth == null || visibleMonth > minMonth
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TinyCircleButton(enabled = canPrev, onClick = {
                haptics.select()
                visibleMonth = visibleMonth.minusMonths(1)
            }) {
                BackChevronIcon(
                    color = if (canPrev) Ledger.Ink else Ledger.Muted.copy(alpha = 0.35f),
                    width = 7.dp,
                    height = 12.dp,
                )
            }
            Text(
                text = "${Dates.monthName(visibleMonth.monthValue)} ${visibleMonth.year}",
                style = Type.serifTitleSheet.copy(fontSize = 17.sp, letterSpacing = (-0.2).sp, lineHeight = 22.sp),
            )
            TinyCircleButton(enabled = canNext, onClick = {
                haptics.select()
                visibleMonth = visibleMonth.plusMonths(1)
            }) {
                NextChevronIcon(
                    color = if (canNext) Ledger.Ink else Ledger.Muted.copy(alpha = 0.35f),
                    width = 7.dp,
                    height = 12.dp,
                )
            }
        }

        // ---- weekday header
        val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
        Row(Modifier.fillMaxWidth()) {
            weekdays.forEach { d ->
                Box(Modifier.weight(1f).height(22.dp), contentAlignment = Alignment.Center) {
                    Text(
                        d,
                        style = Type.micro.copy(letterSpacing = 1.1.sp),
                        color = Ledger.Muted,
                    )
                }
            }
        }

        // ---- day grid
        val first = visibleMonth.atDay(1)
        val offset = first.dayOfWeek.value - 1 // Monday = 0
        val length = visibleMonth.lengthOfMonth()
        val cells = offset + length
        val rows = (cells + 6) / 7
        Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val cellIndex = r * 7 + c
                        val day = cellIndex - offset + 1
                        Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                            if (day in 1..length) {
                                val date = visibleMonth.atDay(day)
                                val enabled = !date.isAfter(maxDate) && (minDate == null || !date.isBefore(minDate))
                                val isSelected = date == selectedDate
                                val isToday = date == todayRef
                                val cellLabel = buildString {
                                    append("$day ${Dates.monthName(visibleMonth.monthValue)} ${visibleMonth.year}")
                                    if (isToday) append(", today")
                                    if (!enabled) append(", unavailable")
                                }
                                // The whole 44dp cell is tappable; the 34dp ink disc is only the visual.
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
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
                                            letterSpacing = 0.sp,
                                            fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Medium,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = when {
                                            isSelected -> Ledger.Paper
                                            !enabled -> Ledger.Muted.copy(alpha = 0.32f)
                                            isToday -> Ledger.Accent
                                            else -> Ledger.Ink
                                        },
                                    )
                                    if (isToday && !isSelected) {
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 2.dp)
                                                .size(3.dp)
                                                .clip(CircleShape)
                                                .background(Ledger.Accent),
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
            Hairline(Modifier.padding(top = 4.dp, bottom = 12.dp))
            Row(
                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label("Time")
                    Spacer(Modifier.height(3.dp))
                    Text(
                        Dates.formatTime(Dates.millisOf(selectedDate, time)),
                        style = Type.statValue.copy(fontSize = 20.sp),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Stepper(
                    label = "Hour",
                    value = "${((hour + 11) % 12) + 1} ${if (hour < 12) "AM" else "PM"}",
                    onMinus = { haptics.step(); hour = (hour + 23) % 24 },
                    onPlus = { haptics.step(); hour = (hour + 1) % 24 },
                )
                Spacer(Modifier.width(6.dp))
                Stepper(
                    label = "Minute",
                    value = minute.toString().padStart(2, '0'),
                    onMinus = { haptics.step(); bumpMinutes(-1) },
                    onPlus = { haptics.step(); bumpMinutes(1) },
                )
            }
        }

        if (clampedToNow) {
            Text(
                text = "A payment can't be logged in the future — today's time will be used.",
                style = Type.caption,
                color = Ledger.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
        }
        InkButton(
            text = "Done",
            height = 52.dp,
            onClick = {
                val candidate = Dates.millisOf(selectedDate, time)
                chosen = if (minDate == null) min(candidate, nowMillis) else candidate
                closeTick += 1
            },
        )
    }
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label.uppercase(Locale.ROOT),
            style = Type.micro.copy(letterSpacing = 1.1.sp),
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepKey("−", onMinus, touchSize = 38.dp, circleSize = 30.dp)
            Text(
                value,
                style = Type.statValue.copy(fontSize = 16.sp, letterSpacing = (-0.2).sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.width(44.dp),
                maxLines = 1,
                softWrap = false,
            )
            StepKey("+", onPlus, touchSize = 38.dp, circleSize = 30.dp)
        }
    }
}

@Composable
private fun TinyCircleButton(enabled: Boolean = true, onClick: () -> Unit, content: @Composable () -> Unit) {
    // 44dp touch target around the 32dp drawn circle.
    Box(
        Modifier
            .size(44.dp)
            .tap(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .border(1.dp, Ledger.MonoBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
