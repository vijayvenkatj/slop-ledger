package com.paperledger.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.EmptyState
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListRow
import com.paperledger.core.designsystem.components.MonogramTile
import com.paperledger.core.designsystem.components.PushedBottomSpacer
import com.paperledger.core.designsystem.components.PushedTopBar
import com.paperledger.core.designsystem.components.SegmentedControl
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.core.model.TxnType
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.Sheet
import com.paperledger.ui.ledgerViewModel

@Composable
fun CategoriesScreen() {
    val viewModel = ledgerViewModel { CategoriesViewModel(it.store, it.clock) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    CategoriesContent(current)
}

@Composable
private fun CategoriesContent(state: CategoriesUiState) {
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    var selectedKey by rememberSaveable { mutableStateOf(TxnType.EXPENSE.key) }
    val selectedType = TxnType.fromKey(selectedKey)
    val items = if (selectedType == TxnType.EXPENSE) state.expense else state.income
    val addLabel = {
        sheets.open(Sheet.CategoryEditor(categoryId = null, type = selectedType))
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ledger.Linen),
    ) {
        PushedTopBar(
            title = "Categories",
            onBack = navigator::back,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            SegmentedControl(
                options = listOf("Expense", "Income"),
                selectedIndex = if (selectedType == TxnType.EXPENSE) 0 else 1,
                onSelect = { index ->
                    selectedKey = if (index == 0) TxnType.EXPENSE.key else TxnType.INCOME.key
                },
            )
            Spacer(Modifier.height(14.dp))
            if (items.isEmpty()) {
                EmptyState(
                    title = "No labels yet.",
                    body = "Add a label to file your payments your way.",
                    mark = {
                        LedgerMark(
                            mark = LedgerMarks.Quiet,
                            modifier = Modifier.size(width = 126.dp, height = 78.dp),
                        )
                    },
                    actionLabel = "+ Add label",
                    onAction = addLabel,
                    modifier = Modifier.padding(top = 24.dp),
                )
            } else {
                ListCard {
                    items.forEachIndexed { index, item ->
                        ListRow(
                            title = item.name,
                            meta = item.usage,
                            leading = {
                                MonogramTile(
                                    text = item.name,
                                    size = 36.dp,
                                )
                            },
                            trailing = { SettingChevron() },
                            onClick = {
                                sheets.open(Sheet.CategoryEditor(categoryId = item.id, type = selectedType))
                            },
                        )
                        if (index != items.lastIndex) SettingsRowDivider()
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextLink(
                    text = "+ Add label",
                    onClick = addLabel,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            Text(
                text = "The words you file payments under. Rename them, add your own, or remove the ones you never use.",
                style = Type.meta,
                color = Ledger.Muted,
                modifier = Modifier.padding(top = 14.dp),
            )
            PushedBottomSpacer()
        }
    }
}
