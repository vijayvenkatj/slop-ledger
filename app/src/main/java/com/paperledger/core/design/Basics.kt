package com.paperledger.core.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.haptics.Haptics
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.semantics.disabled
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.TransformOrigin
import com.paperledger.core.money.Money
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.IntOffset

val LocalHaptics = androidx.compose.runtime.staticCompositionLocalOf<Haptics> {
    error("Haptics not provided")
}

/**
 * Paper has no ripples: a tap is acknowledged with haptics and a quiet dim while it is held.
 * The press is collected in a coroutine and the animated alpha is read only inside the layer
 * (draw phase), so pressing never recomposes the row or chip that owns the modifier.
 */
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
                is PressInteraction.Press -> if (enabled) alpha.animateTo(0.56f, tween(90))
                is PressInteraction.Release, is PressInteraction.Cancel -> alpha.animateTo(1f, tween(90))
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

// ------------------------------------------------------------------ text atoms

@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = Ledger.Muted) {
    Text(text.uppercase(), style = Type.label, color = color, modifier = modifier)
}

@Composable
fun Dateline(text: String, modifier: Modifier = Modifier, color: Color = Ledger.Muted) {
    Text(text, style = Type.dateline, color = color, modifier = modifier)
}

@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = Ledger.Line, thickness: Dp = 1.dp) {
    Box(modifier.fillMaxWidth().height(thickness).background(color))
}

/** Full-bleed ink rule (85%) used under the Home hero and at the head of Settings. */
@Composable
fun InkRule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Ledger.Ink.copy(alpha = 0.85f)))
}

// ------------------------------------------------------------------ monogram

@Composable
fun Monogram(
    text: String,
    modifier: Modifier = Modifier,
    soft: Boolean = false,
    muted: Boolean = false,
    size: Dp = 32.dp,
) {
    val letter = text.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "·"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (soft) Ledger.MonoBg else Color.Transparent)
            .border(1.dp, if (soft) Color.Transparent else if (muted) Color(0xFFDCD7CC) else Ledger.MonoBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = Type.caption.copy(
                fontFamily = SerifFamily,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 16.sp,
            ),
            color = if (muted) Ledger.Muted else Ledger.Ink,
        )
    }
}

/**
 * The quiet section ornament above empty states: two short ink hairlines flanking a small
 * terracotta lozenge — an engraved printer's mark that ties every zero state together.
 */
@Composable
fun OrnamentRule(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.width(22.dp).height(1.dp).background(Ledger.Ink.copy(alpha = 0.42f)))
        Box(
            Modifier
                .size(4.5.dp)
                .graphicsLayer { rotationZ = 45f }
                .clip(RoundedCornerShape(0.8.dp))
                .background(Ledger.Accent),
        )
        Box(Modifier.width(22.dp).height(1.dp).background(Ledger.Ink.copy(alpha = 0.42f)))
    }
}

@Composable
fun SectionHeader(
    left: String,
    modifier: Modifier = Modifier,
    right: String? = null,
    rightContent: (@Composable () -> Unit)? = null,
    topPadding: Dp = 20.dp,
) {
    Column(modifier.fillMaxWidth().padding(top = topPadding)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Label(left)
            when {
                rightContent != null -> rightContent()
                // Section metas (counts, sums) speak in the serif italic voice, like a magazine
                // sidebar note set against the sans caps kicker.
                right != null -> Text(
                    text = right,
                    style = Type.caption.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                    color = Ledger.Muted,
                )
            }
        }
        Hairline()
    }
}

// ------------------------------------------------------------------ chips & buttons

/**
 * Pill chip. Selection crossfades its fill, border and label colour, and the chip gives slightly
 * under a finger (press spring) before springing back — no ripple, haptic on tap.
 */
