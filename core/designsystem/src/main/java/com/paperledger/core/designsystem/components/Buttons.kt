package com.paperledger.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.FocusRing
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.haptics.Haptics

enum class ButtonKind { Primary, Secondary, Danger, Quiet }

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    LedgerButtonSurface(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
        kind = ButtonKind.Primary,
        height = 54.dp,
        fullWidth = true,
        textStyle = Type.button,
        onHaptic = { confirm() },
    )
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    LedgerButtonSurface(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
        kind = ButtonKind.Secondary,
        height = 54.dp,
        fullWidth = true,
        textStyle = Type.button,
        onHaptic = { confirm() },
    )
}

@Composable
fun DangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    LedgerButtonSurface(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
        kind = ButtonKind.Danger,
        height = 54.dp,
        fullWidth = true,
        textStyle = Type.button,
        onHaptic = { confirm() },
    )
}

@Composable
fun SmallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    LedgerButtonSurface(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
        kind = kind,
        height = 40.dp,
        fullWidth = false,
        textStyle = Type.buttonSmall,
        onHaptic = {
            if (kind == ButtonKind.Quiet) select() else confirm()
        },
    )
}

@Composable
private fun LedgerButtonSurface(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    icon: ImageVector?,
    kind: ButtonKind,
    height: Dp,
    fullWidth: Boolean,
    textStyle: TextStyle,
    onHaptic: Haptics.() -> Unit,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed && enabled) PaperMotion.BUTTON_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "button-scale",
    )
    val container = when (kind) {
        ButtonKind.Primary -> if (enabled) Ledger.Primary else Ledger.Primary.copy(alpha = 0.12f)
        ButtonKind.Secondary -> if (pressed && enabled) Ledger.Wash else Color.Transparent
        ButtonKind.Danger -> if (enabled) Ledger.ClayInk else Ledger.ClayInk.copy(alpha = 0.20f)
        ButtonKind.Quiet -> Color.Transparent
    }
    val borderColor = when (kind) {
        ButtonKind.Secondary -> if (enabled) Ledger.Ink else Ledger.Ink.copy(alpha = 0.30f)
        else -> null
    }
    val contentColor = when (kind) {
        ButtonKind.Primary -> if (enabled) Ledger.Paper else Ledger.Muted
        ButtonKind.Secondary -> if (enabled) Ledger.Ink else Ledger.Muted
        ButtonKind.Danger -> if (enabled) Ledger.Paper else Ledger.Paper.copy(alpha = 0.60f)
        ButtonKind.Quiet -> if (enabled) Ledger.Ink else Ledger.Faint
    }
    val showLift = pressed && enabled && (kind == ButtonKind.Primary || kind == ButtonKind.Danger)
    val quietDim = kind == ButtonKind.Quiet && pressed && enabled
    Box(
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = height)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = if (quietDim) 0.6f else 1f
            }
            .clip(Radius.button)
            .background(container)
            .then(if (borderColor != null) Modifier.border(1.25.dp, borderColor, Radius.button) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = FocusRing,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (enabled) {
                        haptics.onHaptic()
                        onClick()
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (showLift) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Ledger.Paper.copy(alpha = 0.08f)),
            )
        }
        Row(
            modifier = Modifier.padding(
                horizontal = if (textStyle == Type.button) 20.dp else 14.dp,
                vertical = 8.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                LedgerIcon(
                    icon = icon,
                    contentDescription = null,
                    size = 18.dp,
                    tint = contentColor,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = textStyle.copy(color = contentColor),
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
