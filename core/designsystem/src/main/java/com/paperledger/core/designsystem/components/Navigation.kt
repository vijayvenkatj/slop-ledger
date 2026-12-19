package com.paperledger.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.FocusRing
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Type
import com.paperledger.core.design.capped
import com.paperledger.core.design.tap
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import kotlinx.coroutines.flow.collectLatest

data class BottomBarItem(
    val label: String,
    val icon: ImageVector,
)

@Composable
fun BottomBar(
    items: List<BottomBarItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    addContentDescription: String = "Add payment",
) {
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Ledger.Paper)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = Ledger.Line,
                    start = Offset(0f, stroke / 2f),
                    end = Offset(size.width, stroke / 2f),
                    strokeWidth = stroke,
                )
            }
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (index in 0..1) {
                val item = items.getOrNull(index) ?: continue
                BottomBarTab(
                    item = item,
                    active = index == selectedIndex,
                    modifier = Modifier.weight(1f),
                ) { onSelect(index) }
            }
            Box(
                Modifier
                    .width(62.dp)
                    .height(66.dp),
                contentAlignment = Alignment.Center,
            ) {
                BottomBarFab(
                    onAdd = onAdd,
                    contentDescription = addContentDescription,
                )
            }
            for (offset in 0..1) {
                val index = offset + 2
                val item = items.getOrNull(index) ?: continue
                BottomBarTab(
                    item = item,
                    active = index == selectedIndex,
                    modifier = Modifier.weight(1f),
                ) { onSelect(index) }
            }
        }
    }
}

@Composable
private fun BottomBarTab(
    item: BottomBarItem,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val dotScale by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = PaperMotion.dotPop,
        label = "tab-dot",
    )
    val color = if (active) Ledger.Ink else Ledger.Muted
    val labelStyle = Type.tabLabel.capped()
    Box(
        modifier = modifier
            .height(64.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = item.label
                selected = active
            }
            .tap(role = Role.Tab) {
                haptics.select()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            LedgerIcon(
                icon = item.icon,
                contentDescription = null,
                size = 22.dp,
                tint = color,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.label,
                style = labelStyle,
                color = color,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {},
            )
            Spacer(Modifier.height(2.dp))
            Box(
                Modifier
                    .size(4.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                        alpha = dotScale.coerceIn(0f, 1f)
                    }
                    .clip(CircleShape)
                    .background(Ledger.Clay),
            )
        }
    }
}

@Composable
private fun BottomBarFab(
    onAdd: () -> Unit,
    contentDescription: String,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(interaction) {
        interaction.interactions.collectLatest { event ->
            when (event) {
                is PressInteraction.Press -> scale.animateTo(0.94f, PaperMotion.fabPress)
                is PressInteraction.Release, is PressInteraction.Cancel -> scale.animateTo(1f, PaperMotion.fabRelease)
            }
        }
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interaction,
                indication = FocusRing,
                role = Role.Button,
                onClick = {
                    haptics.select()
                    onAdd()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clip(CircleShape)
                .background(Ledger.Primary),
            contentAlignment = Alignment.Center,
        ) {
            LedgerIcon(
                icon = LedgerIcons.Plus,
                contentDescription = null,
                size = 22.dp,
                tint = Ledger.Paper,
            )
        }
    }
}

@Composable
fun IconCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    filled: Boolean = false,
) {
    CircleIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        size = size,
        filled = filled,
        iconSize = if (size <= 36.dp) 17.dp else 18.dp,
    )
}

@Composable
private fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    filled: Boolean = false,
    iconSize: Dp = 18.dp,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = PaperMotion.pressScale,
        label = "circle-button-scale",
    )
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interaction,
                indication = FocusRing,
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
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(if (filled) Ledger.Wash else Ledger.Paper)
                .then(
                    if (filled) {
                        Modifier
                    } else {
                        Modifier.border(1.dp, Ledger.Line, CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            LedgerIcon(
                icon = icon,
                contentDescription = null,
                size = iconSize,
                tint = Ledger.Ink,
            )
        }
    }
}

@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 48.dp)
            .padding(end = if (trailing != null) 16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = Type.pageTitle.capped(),
            color = Ledger.Ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = 20.dp,
                    end = if (trailing != null) 8.dp else 20.dp,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
        )
        if (trailing != null) {
            trailing.invoke(this)
        }
    }
}

@Composable
fun PushedTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 2.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(
            icon = LedgerIcons.ChevronLeft,
            contentDescription = "Back",
            onClick = onBack,
            size = 40.dp,
            iconSize = 19.dp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = Type.pushedTitle.capped(),
            color = Ledger.Ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing.invoke(this)
        }
    }
}

@Composable
fun PushedBottomSpacer() {
    Spacer(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 22.dp),
    )
}
