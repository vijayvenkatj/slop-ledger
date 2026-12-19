package com.paperledger.core.designsystem.charts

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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.money.Money

@Composable
fun StatStrip(
    dailyAveragePaise: Long,
    noSpendDays: Int,
    elapsedDays: Int,
    heaviestDay: Int?,
    heaviestPaise: Long?,
    month: Int,
    modifier: Modifier = Modifier,
) {
    val averageValue = if (elapsedDays > 0) Money.formatRupees(dailyAveragePaise) else "—"
    val noSpendValue = noSpendDays.toString()
    val noSpendCap = if (elapsedDays > 0) "of $elapsedDays" else null
    val heaviestAmount = heaviestPaise?.takeIf { it > 0L }
    val heaviestValue = if (heaviestDay != null && heaviestAmount != null) {
        Money.formatRupees(heaviestAmount)
    } else {
        "—"
    }
    val heaviestCap = if (heaviestDay != null && heaviestAmount != null) {
        "$heaviestDay ${Dates.monthShort(month)}"
    } else {
        null
    }
    val labelStyle = Type.meta.copy(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = Ledger.Muted,
    )
    val valueStyle = Type.statValue.copy(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.025).em,
        color = Ledger.Ink,
    )
    val capStyle = Type.caption
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Ledger.Paper, Radius.card)
            .border(1.dp, Ledger.CardEdge, Radius.card)
            .padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 13.dp),
    ) {
        val cells = listOf(
            Triple("Daily average", averageValue, null),
            Triple("No-spend days", noSpendValue, noSpendCap),
            Triple("Heaviest day", heaviestValue, heaviestCap),
        )
        if (LocalDensity.current.fontScale >= 1.5f) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                cells.forEach { (label, value, cap) ->
                    StatStripCell(
                        label = label,
                        value = value,
                        cap = cap,
                        showDivider = false,
                        labelStyle = labelStyle,
                        valueStyle = valueStyle,
                        capStyle = capStyle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                cells.forEachIndexed { index, (label, value, cap) ->
                    StatStripCell(
                        label = label,
                        value = value,
                        cap = cap,
                        showDivider = index < cells.lastIndex,
                        labelStyle = labelStyle,
                        valueStyle = valueStyle,
                        capStyle = capStyle,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatStripCell(
    label: String,
    value: String,
    cap: String?,
    showDivider: Boolean,
    labelStyle: androidx.compose.ui.text.TextStyle,
    valueStyle: androidx.compose.ui.text.TextStyle,
    capStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .drawBehind {
                if (showDivider) {
                    val x = size.width - 0.5.dp.toPx()
                    drawLine(
                        color = Ledger.Line,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
            .padding(horizontal = 12.dp),
    ) {
        Text(
            text = label,
            style = labelStyle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            AutoShrinkText(
                text = value,
                style = valueStyle,
                modifier = Modifier.weight(1f, fill = false),
                minScale = 0.85f,
                color = Ledger.Ink,
                fontWeight = FontWeight.SemiBold,
            )
            if (cap != null) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = cap,
                    style = capStyle,
                    maxLines = 1,
                )
            }
        }
    }
}

@Immutable
data class StatGridCell(
    val label: String,
    val value: String,
    val detail: String,
)

@Composable
fun StatGrid(
    cells: List<StatGridCell>,
    modifier: Modifier = Modifier,
    title: String? = "The year in numbers",
    meta: String? = "6 figures",
) {
    val labelStyle = Type.meta.copy(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = Ledger.Muted,
    )
    val valueStyle = Type.amountDisplay.copy(
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.02).em,
        color = Ledger.Ink,
    )
    val detailStyle = Type.caption
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = title, style = Type.sectionTitle, maxLines = 1)
                if (meta != null) {
                    Text(text = meta, style = Type.caption, maxLines = 1)
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Ledger.Paper, Radius.card)
                .border(1.dp, Ledger.CardEdge, Radius.card),
        ) {
            val rowCount = (cells.size + 1) / 2
            for (rowIndex in 0 until rowCount) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    for (columnIndex in 0..1) {
                        val cellIndex = rowIndex * 2 + columnIndex
                        if (cellIndex < cells.size) {
                            val cell = cells[cellIndex]
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .drawBehind {
                                        if (columnIndex == 0) {
                                            val x = size.width - 0.5.dp.toPx()
                                            drawLine(
                                                color = Ledger.Line,
                                                start = Offset(x, 0f),
                                                end = Offset(x, size.height),
                                                strokeWidth = 1.dp.toPx(),
                                            )
                                        }
                                        if (rowIndex > 0) {
                                            val y = 0.5.dp.toPx()
                                            drawLine(
                                                color = Ledger.Line,
                                                start = Offset(0f, y),
                                                end = Offset(size.width, y),
                                                strokeWidth = 1.dp.toPx(),
                                            )
                                        }
                                    }
                                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 11.dp),
                            ) {
                                Text(
                                    text = cell.label,
                                    style = labelStyle,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = cell.value,
                                    style = valueStyle,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = cell.detail,
                                    style = detailStyle,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .drawBehind {
                                        if (rowIndex > 0) {
                                            val y = 0.5.dp.toPx()
                                            drawLine(
                                                color = Ledger.Line,
                                                start = Offset(0f, y),
                                                end = Offset(size.width, y),
                                                strokeWidth = 1.dp.toPx(),
                                            )
                                        }
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}
