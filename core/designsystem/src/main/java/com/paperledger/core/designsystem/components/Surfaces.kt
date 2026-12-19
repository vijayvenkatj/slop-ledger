package com.paperledger.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptics = LocalHaptics.current
    val interactionModifier = if (onClick != null) {
        Modifier.tap(role = Role.Button) {
            haptics.select()
            onClick()
        }
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .clip(Radius.card)
            .background(Ledger.Paper)
            .border(1.dp, Ledger.CardEdge, Radius.card)
            .then(interactionModifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun HeroCard(
    label: String,
    paise: Long,
    modifier: Modifier = Modifier,
    delta: (@Composable () -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    tag: (@Composable () -> Unit)? = null,
    amountStyle: androidx.compose.ui.text.TextStyle = Type.heroAmount,
    amountColor: Color = Ledger.Ink,
    actions: List<RailAction> = emptyList(),
) {
    SurfaceCard(modifier = modifier, padding = 0.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Label(text = label, modifier = Modifier.padding(end = 10.dp))
                if (tag != null) {
                    tag()
                }
            }
            Spacer(Modifier.height(10.dp))
            AnimatedHeroAmount(
                paise = paise,
                style = amountStyle,
                color = amountColor,
            )
            if (delta != null) {
                Spacer(Modifier.height(9.dp))
                delta()
            }
            if (footer != null) {
                Spacer(Modifier.height(15.dp))
                footer()
            }
        }
        if (actions.isNotEmpty()) {
            HeroActionStrip(actions)
        }
    }
}

enum class CalloutTone { Neutral, Attention }

@Composable
fun Callout(
    text: String,
    modifier: Modifier = Modifier,
    tone: CalloutTone = CalloutTone.Neutral,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val haptics = LocalHaptics.current
    val attention = tone == CalloutTone.Attention
    val container = if (attention) Ledger.ClaySoft else Ledger.Wash
    val contentColor = if (attention) Ledger.ClayInk else Ledger.Ink
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(Radius.button)
            .background(container)
            .padding(start = 13.dp, end = 13.dp, top = 11.dp, bottom = if (actionLabel != null && onAction != null) 2.dp else 11.dp),
    ) {
        LedgerIcon(
            icon = if (attention) LedgerIcons.TrendUp else LedgerIcons.Income,
            contentDescription = null,
            modifier = Modifier.padding(top = 1.dp),
            size = 16.dp,
            tint = contentColor,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = text,
                style = Type.metaStrong.copy(color = contentColor),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (actionLabel != null && onAction != null) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .tap(role = Role.Button) {
                            haptics.select()
                            onAction()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = actionLabel,
                        style = Type.caption.copy(fontWeight = FontWeight.SemiBold, color = contentColor),
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(2.dp))
                    LedgerIcon(
                        icon = LedgerIcons.ChevronRight,
                        contentDescription = null,
                        size = 13.dp,
                        tint = contentColor,
                    )
                }
            }
        }
    }
}

@Composable
fun TicketCard(
    modifier: Modifier = Modifier,
    top: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(Radius.ticket)
                .background(Ledger.Paper)
                .border(1.dp, Ledger.CardEdge, Radius.ticket),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = top,
            )
            TicketFold()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, top = 2.dp, end = 18.dp, bottom = 16.dp),
                content = bottom,
            )
        }
    }
}

@Composable
private fun TicketFold() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp),
    ) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 14.dp),
        ) {
            val y = size.height / 2f
            drawLine(
                color = Ledger.LineStrong,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()), 0f),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-11).dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Ledger.Linen),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 11.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Ledger.Linen),
        )
    }
}

@Composable
fun WellBox(
    modifier: Modifier = Modifier,
    padding: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(Radius.field)
            .background(Ledger.Wash)
            .padding(padding),
        content = content,
    )
}
