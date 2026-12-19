package com.paperledger.core.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.paperledger.core.haptics.Haptics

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
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick,
        )
}

private const val PRESSED_ALPHA = 0.56f
private const val PRESS_MS = 90