@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(999.dp)
    val scale by animateFloatAsState(
        targetValue = if (pressed) PaperMotion.CHIP_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "chip-scale",
    )
    val container by animateColorAsState(
        targetValue = if (selected) Ledger.Accent else Color.Transparent,
        animationSpec = tween(PaperMotion.COLOR_MS),
        label = "chip-bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Ledger.Accent else Ledger.ChipBorder,
        animationSpec = tween(PaperMotion.COLOR_MS),
        label = "chip-border",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Ledger.Paper else Ledger.Ink,
        animationSpec = tween(PaperMotion.COLOR_MS),
        label = "chip-text",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(container)
            .border(1.dp, borderColor, shape)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Checkbox,
                onClick = {
                    haptics.select()
                    onClick()
                },
            )
            .padding(horizontal = if (small) 11.dp else 12.dp, vertical = if (small) 7.dp else 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Weight stays constant in both states: selection is carried by the crossfading fill,
        // border and label colour, so chips never nudge their neighbours when picked.
        Text(
            text = text,
            style = if (small) Type.chipSmall else Type.chip,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
fun InkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    haptic: Haptics.() -> Unit = { confirm() },
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Big ink buttons barely shrink; they dim and spring back, so the press reads as weight.
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) PaperMotion.BUTTON_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "ink-press",
    )
    val bg by animateColorAsState(
        targetValue = if (enabled) Ledger.Ink else Ledger.SaveDisabled,
        animationSpec = tween(PaperMotion.COLOR_MS),
        label = "ink-bg",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (enabled) haptics.haptic()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.uppercase(),
            style = Type.button.copy(color = if (enabled) Ledger.Bg else Ledger.Paper),
            textAlign = TextAlign.Center,
        )
    }
}

/** Inline ink pill: MARK PAID on due autopays. Drawn compact, with a comfortable touch area around it. */
@Composable
fun InlinePill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) PaperMotion.PILL_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "pill-press",
    )
    Box(
        modifier = modifier
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.confirm()
                onClick()
            }
            .padding(vertical = 8.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(999.dp))
                .background(Ledger.Ink)
                .padding(horizontal = 9.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text.uppercase(),
                style = Type.micro.copy(color = Ledger.Bg),
                maxLines = 1,
            )
        }
    }
}

/** Serif italic accent link with the soft accent underline. */
@Composable
fun QuietLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: Int = 15,
) {
    val haptics = LocalHaptics.current
    Column(
        modifier = modifier
            .width(IntrinsicSize.Max)
            .tap { haptics.select(); onClick() }
            .padding(bottom = 2.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = text,
            style = Type.italic.copy(fontSize = fontSize.sp, lineHeight = (fontSize + 4).sp),
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ledger.AccentLine))
    }
}

@Composable
fun LedgerToggle(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalHaptics.current
    val offset by animateDpAsState(
        targetValue = if (checked) 18.dp else 3.dp,
        animationSpec = tween(180),
        label = "toggle",
    )
    val track by animateColorAsState(
        targetValue = when {
            !enabled -> Ledger.ToggleOff.copy(alpha = 0.6f)
            checked -> Ledger.Accent
            else -> Ledger.ToggleOff
        },
        animationSpec = tween(180),
        label = "toggle-track",
    )
    // The drawn pill stays 38x23dp, flush with the gutter; the touch target around it is 48x44dp.
    Box(
        modifier = modifier
            .offset(x = 5.dp)
            .size(width = 48.dp, height = 44.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    haptics.toggle(it)
                    onChange(it)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 38.dp, height = 23.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(track),
        ) {
            Box(
                Modifier
                    .offset(x = offset, y = 3.dp)
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(Ledger.Paper),
            )
        }
    }
}

// ------------------------------------------------------------------ circles & icons

/**
 * The 34dp outlined circle used for back / search, inside a comfortable touch target.
 * The circle sits flush with [align] inside the 46dp hit box, so the drawn geometry stays exactly
 * where the layout expects it while the tappable area is larger. Pressing scales it slightly
 * and fills it with the soft accent, like a button being pushed into paper.
 */
