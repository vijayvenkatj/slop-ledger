package com.paperledger.core.design

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SHEET_COMMIT_FRACTION = 0.28f
private const val SHEET_FLING_FRACTION_PER_SEC = 1.8f

private const val SHEET_HYSTERESIS = 0.06f

@Composable
fun LedgerSheet(
    onDismissRequest: () -> Unit,
    elevated: Boolean = false,
    closeSignal: Int = 0,
    showClose: Boolean = true,
    dragWholePanel: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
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
        val currentOnDismiss by rememberUpdatedState(onDismissRequest)

        val shown = remember { Animatable(0f) }
        val drag = remember { Animatable(0f) }
        var heightPx by remember { mutableIntStateOf(0) }
        var leaving by remember { mutableStateOf(false) }
        var crossed by remember { mutableStateOf(false) }

        fun settle(commit: Boolean, flingVelocity: Float = 0f, gesture: Boolean = false) {
            if (leaving) return
            scope.launch {
                if (commit) {
                    leaving = true
                    if (gesture) haptics.settle()
                    val h = heightPx.coerceAtLeast(1).toFloat()
                    val next = (shown.value - drag.value / h).coerceIn(0f, 1f)
                    shown.snapTo(next)
                    drag.snapTo(0f)
                    if (next > 0f) shown.animateTo(0f, PaperMotion.sheetExit)
                    currentOnDismiss()
                } else {
                    drag.animateTo(0f, PaperMotion.sheetSettle, initialVelocity = flingVelocity)
                }
            }
        }

        LaunchedEffect(Unit) {
            shown.animateTo(1f, PaperMotion.sheetEnter)
        }
        LaunchedEffect(closeSignal) {
            if (closeSignal > 0) settle(commit = true)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PredictiveBackHandler(enabled = !leaving) { events ->
                try {
                    events.collect { event ->
                        val p = PaperMotion.backProgressEase.transform(event.progress.coerceIn(0f, 1f))
                        shown.snapTo(1f - p)
                        if (!crossed && p > SHEET_COMMIT_FRACTION) {
                            crossed = true
                            haptics.threshold()
                        } else if (crossed && p < SHEET_COMMIT_FRACTION - SHEET_HYSTERESIS) {
                            crossed = false
                        }
                    }
                    if (!leaving) {
                        leaving = true
                        haptics.settle()
                        currentOnDismiss()
                    }
                } catch (e: CancellationException) {
                    crossed = false
                    if (!leaving) scope.launch { shown.animateTo(1f, PaperMotion.sheetSettle) }
                    throw e
                }
            }
        } else {
            BackHandler(enabled = !leaving) { settle(commit = true) }
        }

        val dragState = rememberDraggableState { delta ->
            if (!leaving && heightPx > 0) {
                val h = heightPx.toFloat()
                val total = (1f - shown.value) * h + drag.value + delta
                val clamped = if (total < 0f) (total * 0.15f).coerceAtLeast(-h * 0.05f) else total
                scope.launch { drag.snapTo(clamped - (1f - shown.value) * h) }
                val p = (clamped / h).coerceIn(0f, 1f)
                if (!crossed && p > SHEET_COMMIT_FRACTION) {
                    crossed = true
                    haptics.threshold()
                } else if (crossed && p < SHEET_COMMIT_FRACTION - SHEET_HYSTERESIS) {
                    crossed = false
                }
            }
        }
        val dragModifier = Modifier.draggable(
            state = dragState,
            orientation = Orientation.Vertical,
            enabled = !leaving && heightPx > 0,
            onDragStarted = { crossed = false; haptics.handle() },
            onDragStopped = { velocity ->
                val h = heightPx.coerceAtLeast(1).toFloat()
                val p = ((1f - shown.value) * h + drag.value) / h
                val commit = p > SHEET_COMMIT_FRACTION || velocity / h > SHEET_FLING_FRACTION_PER_SEC
                settle(commit = commit, flingVelocity = velocity, gesture = true)
            },
        )

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val h = heightPx.coerceAtLeast(1).toFloat()
                        alpha = (shown.value * (1f - (drag.value / h).coerceIn(0f, 1f))).coerceIn(0f, 1f)
                    }
                    .background(Ledger.Scrim)
                    .tap(role = Role.Button) {
                        haptics.tick()
                        settle(commit = true)
                    },
            )

            val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { heightPx = it.height }
                    .graphicsLayer {
                        translationY = (1f - shown.value) * size.height + drag.value
                    }
                    .then(
                        if (elevated) {
                            Modifier.shadow(
                                elevation = 28.dp,
                                shape = shape,
                                clip = false,
                                ambientColor = Color(0x55281F14),
                                spotColor = Color(0x55281F14),
                            )
                        } else Modifier
                    )
                    .imePadding()
                    .then(if (dragWholePanel) dragModifier else Modifier)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .background(Ledger.Paper, shape)
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 24.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().height(36.dp).then(dragModifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(34.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Ledger.Handle),
                    )
                    if (showClose) {
                        Box(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .size(40.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = "Close" }
                                .tap(role = Role.Button) {
                                    haptics.select()
                                    settle(commit = true)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            CloseIcon()
                        }
                    }
                }
                content()
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    kicker: String? = null,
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
                Modifier.fillMaxSize().padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val f = fraction.value
                            alpha = (1f - f).coerceIn(0f, 1f)
                            val s = 1f - 0.06f * f
                            scaleX = s
                            scaleY = s
                            translationY = 18.dp.toPx() * f
                        }
                        .clip(RoundedCornerShape(26.dp))
                        .background(Ledger.Paper)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                ) {
                    if (kicker != null) {
                        Label(kicker)
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(title, style = Type.zeroTitle.copy(textAlign = TextAlign.Start), color = Ledger.Ink)
                    Spacer(Modifier.height(8.dp))
                    Text(body, style = Type.zeroLine.copy(textAlign = TextAlign.Start), color = Ledger.Muted)
                    Spacer(Modifier.height(20.dp))
                    InkButton(text = confirmLabel, haptic = { reject() }, onClick = { close { currentConfirm() } })
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .tap {
                                haptics.tick()
                                close { currentDismiss() }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Cancel",
                            style = Type.captionLarge.copy(fontWeight = FontWeight.Normal),
                            color = Ledger.Muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

data class SnackState(
    val id: Long,
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

class SnackbarController {
    var current by mutableStateOf<SnackState?>(null)
        private set

    private var nextId = 0L

    fun show(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        nextId += 1
        current = SnackState(nextId, message, actionLabel, onAction)
    }

    fun dismiss() {
        current = null
    }
}

val LocalSnackbar = staticCompositionLocalOf<SnackbarController> { error("SnackbarController not provided") }

@Composable
fun BoxScope.SnackbarHost(
    controller: SnackbarController,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 96.dp,
) {
    val haptics = LocalHaptics.current
    val snack = controller.current
    var rendered by remember { mutableStateOf<SnackState?>(null) }
    if (snack != null) rendered = snack
    LaunchedEffect(snack?.id) {
        if (snack != null) {
            delay(4600)
            if (controller.current?.id == snack.id) controller.dismiss()
        }
    }
    Box(modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding)) {
        AnimatedVisibility(
            visible = snack != null,
            enter = fadeIn(tween(140)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 2 },
        ) {
            val shown = rendered
            if (shown != null) {
                Row(
                    Modifier
                        .widthIn(max = 360.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Ledger.Ink)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = shown.message,
                        style = Type.body.copy(color = Ledger.Paper, fontWeight = FontWeight.Medium, fontSize = 13.sp),
                        modifier = Modifier.weight(1f, fill = false).padding(vertical = 4.dp),
                    )
                    if (shown.actionLabel != null && shown.onAction != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = shown.actionLabel.uppercase(),
                            style = Type.micro.copy(color = Color(0xFFE9B6A2)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .tap {
                                    haptics.select()
                                    val action = shown.onAction
                                    controller.dismiss()
                                    action()
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}
