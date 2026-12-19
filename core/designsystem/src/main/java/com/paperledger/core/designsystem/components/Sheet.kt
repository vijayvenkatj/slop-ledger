package com.paperledger.core.designsystem.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.capped
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import kotlinx.coroutines.CancellationException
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
    title: String? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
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
            onDragStarted = {
                crossed = false
                haptics.handle()
            },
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

            val shape = Radius.sheet
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .then(modifier)
                    .statusBarsPadding()
                    .onSizeChanged { heightPx = it.height }
                    .graphicsLayer {
                        translationY = (1f - shown.value) * size.height + drag.value
                    }
                    .shadow(
                        elevation = if (elevated) 28.dp else 24.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = Color(0x47280C0C),
                        spotColor = Color(0x47280C0C),
                    )
                    .imePadding()
                    .then(if (dragWholePanel) dragModifier else Modifier)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .background(Ledger.Paper, shape)
                    .navigationBarsPadding(),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(15.dp)
                        .then(dragModifier),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        Modifier
                            .padding(top = 9.dp)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Ledger.LineStrong),
                    )
                }
                if (title != null || showClose) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .then(dragModifier)
                            .padding(start = 20.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (title != null) {
                            Text(
                                text = title,
                                style = Type.sheetTitle.capped(),
                                color = Ledger.Ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (showClose) {
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .semantics { contentDescription = "Close" }
                                    .tap(role = Role.Button) {
                                        haptics.select()
                                        settle(commit = true)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Ledger.Wash),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LedgerIcon(
                                        icon = LedgerIcons.Close,
                                        contentDescription = null,
                                        size = 15.dp,
                                        tint = Ledger.Ink,
                                    )
                                }
                            }
                        }
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 20.dp),
                ) {
                    content()
                }
                if (footer != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 10.dp, bottom = 22.dp),
                    ) {
                        footer()
                    }
                } else {
                    Spacer(Modifier.height(22.dp))
                }
            }
        }
    }
}