@Composable
private fun CircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    align: Alignment = Alignment.Center,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "circle-press",
    )
    Box(
        modifier = modifier
            .size(46.dp)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.select()
                    onClick()
                },
            ),
        contentAlignment = align,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(if (pressed) Ledger.AccentSoft else Color.Transparent)
                .border(1.dp, Ledger.MonoBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
fun BackCircle(onClick: () -> Unit, modifier: Modifier = Modifier, contentDescription: String = "Back") {
    CircleButton(
        onClick = onClick,
        modifier = modifier,
        align = Alignment.CenterStart,
        contentDescription = contentDescription,
    ) {
        BackChevronIcon()
    }
}

@Composable
fun OutlineCircle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    align: Alignment = Alignment.CenterEnd,
    content: @Composable () -> Unit,
) {
    CircleButton(
        onClick = onClick,
        modifier = modifier,
        align = align,
        contentDescription = contentDescription,
        content = content,
    )
}

/** Round stepper key (hour / minute / renewal day): a small circle inside a larger touch target. */
@Composable
fun StepKey(
    symbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    touchSize: Dp = 44.dp,
    circleSize: Dp = 32.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) PaperMotion.STEP_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "step-scale",
    )
    val fill by animateColorAsState(
        targetValue = if (pressed) Ledger.AccentSoft else Color.Transparent,
        animationSpec = tween(90),
        label = "step-fill",
    )
    Box(
        modifier = modifier
            .size(touchSize)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(fill)
                .border(1.dp, Ledger.MonoBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(symbol, style = Type.body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), color = Ledger.Ink)
        }
    }
}

/**
 * Compact chevron circle for stepping periods (previous / next month, year). 40dp touch target
 * around a 30dp hairline circle; each step plays the frequent-tick haptic so holding a rhythm
 * feels like turning a well-damped dial.
 */
@Composable
fun StepArrow(
    back: Boolean,
    enabled: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) PaperMotion.STEP_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "arrow-scale",
    )
    val fill by animateColorAsState(
        targetValue = if (pressed && enabled) Ledger.AccentSoft else Color.Transparent,
        animationSpec = tween(90),
        label = "arrow-fill",
    )
    Box(
        modifier = modifier
            .size(40.dp)
            .semantics {
                this.contentDescription = contentDescription
                if (!enabled) disabled()
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.step()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(fill)
                .border(1.dp, if (enabled) Ledger.MonoBorder else Ledger.MonoBorder.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val tint = if (enabled) Ledger.Ink else Ledger.Muted.copy(alpha = 0.38f)
            if (back) BackChevronIcon(color = tint, width = 7.dp, height = 12.dp)
            else NextChevronIcon(color = tint, width = 7.dp, height = 12.dp)
        }
    }
}

@Composable
fun PlusIcon(color: Color = Ledger.Bg, size: Dp = 17.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val stroke = 1.7.dp.toPx()
        drawLine(color, Offset(s * 0.18f, s * 0.5f), Offset(s * 0.82f, s * 0.5f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.5f, s * 0.18f), Offset(s * 0.5f, s * 0.82f), stroke, StrokeCap.Round)
    }
}

@Composable
fun SearchIcon(color: Color = Ledger.Ink, size: Dp = 15.dp) {
    Canvas(Modifier.size(size)) {
        val u = this.size.minDimension / 16f
        val stroke = 1.4.dp.toPx()
        drawCircle(color, radius = 4.6f * u, center = Offset(7f * u, 7f * u), style = Stroke(stroke))
        drawLine(color, Offset(10.6f * u, 10.6f * u), Offset(13.8f * u, 13.8f * u), stroke, StrokeCap.Round)
    }
}

@Composable
fun CloseIcon(color: Color = Ledger.Muted, size: Dp = 11.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val stroke = 1.5.dp.toPx()
        drawLine(color, Offset(s * 0.06f, s * 0.06f), Offset(s * 0.94f, s * 0.94f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.94f, s * 0.06f), Offset(s * 0.06f, s * 0.94f), stroke, StrokeCap.Round)
    }
}

