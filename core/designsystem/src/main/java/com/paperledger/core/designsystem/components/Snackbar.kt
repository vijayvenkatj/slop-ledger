package com.paperledger.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Radius
import com.paperledger.core.design.SnackState
import com.paperledger.core.design.SnackbarController
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BoxScope.SnackbarHost(
    controller: SnackbarController,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 96.dp,
) {
    val haptics = LocalHaptics.current
    val accessibility = LocalAccessibilityManager.current
    val snack = controller.current
    var rendered by remember { mutableStateOf<SnackState?>(null) }
    if (snack != null) rendered = snack
    LaunchedEffect(snack?.id) {
        if (snack != null) {
            val hasAction = snack.actionLabel != null && snack.onAction != null
            val base = if (hasAction) 4600L else 2500L
            delay(
                accessibility?.calculateRecommendedTimeoutMillis(
                    originalTimeoutMillis = base,
                    containsIcons = false,
                    containsText = true,
                    containsControls = hasAction,
                ) ?: base,
            )
            if (controller.current?.id == snack.id) controller.dismiss()
        }
    }
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val density = LocalDensity.current
    val dismissThreshold = with(density) { 80.dp.toPx() }
    val offscreen = with(density) { 420.dp.toPx() }
    val rise = with(density) { 12.dp.roundToPx() }
    LaunchedEffect(rendered?.id) {
        offsetX.snapTo(0f)
    }
    Box(
        modifier
            .align(Alignment.BottomCenter)
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = bottomPadding),
    ) {
        AnimatedVisibility(
            visible = snack != null,
            enter = fadeIn(tween(PaperMotion.SNACKBAR_MS)) + slideInVertically(
                animationSpec = tween(PaperMotion.SNACKBAR_MS, easing = FastOutSlowInEasing),
                initialOffsetY = { rise },
            ),
            exit = fadeOut(tween(160)) + slideOutVertically(
                animationSpec = tween(160),
                targetOffsetY = { rise },
            ),
        ) {
            val shown = rendered
            if (shown != null) {
                val hasAction = shown.actionLabel != null && shown.onAction != null
                Row(
                    Modifier
                        .widthIn(max = 366.dp)
                        .fillMaxWidth()
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            dismiss {
                                if (controller.current?.id == shown.id) controller.dismiss()
                                true
                            }
                        }
                        .graphicsLayer { translationX = offsetX.value }
                        .pointerInput(shown.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        if (abs(offsetX.value) > dismissThreshold) {
                                            val direction = if (offsetX.value > 0f) 1f else -1f
                                            offsetX.animateTo(direction * offscreen, tween(160))
                                            if (controller.current?.id == shown.id) controller.dismiss()
                                        } else {
                                            offsetX.animateTo(0f, PaperMotion.pressScale)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { offsetX.animateTo(0f, PaperMotion.pressScale) }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch { offsetX.snapTo(offsetX.value + dragAmount) }
                                },
                            )
                        }
                        .clip(Radius.field)
                        .background(Ledger.Primary)
                        .padding(start = 13.dp, end = if (hasAction) 6.dp else 13.dp)
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = shown.message,
                        style = Type.body.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = Ledger.Paper,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 11.dp),
                    )
                    if (hasAction) {
                        Spacer(Modifier.width(12.dp))
                        Box(
                            Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp)
                                .clip(Radius.thumb)
                                .tap(role = Role.Button) {
                                    haptics.settle()
                                    val action = shown.onAction
                                    controller.dismiss()
                                    action?.invoke()
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = shown.actionLabel.orEmpty(),
                                style = Type.link.copy(color = Ledger.OnInkAction),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
