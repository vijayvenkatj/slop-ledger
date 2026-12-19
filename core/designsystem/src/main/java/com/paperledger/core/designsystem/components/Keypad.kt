package com.paperledger.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.FocusRing
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons

@Composable
fun Keypad(
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    decimal: Boolean = true,
) {
    val haptics = LocalHaptics.current
    val layout = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Ledger.Paper),
    ) {
        layout.forEachIndexed { rowIndex, keys ->
            Row(Modifier.fillMaxWidth()) {
                keys.forEachIndexed { columnIndex, key ->
                    KeyCell(
                        description = key.toString(),
                        onClick = { onKey(key) },
                        modifier = Modifier.weight(1f),
                        verticalLine = columnIndex < 2,
                        horizontalLine = rowIndex < 3,
                    ) {
                        Text(
                            text = key.toString(),
                            style = Type.keypadDigit,
                            color = Ledger.Ink,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            if (decimal) {
                KeyCell(
                    description = "decimal point",
                    onClick = { onKey('.') },
                    modifier = Modifier.weight(1f),
                    verticalLine = true,
                    horizontalLine = false,
                ) {
                    Text(
                        text = ".",
                        style = Type.keypadDigit,
                        color = Ledger.Ink,
                        maxLines = 1,
                    )
                }
            } else {
                Box(
                    Modifier
                        .weight(1f)
                        .height(49.dp)
                        .drawBehind {
                            val stroke = 1.dp.toPx()
                            drawLine(
                                color = Ledger.Line,
                                start = Offset(size.width - stroke / 2f, 14.dp.toPx()),
                                end = Offset(size.width - stroke / 2f, size.height - 14.dp.toPx()),
                                strokeWidth = stroke,
                            )
                        },
                )
            }
            KeyCell(
                description = "0",
                onClick = { onKey('0') },
                modifier = Modifier.weight(1f),
                verticalLine = true,
                horizontalLine = false,
            ) {
                Text(
                    text = "0",
                    style = Type.keypadDigit,
                    color = Ledger.Ink,
                    maxLines = 1,
                )
            }
            KeyCell(
                description = "backspace",
                onClick = onBackspace,
                modifier = Modifier.weight(1f),
                verticalLine = false,
                horizontalLine = false,
                longClickLabel = "Clear amount",
                onLongClick = {
                    haptics.longPress()
                    onClear()
                },
            ) {
                LedgerIcon(
                    icon = LedgerIcons.Backspace,
                    contentDescription = null,
                    size = 22.dp,
                    tint = Ledger.Ink,
                )
            }
        }
    }
}

@Composable
private fun KeyCell(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    verticalLine: Boolean,
    horizontalLine: Boolean,
    longClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "key-scale",
    )
    val fill by animateColorAsState(
        targetValue = if (pressed) Ledger.Wash else Color.Transparent,
        animationSpec = tween(90),
        label = "key-fill",
    )
    LaunchedEffect(interaction) {
        interaction.interactions.collect { event ->
            if (event is PressInteraction.Press) haptics.key()
        }
    }
    Box(
        modifier = modifier
            .height(49.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(fill)
            .drawBehind {
                val stroke = 1.dp.toPx()
                if (verticalLine) {
                    drawLine(
                        color = Ledger.Line,
                        start = Offset(size.width - stroke / 2f, 14.dp.toPx()),
                        end = Offset(size.width - stroke / 2f, size.height - 14.dp.toPx()),
                        strokeWidth = stroke,
                    )
                }
                if (horizontalLine) {
                    drawLine(
                        color = Ledger.Line,
                        start = Offset(0f, size.height - stroke / 2f),
                        end = Offset(size.width, size.height - stroke / 2f),
                        strokeWidth = stroke,
                    )
                }
            }
            .semantics { contentDescription = description }
            .combinedClickable(
                interactionSource = interaction,
                indication = FocusRing,
                role = Role.Button,
                onLongClickLabel = longClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.clearAndSetSemantics {}) {
            content()
        }
    }
}
