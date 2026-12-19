package com.paperledger.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import java.util.Locale
import kotlin.math.roundToInt

data class RailAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
fun HeroActionStrip(actions: List<RailAction>, modifier: Modifier = Modifier) {
    val stacked = LocalDensity.current.fontScale >= 1.5f
    val divider = Ledger.Linen.copy(alpha = 0.15f)
    if (stacked) {
        Column(modifier.fillMaxWidth().background(Ledger.Ink)) {
            actions.forEachIndexed { index, action ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(divider))
                }
                StripZone(action, Modifier.fillMaxWidth())
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min).background(Ledger.Ink),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEachIndexed { index, action ->
                if (index > 0) {
                    Box(Modifier.fillMaxHeight().padding(vertical = 18.dp).width(1.dp).background(divider))
                }
                StripZone(action, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StripZone(action: RailAction, modifier: Modifier) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val wash by animateFloatAsState(if (pressed) 0.10f else 0f, tween(90), label = "stripWash")
    Row(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.select()
                action.onClick()
            }
            .padding(6.dp)
            .drawBehind {
                drawRoundRect(
                    color = Ledger.Paper.copy(alpha = wash),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                )
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LedgerIcon(
            icon = action.icon,
            contentDescription = null,
            size = 18.dp,
            tint = Ledger.Paper,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = action.label,
            style = Type.metaStrong.copy(fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
            color = Ledger.Paper,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

enum class PillTone { Ink, Outline, Attention }

@Composable
fun InlinePill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: PillTone = PillTone.Ink,
    small: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) PaperMotion.PILL_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "pill-scale",
    )
    val alpha = animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = tween(90),
        label = "pill-alpha",
    )
    val container = when (tone) {
        PillTone.Ink -> Ledger.Ink
        PillTone.Outline -> Ledger.Paper
        PillTone.Attention -> Ledger.ClaySoft
    }
    val content = when (tone) {
        PillTone.Ink -> Ledger.Paper
        PillTone.Outline -> Ledger.Ink
        PillTone.Attention -> Ledger.ClayInk
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.select()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                }
                .clip(Radius.pill)
                .background(container)
                .then(if (tone == PillTone.Outline) Modifier.border(1.dp, Ledger.Line, Radius.pill) else Modifier)
                .heightIn(min = if (small) 26.dp else 30.dp)
                .padding(horizontal = if (small) 10.dp else 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = if (small) Type.pillLabelSmall else Type.pillLabel,
                color = content,
                maxLines = 1,
            )
        }
    }
}

enum class BadgeTone { Neutral, Attention, Ink }

