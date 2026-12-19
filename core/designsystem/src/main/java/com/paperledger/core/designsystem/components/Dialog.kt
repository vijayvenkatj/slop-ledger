package com.paperledger.core.designsystem.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.paperledger.core.design.FocusRing
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    kicker: String? = null,
    destructive: Boolean = true,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        val haptics = LocalHaptics.current
        val scope = rememberCoroutineScope()
        val currentConfirm by rememberUpdatedState(onConfirm)
        val currentDismiss by rememberUpdatedState(onDismiss)
        val fraction = remember { Animatable(1f) }
        var leaving by remember { mutableStateOf(false) }

        fun close(after: () -> Unit) {
            if (leaving) return
            leaving = true
            scope.launch {
                fraction.animateTo(1f, PaperMotion.dialogExit)
                after()
            }
        }

        LaunchedEffect(Unit) {
            fraction.animateTo(0f, PaperMotion.dialogEnter)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PredictiveBackHandler(enabled = !leaving) { events ->
                try {
                    events.collect { event -> fraction.snapTo(event.progress.coerceIn(0f, 1f)) }
                    if (!leaving) {
                        leaving = true
                        currentDismiss()
                    }
                } catch (e: CancellationException) {
                    if (!leaving) scope.launch { fraction.animateTo(0f, PaperMotion.dialogEnter) }
                    throw e
                }
            }
        } else {
            BackHandler(enabled = !leaving) { close { currentDismiss() } }
        }

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = (1f - fraction.value).coerceIn(0f, 1f) }
                    .background(Ledger.Scrim)
                    .tap(role = Role.Button) { close { currentDismiss() } },
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .widthIn(max = 300.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val f = fraction.value
                            alpha = (1f - f).coerceIn(0f, 1f)
                            val s = 1f - 0.02f * f
                            scaleX = s
                            scaleY = s
                            translationY = 6.dp.toPx() * f
                        }
                        .shadow(
                            elevation = 24.dp,
                            shape = Radius.card,
                            clip = false,
                            ambientColor = Color(0x5928190C),
                            spotColor = Color(0x5928190C),
                        )
                        .clip(Radius.card)
                        .background(Ledger.Paper)
                        .border(1.dp, Ledger.CardEdge, Radius.card)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(start = 18.dp, end = 18.dp, top = 17.dp, bottom = 16.dp),
                ) {
                    if (kicker != null) {
                        Text(
                            text = kicker.uppercase(),
                            style = Type.label,
                            color = Ledger.Muted,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        text = title,
                        style = Type.sheetTitle,
                        color = Ledger.Ink,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = body,
                        style = Type.body,
                        color = Ledger.Muted,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DialogActionButton(
                            text = "Cancel",
                            primary = false,
                            danger = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptics.tick()
                                close { currentDismiss() }
                            },
                        )
                        DialogActionButton(
                            text = confirmLabel,
                            primary = true,
                            danger = destructive,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (destructive) haptics.reject() else haptics.confirm()
                                close { currentConfirm() }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogActionButton(
    text: String,
    primary: Boolean,
    danger: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) PaperMotion.BUTTON_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "dialog-button-scale",
    )
    val background by animateColorAsState(
        targetValue = when {
            primary && danger -> Ledger.ClayInk
            primary -> Ledger.Primary
            pressed -> Ledger.Wash
            else -> Color.Transparent
        },
        animationSpec = tween(90),
        label = "dialog-button-background",
    )
    val contentColor = if (primary) Ledger.Paper else Ledger.Ink
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(Radius.button)
            .background(background)
            .then(
                if (primary) {
                    Modifier
                } else {
                    Modifier.border(1.25.dp, Ledger.Ink, Radius.button)
                },
            )
            .clickable(
                interactionSource = interaction,
                indication = FocusRing,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = Type.buttonSmall,
            color = contentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
