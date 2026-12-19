package com.paperledger.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import java.time.YearMonth

@Immutable
data class MonthPickerRow(
    val year: Int,
    val month: Int,
    val label: String,
    val summary: String,
    val hasPayments: Boolean,
)

@Composable
fun MonthPickerSheet(
    rows: List<MonthPickerRow>,
    currentYm: YearMonth,
    visibleYm: YearMonth,
    onPick: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHaptics.current
    var chosen by remember { mutableStateOf<YearMonth?>(null) }
    var closeTick by remember { mutableIntStateOf(0) }

    LedgerSheet(
        onDismissRequest = { chosen?.let(onPick) ?: onDismiss() },
        closeSignal = closeTick,
        title = "Jump to a month",
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            rows.forEachIndexed { index, row ->
                val ym = YearMonth.of(row.year, row.month)
                val selected = ym == visibleYm
                val current = ym == currentYm
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(Radius.small)
                        .background(if (selected) Ledger.Wash else Color.Transparent)
                        .tap(role = Role.Button) {
                            haptics.select()
                            chosen = ym
                            closeTick += 1
                        }
                        .semantics { this.selected = selected }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (current) Ledger.Clay else Color.Transparent),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = row.label,
                        style = Type.rowTitle,
                        color = if (row.hasPayments || selected) Ledger.Ink else Ledger.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = row.summary,
                        style = Type.meta,
                        color = Ledger.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                        if (selected) {
                            LedgerIcon(
                                icon = LedgerIcons.Check,
                                contentDescription = null,
                                size = 16.dp,
                                tint = Ledger.Ink,
                            )
                        }
                    }
                }
                if (index < rows.lastIndex) {
                    ListDivider(inset = 16.dp, endInset = 12.dp)
                }
            }
        }
    }
}
