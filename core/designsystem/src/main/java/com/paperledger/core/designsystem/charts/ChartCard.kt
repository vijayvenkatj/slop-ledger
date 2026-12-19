package com.paperledger.core.designsystem.charts

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.design.capped
import com.paperledger.core.design.tap
import kotlin.math.roundToInt

@Composable
fun ChartCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    foot: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Ledger.Paper, Radius.card)
            .border(1.dp, Ledger.CardEdge, Radius.card)
            .padding(start = 18.dp, end = 18.dp, top = 15.dp, bottom = 13.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = Type.cardTitle,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailing != null) {
                Spacer(Modifier.width(10.dp))
                trailing()
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth(), content = content)
        foot?.invoke()
    }
}

@Composable
fun ChartWell(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 8.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Ledger.Wash, Radius.field)
            .padding(padding),
        contentAlignment = Alignment.TopStart,
        content = content,
    )
}

@Composable
fun ChartFoot(
    helper: String,
    modifier: Modifier = Modifier,
    openLabel: String? = null,
    onOpen: (() -> Unit)? = null,
    clearLabel: String = "Clear",
    onClear: (() -> Unit)? = null,
) {
    if (openLabel != null && onOpen != null) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .tap(role = Role.Button, onClick = onOpen),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = openLabel,
                    style = Type.link,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClear != null) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .tap(role = Role.Button, onClick = onClear),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Text(
                        text = clearLabel,
                        style = Type.metaStrong.copy(color = Ledger.Muted),
                        maxLines = 1,
                    )
                }
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .heightIn(min = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = helper, style = Type.caption)
        }
    }
}

private data class TooltipContent(val eyebrow: String?, val value: String)

@Composable
fun ChartTooltip(
    eyebrow: String?,
    value: String,
    visible: Boolean,
    anchorX: Dp,
    anchorTop: Dp,
    boundsWidth: Dp,
    modifier: Modifier = Modifier,
    topLimit: Dp = (-23).dp,
    edgeInset: Dp = 8.dp,
) {
    var lastEyebrow by remember { mutableStateOf(eyebrow) }
    var lastValue by remember { mutableStateOf(value) }
    var lastAnchorX by remember { mutableStateOf(anchorX) }
    var lastAnchorTop by remember { mutableStateOf(anchorTop) }
    var lastBoundsWidth by remember { mutableStateOf(boundsWidth) }
    SideEffect {
        if (visible) {
            lastEyebrow = eyebrow
            lastValue = value
            lastAnchorX = anchorX
            lastAnchorTop = anchorTop
            lastBoundsWidth = boundsWidth
        }
    }
    val tooltipAlpha = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            tooltipAlpha.animateTo(1f, tween(PaperMotion.TOOLTIP_MS, easing = FastOutSlowInEasing))
        } else {
            tooltipAlpha.animateTo(0f, tween(120, easing = FastOutLinearInEasing))
        }
    }
    val shownEyebrow = if (visible) eyebrow else lastEyebrow
    val shownValue = if (visible) value else lastValue
    val resolvedAnchorX = if (visible) anchorX else lastAnchorX
    val resolvedAnchorTop = if (visible) anchorTop else lastAnchorTop
    val resolvedBoundsWidth = if (visible) boundsWidth else lastBoundsWidth
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val maxBubbleWidth = (resolvedBoundsWidth - edgeInset * 2).coerceAtLeast(0.dp)
    val anchorXpx = with(density) { resolvedAnchorX.toPx() }
    val anchorTopPx = with(density) { resolvedAnchorTop.toPx() }
    val boundsPx = with(density) { resolvedBoundsWidth.toPx() }
    val edgePx = with(density) { edgeInset.toPx() }
    val topLimitPx = with(density) { topLimit.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val caretPadPx = with(density) { 12.dp.toPx() }
    val halfDiamondPx = with(density) { 4.5.dp.toPx() }
    val bubbleWpx = bubbleSize.width
    val bubbleHpx = bubbleSize.height
    val leftPx = if (bubbleWpx <= 0) anchorXpx else
        (anchorXpx - bubbleWpx / 2f).coerceIn(edgePx, (boundsPx - edgePx - bubbleWpx).coerceAtLeast(edgePx))
    val desiredTopPx = anchorTopPx - gapPx - bubbleHpx
    val flipped = bubbleHpx > 0 && desiredTopPx < topLimitPx
    val topPx = if (flipped) anchorTopPx + gapPx else desiredTopPx
    val caretCenterPx = (anchorXpx - leftPx).coerceIn(
        caretPadPx,
        (bubbleWpx - caretPadPx).coerceAtLeast(caretPadPx),
    )
    val caretLeftPx = caretCenterPx - halfDiamondPx
    val caretTopPx = if (flipped) -halfDiamondPx else bubbleHpx - halfDiamondPx
    val risePx = with(density) { 4.dp.toPx() }
    val eyebrowStyle = cappedChartStyle(
        Type.monoSmall.copy(
            fontSize = 9.sp,
            lineHeight = 11.sp,
            letterSpacing = 0.03.em,
            color = Ledger.Paper.copy(alpha = 0.7f),
        ),
    )
    val valueStyle = cappedChartStyle(
        Type.bodyStrong.copy(
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.005).em,
            color = Ledger.Paper,
        ),
    )
    val semanticsModifier = if (visible) {
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
    } else {
        Modifier.clearAndSetSemantics {}
    }
    Box(
        modifier = modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .graphicsLayer {
                this.alpha = tooltipAlpha.value
                translationY = (1f - tooltipAlpha.value) * risePx
            }
            .then(semanticsModifier),
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(caretLeftPx.roundToInt(), caretTopPx.roundToInt()) }
                .size(9.dp)
                .graphicsLayer { rotationZ = 45f }
                .background(Ledger.Primary, RoundedCornerShape(2.dp)),
        )
        Box(
            modifier = Modifier
                .widthIn(max = maxBubbleWidth)
                .onSizeChanged { bubbleSize = it }
                .background(Ledger.Primary, Radius.thumb)
                .padding(start = 9.dp, end = 9.dp, top = 6.dp, bottom = 7.dp),
        ) {
            Crossfade(
                targetState = TooltipContent(shownEyebrow, shownValue),
                animationSpec = tween(PaperMotion.CHART_SELECT_MS, easing = FastOutSlowInEasing),
                label = "chartTooltipText",
            ) { content ->
                Column {
                    if (!content.eyebrow.isNullOrEmpty()) {
                        Text(
                            text = content.eyebrow.uppercase(),
                            style = eyebrowStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(text = content.value, style = valueStyle)
                }
            }
        }
    }
}

