package com.paperledger.core.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.haptics.Haptics
import kotlinx.coroutines.launch

val LocalHaptics = staticCompositionLocalOf<Haptics> { error("Haptics not provided") }

@Composable
fun Modifier.tap(role: Role = Role.Button, onClick: () -> Unit): Modifier =
    tap(enabled = true, role = role, onClick = onClick)

@Composable
fun Modifier.tap(enabled: Boolean, role: Role = Role.Button, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(interaction, enabled) {
        interaction.interactions.collect { event ->
            when (event) {
                is PressInteraction.Press -> if (enabled) alpha.animateTo(PRESSED_ALPHA, tween(PRESS_MS))
                is PressInteraction.Release, is PressInteraction.Cancel -> alpha.animateTo(1f, tween(PRESS_MS))
            }
        }
    }
    return this
        .graphicsLayer { this.alpha = alpha.value }
        .clickable(
            interactionSource = interaction,
            indication = FocusRing,
            enabled = enabled,
            role = role,
            onClick = onClick,
        )
}

@Composable
fun TextStyle.capped(maxScale: Float = 1.3f): TextStyle {
    val fontScale = LocalDensity.current.fontScale
    if (fontScale <= maxScale) return this
    val factor = maxScale / fontScale
    return copy(
        fontSize = (fontSize.value * factor).sp,
        lineHeight = (lineHeight.value * factor).sp,
    )
}

private const val PRESSED_ALPHA = 0.56f
private const val PRESS_MS = 90

object FocusRing : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = FocusRingNode(interactionSource)
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = javaClass.hashCode()
}

private class FocusRingNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private var focused = false

    override fun onAttach() {
        coroutineScope.launch {
            var count = 0
            source.interactions.collect { event ->
                when (event) {
                    is FocusInteraction.Focus -> count++
                    is FocusInteraction.Unfocus -> count--
                }
                if ((count > 0) != focused) {
                    focused = count > 0
                    invalidateDraw()
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!focused) return
        val stroke = 2.dp.toPx()
        val inset = stroke / 2f
        drawRoundRect(
            color = Ledger.Clay,
            topLeft = Offset(inset, inset),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(stroke),
        )
    }
}
