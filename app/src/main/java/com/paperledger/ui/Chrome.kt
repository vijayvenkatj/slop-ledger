package com.paperledger.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.BackCircle
import com.paperledger.core.design.Dateline
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.PlusIcon
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

enum class Tab(val route: String, val label: String) {
    HOME("home", "Home"),
    ACTIVITY("activity", "Activity"),
    AUTOPAY("autopay", "Autopay"),
    SETTINGS("settings", "Settings"),
}

/**
 * Re-tapping the active tab asks that tab to scroll back to the top (or, in a search, to close
 * the search first). Events rather than state, so a screen that re-enters composition never
 * replays an old pulse.
 */
class TabReselect {
    private val _events = MutableSharedFlow<Tab>(extraBufferCapacity = 1)
    val events: SharedFlow<Tab> = _events
    fun fire(tab: Tab) {
        _events.tryEmit(tab)
    }
}

val LocalTabReselect = staticCompositionLocalOf<TabReselect> { error("TabReselect not provided") }

@Composable
fun rememberNavBarBottom(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/**
 * Bottom navigation: four text tabs + the ink `+`. Hairline top border, paper background, no
 * icons. Hosted once by LedgerApp so it stays anchored while pushed pages slide over the content.
 */
@Composable
fun BottomBar(active: Tab, onTab: (Tab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHaptics.current
    Column(
        modifier
            .fillMaxWidth()
            .background(Ledger.Bg)
            .navigationBarsPadding(),
    ) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            TabItem("Home", active == Tab.HOME) { haptics.select(); onTab(Tab.HOME) }
            TabItem("Activity", active == Tab.ACTIVITY) { haptics.select(); onTab(Tab.ACTIVITY) }
            Fab(onAdd)
            TabItem("Autopay", active == Tab.AUTOPAY) { haptics.select(); onTab(Tab.AUTOPAY) }
            TabItem("Settings", active == Tab.SETTINGS) { haptics.select(); onTab(Tab.SETTINGS) }
        }
    }
}

@Composable
private fun TabItem(label: String, active: Boolean, onClick: () -> Unit) {
    // Label colour glides; the active dot pops in with a tiny spring overshoot.
    val color by animateColorAsState(
        targetValue = if (active) Ledger.Accent else Ledger.Muted,
        animationSpec = tween(160),
        label = "tab-color",
    )
    val dot by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = PaperMotion.dotPop,
        label = "tab-dot",
    )
    Column(
        modifier = Modifier
            .widthIn(min = 58.dp)
            .height(66.dp)
            .semantics { selected = active }
            .tap(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label.uppercase(),
            style = Type.navTab,
            color = color,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier
                .size(3.5.dp)
                .graphicsLayer {
                    scaleX = dot
                    scaleY = dot
                    alpha = dot.coerceIn(0f, 1f)
                }
                .clip(CircleShape)
                .background(Ledger.Accent),
        )
    }
}

@Composable
private fun Fab(onClick: () -> Unit) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Firm, quick press; a small under-damped release so the button feels alive, never bouncy.
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = if (pressed) PaperMotion.fabPress else PaperMotion.fabRelease,
        label = "fab-scale",
    )
    // 56dp touch target around the 42dp ink disc (the drawn button stays exactly as designed).
    Box(
        modifier = Modifier
            .size(56.dp)
            .semantics { contentDescription = "Add payment" }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.select()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(Ledger.Ink),
            contentAlignment = Alignment.Center,
        ) {
            PlusIcon(Ledger.Bg)
        }
    }
}

/** A tabbed screen: paper underneath; the persistent bottom bar is drawn above the NavHost. */
@Composable
fun TabScaffold(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Ledger.Bg)) {
        content()
    }
}

/** Back circle + centred small-caps label + italic dateline, as on The Month and Receipt. */
@Composable
fun PushedTopRow(onBack: () -> Unit, label: String, dateline: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BackCircle(onBack)
        Spacer(Modifier.width(6.dp))
        Text(
            text = label.uppercase(),
            style = Type.label,
            color = Ledger.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Dateline(dateline)
    }
}
