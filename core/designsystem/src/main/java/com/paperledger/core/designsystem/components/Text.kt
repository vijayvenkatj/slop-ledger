package com.paperledger.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import java.util.Locale
import kotlin.math.abs

@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 26.dp, inverted: Boolean = false) {
    val container = if (inverted) Ledger.Paper else Ledger.Ink
    val glyph = if (inverted) Ledger.Ink else Ledger.Paper
    val glyphSize = 15f * size.value / 26f
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 8f / 26f))
            .background(container)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "P",
            style = Type.brandInitial.copy(
                fontSize = glyphSize.sp,
                lineHeight = glyphSize.sp,
                color = glyph,
            ),
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

@Composable
fun BrandHeader(periodTag: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark()
        Spacer(Modifier.width(9.dp))
        Text(
            text = "Paper Ledger",
            style = Type.wordmark,
            color = Ledger.Ink,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        MonoTag(
            text = periodTag,
            style = Type.mono.copy(letterSpacing = 0.06.em),
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = Type.sectionTitle,
            color = Ledger.Ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = Ledger.Muted) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = Type.label.copy(color = color),
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Meta(text: String, modifier: Modifier = Modifier, color: Color = Ledger.Muted) {
    Text(
        text = text,
        style = Type.meta.copy(color = color),
        modifier = modifier,
    )
}

@Composable
fun MonoTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Ledger.Muted,
    style: TextStyle = Type.mono,
) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = style.copy(color = color),
        modifier = modifier,
        maxLines = 1,
    )
}

@Composable
fun TextLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    trailingChevron: Boolean = false,
    enabled: Boolean = true,
) {
    val haptics = LocalHaptics.current
    val tint = when {
        !enabled -> Ledger.Faint
        destructive -> Ledger.ClayInk
        else -> Ledger.Ink
    }
    val interaction = remember { MutableInteractionSource() }
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(interaction, enabled) {
        interaction.interactions.collect { event ->
            when (event) {
                is PressInteraction.Press -> if (enabled) alpha.animateTo(0.6f, tween(90))
                is PressInteraction.Release, is PressInteraction.Cancel -> alpha.animateTo(1f, tween(90))
            }
        }
    }
    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer { this.alpha = alpha.value }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.select()
                    onClick()
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = text,
            style = Type.link,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingChevron) {
            Spacer(Modifier.width(2.dp))
            LedgerIcon(
                icon = LedgerIcons.ChevronRight,
                contentDescription = null,
                size = 15.dp,
                tint = tint,
            )
        }
    }
}

@Composable
fun DeltaLine(
    percent: Int,
    favourable: Boolean,
    sentence: String,
    modifier: Modifier = Modifier,
) {
    val tone = if (favourable) Ledger.Ink else Ledger.ClayInk
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LedgerIcon(
            icon = if (favourable) LedgerIcons.TrendDown else LedgerIcons.TrendUp,
            contentDescription = null,
            size = 14.dp,
            tint = tone,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "${abs(percent)}%",
            style = Type.delta,
            color = tone,
            maxLines = 1,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = sentence,
            style = Type.delta.copy(fontWeight = FontWeight.Normal, color = Ledger.Muted),
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