@Composable
fun Badge(
    text: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Neutral,
    large: Boolean = false,
) {
    val container = when (tone) {
        BadgeTone.Neutral -> Ledger.Wash
        BadgeTone.Attention -> Ledger.ClaySoft
        BadgeTone.Ink -> Ledger.Ink
    }
    val content = when (tone) {
        BadgeTone.Neutral -> Ledger.Muted
        BadgeTone.Attention -> Ledger.ClayInk
        BadgeTone.Ink -> Ledger.Paper
    }
    Box(
        modifier = modifier
            .heightIn(min = if (large) 26.dp else 22.dp)
            .clip(Radius.pill)
            .background(container)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.uppercase(Locale.ROOT),
            style = if (large) Type.badgeLabel.copy(fontSize = 11.sp, lineHeight = 13.sp) else Type.badgeLabel,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false,
    leadingIcon: ImageVector? = null,
    onRemove: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed && enabled) PaperMotion.CHIP_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "chip-scale",
    )
    val alpha = animateFloatAsState(
        targetValue = if (pressed && enabled) 0.88f else 1f,
        animationSpec = tween(90),
        label = "chip-alpha",
    )
    val container by animateColorAsState(
        targetValue = if (selected) Ledger.Ink else Ledger.Paper,
        animationSpec = tween(PaperMotion.COLOR_MS),
        label = "chip-container",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Ledger.Ink else Ledger.Line,
        animationSpec = tween(PaperMotion.COLOR_MS),
        label = "chip-border",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Ledger.Paper else Ledger.Ink,
        animationSpec = tween(PaperMotion.COLOR_MS),
        label = "chip-content",
    )
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptics.select()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = if (enabled) alpha.value else 0.5f
                }
                .heightIn(min = if (small) 32.dp else 36.dp)
                .clip(Radius.pill)
                .background(container)
                .border(1.dp, borderColor, Radius.pill)
                .padding(
                    start = if (small) 12.dp else 14.dp,
                    end = if (onRemove != null) 6.dp else if (small) 12.dp else 14.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (leadingIcon != null) {
                    LedgerIcon(
                        icon = leadingIcon,
                        contentDescription = null,
                        size = 14.dp,
                        tint = contentColor,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = text,
                    style = if (small) Type.chipLabelSmall else Type.chipLabel,
                    color = contentColor,
                    maxLines = 1,
                )
                if (onRemove != null) {
                    Spacer(Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = onRemove,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        LedgerIcon(
                            icon = LedgerIcons.Close,
                            contentDescription = "Remove $text",
                            size = 12.dp,
                            tint = contentColor,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipPicker(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            Chip(
                text = label(option),
                selected = option == selected,
                onClick = { onSelect(option) },
                small = small,
            )
        }
    }
}

@Composable
private fun SegmentOption(
    label: String,
    selected: Boolean,
    style: TextStyle,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val labelColor by animateColorAsState(
        targetValue = if (selected) Ledger.Paper else Ledger.Muted,
        animationSpec = tween(PaperMotion.COLOR_MS),
        label = "segment-label",
    )
    Box(
        modifier = modifier.selectable(
            selected = selected,
            role = Role.Tab,
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = style.copy(color = labelColor),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val shape = RoundedCornerShape(if (small) 10.dp else 14.dp)
    val thumbShape = RoundedCornerShape(if (small) 8.dp else 10.dp)
    val trackHeight = if (small) 30.dp else 40.dp
    val inset = if (small) 3.dp else 4.dp
    val count = options.size.coerceAtLeast(1)
    val clampedIndex = selectedIndex.coerceIn(0, count - 1)
    val labelStyle = if (small) Type.segLabelSmall else Type.segLabel
    val thumb = remember { Animatable(clampedIndex.toFloat()) }
    LaunchedEffect(clampedIndex) {
        thumb.animateTo(clampedIndex.toFloat(), tween(PaperMotion.SEGMENT_MS, easing = FastOutSlowInEasing))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(shape)
                .background(Ledger.Wash)
                .padding(inset),
        ) {
            val segmentWidth = maxWidth / count
            Box(Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset((segmentWidth * thumb.value).roundToPx(), 0) }
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .clip(thumbShape)
                        .background(Ledger.Ink),
                )
                Row(Modifier.fillMaxSize()) {
                    options.forEachIndexed { index, label ->
                        val selected = index == clampedIndex
                        SegmentOption(
                            label = label,
                            selected = selected,
                            style = labelStyle,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = {
                                if (!selected) {
                                    haptics.select()
                                    onSelect(index)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LedgerToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        progress.animateTo(
            targetValue = if (checked) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 620f, visibilityThreshold = 0.001f),
        )
    }
    val trackColor = animateColorAsState(
        targetValue = if (checked) Ledger.Ink else Ledger.LineStrong,
        animationSpec = tween(180),
        label = "toggle-track",
    )
    val knobScale = animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "toggle-knob",
    )
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = null,
                onValueChange = { next ->
                    haptics.toggle(next)
                    onCheckedChange(next)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 26.dp)
                .clip(Radius.pill)
                .drawBehind {
                    drawRoundRect(
                        color = trackColor.value,
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (3.dp.toPx() + 19.dp.toPx() * progress.value).roundToInt(),
                            y = 3.dp.toPx().roundToInt(),
                        )
                    }
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = knobScale.value
                        scaleY = knobScale.value
                    }
                    .clip(CircleShape)
                    .background(Ledger.Paper),
            )
        }
    }
}

@Composable
fun StepArrows(
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    previousEnabled: Boolean = true,
    nextEnabled: Boolean = true,
    previousLabel: String = "Previous month",
    nextLabel: String = "Next month",
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        StepCircle(
            icon = LedgerIcons.ChevronLeft,
            contentDescription = previousLabel,
            enabled = previousEnabled,
            onClick = onPrevious,
        )
        StepCircle(
            icon = LedgerIcons.ChevronRight,
            contentDescription = nextLabel,
            enabled = nextEnabled,
            onClick = onNext,
        )
    }
}

@Composable
private fun StepCircle(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed && enabled) PaperMotion.STEP_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "step-scale",
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = if (enabled) 1f else 0.55f
                }
                .clip(CircleShape)
                .background(Ledger.Paper)
                .border(1.dp, Ledger.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            LedgerIcon(
                icon = icon,
                contentDescription = null,
                size = 17.dp,
                tint = if (enabled) Ledger.Ink else Ledger.Faint,
            )
        }
    }
}

private val MonthPillLabelStyle = Type.bodyStrong.copy(fontSize = 14.sp, lineHeight = 18.sp)

@Composable
fun MonthPickerPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) PaperMotion.PILL_PRESS_SCALE else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "month-pill-scale",
    )
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.select()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .heightIn(min = 38.dp)
                .clip(Radius.pill)
                .background(Ledger.Paper)
                .border(1.dp, Ledger.Line, Radius.pill)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MonthPillLabelStyle,
                color = Ledger.Ink,
                maxLines = 1,
            )
            Spacer(Modifier.width(6.dp))
            LedgerIcon(
                icon = LedgerIcons.ChevronDown,
                contentDescription = null,
                size = 15.dp,
                tint = Ledger.Muted,
            )
        }
    }
}
