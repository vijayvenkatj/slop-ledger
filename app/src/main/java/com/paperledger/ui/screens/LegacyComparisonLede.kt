package com.paperledger.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import kotlin.math.abs

@Composable
fun ComparisonLede(pct: Int, prevName: String, modifier: Modifier = Modifier) {
    if (pct == 0) {
        Text("Same as $prevName", style = Type.captionLarge, modifier = modifier)
        return
    }
    val down = pct < 0
    Row(modifier) {
        Text(
            text = (if (down) "↓ " else "↑ ") + abs(pct) + "%",
            style = Type.ledeBold,
            color = if (down) Ledger.Accent else Ledger.Ink,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (down) "less than $prevName" else "more than $prevName",
            style = Type.captionLarge,
            color = Ledger.Muted,
            modifier = Modifier.alignByBaseline(),
        )
    }
}
