package com.paperledger.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.FocusRing
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Radius
import com.paperledger.core.design.tap
import com.paperledger.core.design.Type
import java.util.Locale

@Composable
fun ListCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(Radius.card)
            .background(Ledger.Paper)
            .border(1.dp, Ledger.CardEdge, Radius.card),
        content = content,
    )
}

@Composable
fun ListDivider(
    inset: Dp = 66.dp,
    modifier: Modifier = Modifier,
    endInset: Dp = 14.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = inset, end = endInset)
            .height(1.dp)
            .background(Ledger.Line),
    )
}

@Composable
private fun Modifier.rowInteraction(
    enabled: Boolean,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(interaction, enabled) {
        interaction.interactions.collect { event ->
            when (event) {
                is PressInteraction.Press -> if (enabled) alpha.animateTo(0.56f, tween(90))
                is PressInteraction.Release, is PressInteraction.Cancel -> alpha.animateTo(1f, tween(90))
            }
        }
    }
    return this
        .graphicsLayer { this.alpha = alpha.value }
        .combinedClickable(
            interactionSource = interaction,
            indication = FocusRing,
            enabled = enabled,
            role = Role.Button,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

@Composable
fun ListRow(
    title: String,
    meta: String?,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val haptics = LocalHaptics.current
    val clickable = onClick != null || onLongClick != null
    val interactionModifier = if (clickable) {
        Modifier.rowInteraction(
            enabled = true,
            onLongClick = onLongClick?.let { action ->
                {
                    haptics.longPress()
                    action()
                }
            },
            onClick = {
                if (onClick != null) {
                    haptics.select()
                    onClick()
                }
            },
        )
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .then(interactionModifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Box(Modifier.clearAndSetSemantics {}) {
                leading()
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = Type.rowTitle,
                color = Ledger.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta != null) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = meta,
                    style = Type.meta,
                    color = Ledger.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Box(contentAlignment = Alignment.CenterEnd) {
                trailing()
            }
        }
    }
}

@Composable
fun MonogramTile(
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    attention: Boolean = false,
    muted: Boolean = false,
) {
    val initials = remember(text) {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            "·"
        } else {
            words.take(2).joinToString("") { it.first().uppercaseChar().toString() }
        }
    }
    val shape = if (size <= 36.dp) Radius.small else RoundedCornerShape(14.dp)
    val container = if (attention) Ledger.ClaySoft else Ledger.Wash
    val content = when {
        attention -> Ledger.ClayInk
        muted -> Ledger.Muted
        else -> Ledger.Ink
    }
    val fontSize = if (initials.length > 1) size.value * 0.30f else size.value * 0.35f
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(container)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = Type.brandInitial.copy(
                fontSize = fontSize.sp,
                lineHeight = fontSize.sp,
                color = content,
            ),
            maxLines = 1,
        )
    }
}

private val DetailValueStyle = Type.bodyStrong.copy(fontSize = 13.5.sp, lineHeight = 18.sp)

@Composable
fun DetailRow(
    key: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Ledger.Ink,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (onClick != null) 48.dp else 40.dp)
            .then(interactionModifier)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = key,
            style = Type.meta,
            color = Ledger.Muted,
            modifier = Modifier.widthIn(max = 160.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(16.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value,
                style = if (onClick != null) Type.link.copy(color = valueColor) else DetailValueStyle.copy(color = valueColor),
                color = valueColor,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
    }
}

private val SettingSummaryStyle = Type.caption.copy(fontSize = 12.sp, lineHeight = 16.sp)

@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    destructive: Boolean = false,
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 57.dp)
            .then(interactionModifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = Type.bodyStrong,
                color = if (destructive) Ledger.ClayInk else Ledger.Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary != null) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = summary,
                    style = SettingSummaryStyle,
                    color = Ledger.Muted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Box(contentAlignment = Alignment.CenterEnd) {
                trailing()
            }
        }
    }
}

@Composable
fun SettingsGroup(
    kicker: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = kicker.uppercase(Locale.ROOT),
            style = Type.labelSmall,
            color = Ledger.Muted,
            modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 7.dp),
        )
        ListCard(content = content)
    }
}
