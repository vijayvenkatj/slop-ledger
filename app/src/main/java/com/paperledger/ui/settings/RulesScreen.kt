package com.paperledger.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.EmptyState
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.components.ListRow
import com.paperledger.core.designsystem.components.PushedBottomSpacer
import com.paperledger.core.designsystem.components.PushedTopBar
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.Sheet
import com.paperledger.ui.ledgerViewModel

@Composable
fun RulesScreen() {
    val viewModel = ledgerViewModel { RulesViewModel(it.store) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    RulesContent(current)
}

@Composable
private fun RulesContent(state: RulesUiState) {
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    val openNew = { sheets.open(Sheet.RuleEditor(merchantKey = null)) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ledger.Linen),
    ) {
        PushedTopBar(
            title = "Merchant rules",
            onBack = navigator::back,
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) {
            if (state.rules.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        title = "No remembered merchants yet.",
                        body = "Change a payment's category — or add one below — and it will show up here.",
                        mark = {
                            LedgerMark(
                                mark = LedgerMarks.Quiet,
                                modifier = Modifier.size(width = 126.dp, height = 78.dp),
                            )
                        },
                        actionLabel = "+ Add a rule",
                        onAction = openNew,
                        modifier = Modifier.padding(top = 38.dp),
                    )
                }
            } else {
                item(key = "meta") {
                    Text(
                        text = state.countLabel,
                        style = Type.meta,
                        color = Ledger.Muted,
                        modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                    )
                }
                item(key = "rules") {
                    ListCard {
                        state.rules.forEachIndexed { index, rule ->
                            if (index > 0) ListDivider(inset = 16.dp)
                            ListRow(
                                title = rule.name,
                                meta = rule.subtitle,
                                trailing = { SettingChevron() },
                                onClick = {
                                    sheets.open(Sheet.RuleEditor(merchantKey = rule.merchantKey))
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                item(key = "add") {
                    Spacer(Modifier.height(4.dp))
                    TextLink(
                        text = "+ Add a rule",
                        onClick = openNew,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            item(key = "bottom") {
                PushedBottomSpacer()
            }
        }
    }
}