@Composable
fun BackChevronIcon(color: Color = Ledger.Ink, width: Dp = 9.dp, height: Dp = 15.dp) {
    Canvas(Modifier.size(width, height)) {
        val ux = this.size.width / 9f
        val uy = this.size.height / 15f
        val path = Path().apply {
            moveTo(7.6f * ux, 1.4f * uy)
            lineTo(1.6f * ux, 7.5f * uy)
            lineTo(7.6f * ux, 13.6f * uy)
        }
        drawPath(
            path,
            color,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun NextChevronIcon(color: Color = Ledger.Ink, width: Dp = 9.dp, height: Dp = 15.dp) {
    Box(Modifier.graphicsLayer { rotationZ = 180f }) {
        BackChevronIcon(color = color, width = width, height = height)
    }
}

@Composable
fun BackspaceIcon(color: Color = Ledger.Ink) {
    Canvas(Modifier.size(24.dp, 18.dp)) {
        val ux = size.width / 24f
        val uy = size.height / 18f
        fun p(x: Float, y: Float) = Offset(x * ux, y * uy)
        val stroke = 1.5.dp.toPx()
        val outline = Path().apply {
            moveTo(8.2f * ux, 1.6f * uy)
            lineTo(20.4f * ux, 1.6f * uy)
            quadraticTo(22.6f * ux, 1.6f * uy, 22.6f * ux, 3.8f * uy)
            lineTo(22.6f * ux, 14.2f * uy)
            quadraticTo(22.6f * ux, 16f * uy, 20.4f * ux, 16f * uy)
            lineTo(8.2f * ux, 16f * uy)
            lineTo(1.4f * ux, 9f * uy)
            close()
        }
        drawPath(outline, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, p(11.6f, 6.2f), p(16.6f, 11.8f), stroke, StrokeCap.Round)
        drawLine(color, p(16.6f, 6.2f), p(11.6f, 11.8f), stroke, StrokeCap.Round)
    }
}

// ------------------------------------------------------------------ small building blocks

@Composable
fun Dot(color: Color = Ledger.LinkDot, size: Dp = 3.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun VerticalHairline(modifier: Modifier = Modifier, color: Color = Ledger.Line) {
    Box(modifier.width(1.dp).background(color))
}

/** Key–value row used on Receipt and Mark paid. */
@Composable
fun KeyValueRow(
    key: String,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
    value: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(key.uppercase(), style = Type.kvKey)
            Spacer(Modifier.width(16.dp))
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                value()
            }
        }
        if (showDivider) Hairline()
    }
}

/** The quiet REMEMBERED caption. */
@Composable
fun RememberedCaption(
    text: String,
    modifier: Modifier = Modifier,
    alignCenter: Boolean = false,
    showKicker: Boolean = true,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (alignCenter) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showKicker) {
            Text(
                "REMEMBERED",
                style = Type.micro.copy(color = Ledger.Accent),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = Type.caption,
            color = Ledger.Muted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A ranked row with a thin share bar that sweeps out once on appearance: used for "Who you paid"
 * in The Month and The Year. [fraction] is relative to the biggest row (1f = full width).
 */
@Composable
fun RankedBarRow(
    name: String,
    meta: String,
    amount: String,
    fraction: Float,
    isTop: Boolean,
    modifier: Modifier = Modifier,
    enterDelayMs: Int = 0,
) {
    val growth = remember { Animatable(0f) }
    LaunchedEffect(fraction, enterDelayMs) {
        growth.snapTo(0f)
        growth.animateTo(1f, tween(460, delayMillis = enterDelayMs, easing = FastOutSlowInEasing))
    }
    Column(modifier.fillMaxWidth().padding(top = 9.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = name,
                style = Type.body.copy(fontSize = 13.5.sp, letterSpacing = (-0.1).sp),
                modifier = Modifier.weight(1f).alignByBaseline(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = Type.tinyTight.copy(fontWeight = FontWeight.Medium),
                    color = Ledger.Muted,
                    modifier = Modifier.alignByBaseline().padding(end = 10.dp),
                    maxLines = 1,
                )
            }
            Text(
                text = amount,
                style = Type.rowAmount.copy(fontSize = 16.sp, letterSpacing = (-0.2).sp, lineHeight = 20.sp),
                textAlign = TextAlign.End,
                modifier = Modifier.width(84.dp).alignByBaseline(),
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(7.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Ledger.Track),
        ) {
            if (fraction > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                        .height(2.dp)
                        .graphicsLayer {
                            scaleX = growth.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isTop) Ledger.Accent else Ledger.Ink.copy(alpha = 0.78f)),
                )
            }
        }
    }
}

/**
 * "Committed & everyday": how much of the spending came from autopay plans ("committed") versus
 * everything logged by hand ("everyday"). Two figures with a hairline between them and a 2dp
 * split bar underneath — autopay fills from the left in ink, the rest is track. Callers hide
 * this block when nothing was committed.
 */
@Composable
fun CommittedSplit(
    committedPaise: Long,
    everydayPaise: Long,
    percent: Int,
    modifier: Modifier = Modifier,
) {
    val total = committedPaise + everydayPaise
    if (total <= 0L) return
    Column(modifier.fillMaxWidth()) {
        SectionHeader(left = "Committed & everyday", right = "$percent% committed", topPadding = 0.dp)
        Row(
            Modifier.fillMaxWidth().height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("AUTOPAY", style = Type.statKicker, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Money.formatRupees(committedPaise),
                    style = Type.statValue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            VerticalHairline(Modifier.height(40.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("EVERYDAY", style = Type.statKicker, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Money.formatRupees(everydayPaise),
                    style = Type.statValue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val growth = remember { Animatable(0f) }
        val fraction = (committedPaise.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        LaunchedEffect(fraction) {
            growth.snapTo(0f)
            growth.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Ledger.Track),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(2.dp)
                    .graphicsLayer {
                        scaleX = growth.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .clip(RoundedCornerShape(2.dp))
                    .background(Ledger.Ink.copy(alpha = 0.78f)),
            )
        }
    }
}

/**
 * Shared two-or-more option pill (Expense / Income, label type): a 168dp `SegBg` track with a
 * 27dp ink thumb that glides between options over 200ms (no overshoot) while the labels
 * crossfade colour. No ripple; Role.Tab semantics; haptic tick on change.
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 168.dp,
) {
    val haptics = LocalHaptics.current
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier
            .width(width)
            .clip(shape)
            .background(Ledger.SegBg)
            .padding(3.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(27.dp)) {
            val segmentWidth = maxWidth / options.size
            val thumb = remember { Animatable(selectedIndex.toFloat()) }
            LaunchedEffect(selectedIndex) {
                thumb.animateTo(selectedIndex.toFloat(), tween(PaperMotion.SEGMENT_MS, easing = FastOutSlowInEasing))
            }
            Box(
                Modifier
                    .offset { IntOffset((segmentWidth * thumb.value).roundToPx(), 0) }
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(Ledger.Ink),
            )
            Row(Modifier.fillMaxSize()) {
                options.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    val color by animateColorAsState(
                        targetValue = if (selected) Ledger.Bg else Ledger.Muted,
                        animationSpec = tween(PaperMotion.SEGMENT_LABEL_MS),
                        label = "seg-label",
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics { this.selected = selected }
                            .tap(role = Role.Tab) {
                                if (!selected) haptics.select()
                                onSelect(index)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = Type.seg.copy(color = color),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Small muted downward chevron for "tap to choose" labels (e.g. the month in Activity). */
@Composable
fun DownChevronIcon(color: Color = Ledger.Muted, width: Dp = 8.dp, height: Dp = 5.dp) {
    Canvas(Modifier.size(width, height)) {
        val w = size.width
        val h = size.height
        val stroke = 1.3.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.12f, h * 0.2f)
            lineTo(w * 0.5f, h * 0.78f)
            lineTo(w * 0.88f, h * 0.2f)
        }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