@Composable
internal fun cappedChartStyle(style: TextStyle, maxScale: Float = 1.3f): TextStyle = style.capped(maxScale)

@Composable
internal fun AutoShrinkText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    minScale: Float = 0.8f,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val maxWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val baseStyle = style.copy(
            color = if (color != Color.Unspecified) color else style.color,
            fontWeight = fontWeight ?: style.fontWeight,
        )
        val measured = remember(text, baseStyle, maxWidthPx, maxLines, measurer) {
            measurer.measure(
                text = AnnotatedString(text),
                style = baseStyle,
                maxLines = maxLines,
            )
        }
        val scale = if (maxWidthPx == Int.MAX_VALUE || measured.size.width <= 0) {
            1f
        } else {
            (maxWidthPx.toFloat() / measured.size.width.toFloat()).coerceIn(minScale, 1f)
        }
        val finalStyle = if (scale < 0.999f) {
            baseStyle.copy(
                fontSize = (baseStyle.fontSize.value * scale).sp,
                lineHeight = (baseStyle.lineHeight.value * scale).sp,
            )
        } else {
            baseStyle
        }
        Text(
            text = text,
            style = finalStyle,
            maxLines = maxLines,
            overflow = overflow,
            softWrap = maxLines > 1,
            textAlign = textAlign ?: TextAlign.Start,
        )
    }
}

internal fun paymentCountLabel(count: Int): String = "$count ${if (count == 1) "payment" else "payments"}"

internal fun tooltipValueLabel(paise: Long, count: Int): String {
    if (paise <= 0L) return "No spending"
    return "${com.paperledger.core.money.Money.formatRupees(paise)} · ${paymentCountLabel(count)}"
}

internal fun segmentWidths(values: FloatArray, available: Float, minWidth: Float): FloatArray {
    val n = values.size
    val widths = FloatArray(n)
    if (n == 0 || available <= 0f) return widths
    var total = 0f
    for (i in 0 until n) {
        if (values[i] > 0f) total += values[i]
    }
    if (total <= 0f) return widths
    val minW = minOf(minWidth, available / n.toFloat())
    var sum = 0f
    for (i in 0 until n) {
        val value = values[i]
        if (value <= 0f) continue
        val width = maxOf(minW, available * (value / total))
        widths[i] = width
        sum += width
    }
    if (sum > available) {
        val excess = sum - available
        val base = FloatArray(n)
        var reducible = 0f
        for (i in 0 until n) {
            if (widths[i] > minW) {
                base[i] = widths[i] - minW
                reducible += base[i]
            }
        }
        if (reducible > 0f) {
            val take = minOf(excess, reducible)
            for (i in 0 until n) {
                if (base[i] > 0f) widths[i] -= take * base[i] / reducible
            }
        }
        val sumNow = widths.sum()
        if (sumNow > available && sumNow > 0f) {
            val scale = available / sumNow
            for (i in 0 until n) widths[i] *= scale
        }
    }
    return widths
}

@Composable
internal fun ChartLegendGrid(
    count: Int,
    modifier: Modifier = Modifier,
    item: @Composable (Int) -> Unit,
) {
    val singleColumn = LocalDensity.current.fontScale >= 1.5f
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (singleColumn) {
            for (index in 0 until count) {
                Box(Modifier.fillMaxWidth()) { item(index) }
            }
        } else {
            var index = 0
            while (index < count) {
                val first = index
                val second = if (index + 1 < count) index + 1 else -1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(Modifier.weight(1f)) { item(first) }
                    if (second >= 0) {
                        Box(Modifier.weight(1f)) { item(second) }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
                index += 2
            }
        }
    }
}

internal fun SemanticsPropertyReceiver.chartStepper(
    summary: String,
    unit: String,
    available: Int,
    selected: Int?,
    selectedDescription: String?,
    onSelect: (Int) -> Unit,
    openLabel: String?,
    onOpen: ((Int) -> Unit)?,
) {
    contentDescription = summary
    if (selectedDescription != null) {
        stateDescription = selectedDescription
    }
    liveRegion = LiveRegionMode.Polite
    val actions = buildList {
        if (available > 0) {
            add(
                CustomAccessibilityAction("Next $unit") {
                    val next = (selected ?: 0) + 1
                    if (next <= available) onSelect(next)
                    next <= available
                },
            )
            add(
                CustomAccessibilityAction("Previous $unit") {
                    val previous = (selected ?: (available + 1)) - 1
                    if (previous >= 1) onSelect(previous)
                    previous >= 1
                },
            )
        }
        if (selected != null && onOpen != null && openLabel != null) {
            add(
                CustomAccessibilityAction(openLabel) {
                    onOpen(selected)
                    true
                },
            )
        }
    }
    if (actions.isNotEmpty()) {
        customActions = actions
    }
}
