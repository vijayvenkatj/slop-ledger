package com.paperledger.core.designsystem.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import kotlin.math.max
import kotlin.math.roundToLong

@Immutable
data class RankedCapsuleRow(
    val name: String,
    val paise: Long,
    val count: Int,
)

@Composable
fun RankedCapsuleRows(
    rows: List<RankedCapsuleRow>,
    modifier: Modifier = Modifier,
    periodKey: Any? = null,
) {
    val names = remember(rows) { rows.map { it.name } }
    val values = remember(rows) { rows.map { it.paise } }
    val n = rows.size
    val totalGrowMs = 110 + ((n - 1).coerceAtLeast(0) * 45) + 460
    val grow = remember { Animatable(0f) }
    val morph = remember { Animatable(1f) }
    var fromValues by remember { mutableStateOf(values) }
    var toValues by remember { mutableStateOf(values) }
    var lastPeriod by remember { mutableStateOf(periodKey) }
    var lastNames by remember { mutableStateOf(names) }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(periodKey, values.isEmpty()) {
        if (n > 0) {
            grow.snapTo(0f)
            grow.animateTo(1f, tween(totalGrowMs, easing = LinearEasing))
        }
    }
    LaunchedEffect(periodKey, names, values) {
        if (values.isEmpty()) {
            fromValues = values
            toValues = values
            morph.snapTo(1f)
            return@LaunchedEffect
        }
        val periodChanged = periodKey != lastPeriod
        val namesChanged = names != lastNames
        if (!started || periodChanged) {
            started = true
            lastPeriod = periodKey
            lastNames = names
            fromValues = values
            toValues = values
            morph.snapTo(1f)
            return@LaunchedEffect
        }
        if (namesChanged || values.size != toValues.size) {
            lastNames = names
            fromValues = values
            toValues = values
            morph.snapTo(1f)
            return@LaunchedEffect
        }
        if (values == toValues) {
            lastNames = names
            return@LaunchedEffect
        }
        lastNames = names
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
    val nameStyle = Type.bodyStrong.copy(
        fontSize = 14.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.005).em,
        color = Ledger.Ink,
    )
    val metaStyle = cappedChartStyle(
        Type.mono.copy(
            fontSize = 10.sp,
            lineHeight = 14.sp,
            color = Ledger.Muted,
        ),
    )
    val singleLineName = androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.5f
    val amountStyle = Type.bodyStrong.copy(
        fontSize = 14.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.01).em,
        color = Ledger.Ink,
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        rows.forEachIndexed { index, row ->
            val times = if (row.count == 1) "time" else "times"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {
                        contentDescription = "${row.name}, paid ${row.count} $times, ${Money.formatRupees(row.paise)}."
                    },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = row.name,
                        style = nameStyle,
                        maxLines = if (singleLineName) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${row.count}×",
                        style = metaStyle,
                        maxLines = 1,
                    )
                    AutoShrinkText(
                        text = Money.formatRupees(row.paise),
                        style = amountStyle,
                        modifier = Modifier.widthIn(max = 124.dp),
                        minScale = 0.8f,
                        color = Ledger.Ink,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                    )
                }
                Spacer(Modifier.height(7.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f) return@Canvas
                    val from = fromValues
                    val to = toValues
                    val m = morph.value.coerceIn(0f, 1f)
                    val count = max(from.size, to.size)
                    val current = FloatArray(count) { i ->
                        val start = from.getOrElse(i) { 0L }.toFloat()
                        val end = to.getOrElse(i) { 0L }.toFloat()
                        (start + (end - start) * m).coerceAtLeast(0f)
                    }
                    var maxV = 0f
                    for (value in current) if (value > maxV) maxV = value
                    val value = current.getOrElse(index) { 0f }
                    val fraction = if (maxV > 0f) (value / maxV).coerceIn(0f, 1f) else 0f
                    val growValue = grow.value.coerceIn(0f, 1f)
                    val local = ((growValue * totalGrowMs - (110f + index * 45f)) / 460f).coerceIn(0f, 1f)
                    val eased = FastOutSlowInEasing.transform(local)
                    drawRoundRect(
                        color = Ledger.Track,
                        topLeft = Offset(0f, 0f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(h / 2f),
                    )
                    if (fraction > 0f && eased > 0f) {
                        val minWidth = 3.dp.toPx()
                        val width = (max(minWidth, w * fraction) * eased).coerceAtMost(w)
                        if (width > 0.5f) {
                            drawRoundRect(
                                color = Ledger.Ink,
                                topLeft = Offset(0f, 0f),
                                size = Size(width, h),
                                cornerRadius = CornerRadius(minOf(h / 2f, width / 2f)),
                            )
                        }
                    }
                }
            }
        }
    }
}
