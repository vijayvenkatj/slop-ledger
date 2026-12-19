package com.paperledger.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.ConfirmDialog
import com.paperledger.core.designsystem.components.EmptyState
import com.paperledger.core.designsystem.components.InlinePill
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListRow
import com.paperledger.core.designsystem.components.MonogramTile
import com.paperledger.core.designsystem.components.PillTone
import com.paperledger.core.designsystem.components.PushedBottomSpacer
import com.paperledger.core.designsystem.components.PushedTopBar
import com.paperledger.core.designsystem.components.SectionHeader
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.ledgerViewModel

@Composable
fun TrashScreen() {
    val viewModel = ledgerViewModel { TrashViewModel(it.store, it.clock, it.actions) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    TrashContent(
        state = current,
        onRestoreTxn = viewModel::restoreTxn,
        onRestoreAutopay = viewModel::restoreAutopay,
        onClearAll = viewModel::clearAll,
    )
}

@Composable
private fun TrashContent(
    state: TrashUiState,
    onRestoreTxn: (String) -> Unit,
    onRestoreAutopay: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    val navigator = LocalNavigator.current
    var pendingClear by remember { mutableStateOf(false) }

    if (pendingClear) {
        val hasPayments = state.payments.isNotEmpty()
        val hasPlans = state.plans.isNotEmpty()
        val kicker: String
        val title: String
        val body: String
        val confirmLabel: String
        when {
            hasPayments && !hasPlans -> {
                kicker = "Empty deleted payments"
                title = "Delete ${state.payments.size} ${if (state.payments.size == 1) "payment" else "payments"} for good?"
                body = "They leave Recently deleted and can't be restored afterwards. Your active payments are untouched."
                confirmLabel = "Delete for good"
            }
            hasPlans && !hasPayments -> {
                kicker = "Empty deleted plans"
                title = "Delete ${state.plans.size} ${if (state.plans.size == 1) "plan" else "plans"} for good?"
                body = "They leave Recently deleted and can't be restored afterwards. Your active plans are untouched."
                confirmLabel = "Delete for good"
            }
            else -> {
                kicker = "Empty recently deleted"
                title = "Clear all recently deleted?"
                body = "These payments and plans leave Recently deleted and can't be restored afterwards. Your active payments and plans are untouched."
                confirmLabel = "Clear all"
            }
        }
        ConfirmDialog(
            kicker = kicker,
            title = title,
            body = body,
            confirmLabel = confirmLabel,
            onConfirm = {
                pendingClear = false
                onClearAll()
            },
            onDismiss = { pendingClear = false },
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ledger.Linen),
    ) {
        PushedTopBar(
            title = "Recently deleted",
            onBack = navigator::back,
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) {
            if (state.total == 0) {
                item(key = "empty") {
                    EmptyState(
                        title = "Nothing deleted.",
                        body = "When you delete a payment or an autopay, it waits here so you can bring it back.",
                        mark = {
                            LedgerMark(
                                mark = LedgerMarks.Quiet,
                                modifier = Modifier.size(width = 126.dp, height = 78.dp),
                            )
                        },
                        modifier = Modifier.padding(top = 38.dp),
                    )
                }
            } else {
                if (state.payments.isNotEmpty()) {
                    item(key = "payments-header") {
                        SectionHeader(
                            title = "Payments",
                            trailing = {
                                Text(
                                    text = "${state.payments.size}",
                                    style = Type.mono.copy(color = Ledger.Muted),
                                )
                            },
                            modifier = Modifier.padding(top = 10.dp, bottom = 10.dp),
                        )
                    }
                    items(
                        items = state.payments,
                        key = { "txn-${it.id}" },
                    ) { item ->
                        ListCard(
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            ListRow(
                                title = item.title,
                                meta = item.meta,
                                leading = {
                                    MonogramTile(
                                        text = item.title,
                                        size = 36.dp,
                                        muted = true,
                                    )
                                },
                                trailing = {
                                    InlinePill(
                                        text = "Restore",
                                        onClick = { onRestoreTxn(item.id) },
                                        tone = PillTone.Outline,
                                        small = true,
                                    )
                                },
                            )
                        }
                    }
                }
                if (state.plans.isNotEmpty()) {
                    item(key = "plans-header") {
                        SectionHeader(
                            title = "Autopay plans",
                            trailing = {
                                Text(
                                    text = "${state.plans.size}",
                                    style = Type.mono.copy(color = Ledger.Muted),
                                )
                            },
                            modifier = Modifier.padding(top = 20.dp, bottom = 10.dp),
                        )
                    }
                    items(
                        items = state.plans,
                        key = { "plan-${it.id}" },
                    ) { item ->
                        ListCard(
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            ListRow(
                                title = item.title,
                                meta = item.meta,
                                leading = {
                                    MonogramTile(
                                        text = item.title,
                                        size = 36.dp,
                                        muted = true,
                                    )
                                },
                                trailing = {
                                    InlinePill(
                                        text = "Restore",
                                        onClick = { onRestoreAutopay(item.id) },
                                        tone = PillTone.Outline,
                                        small = true,
                                    )
                                },
                            )
                        }
                    }
                }
                item(key = "caption") {
                    Text(
                        text = "Restored payments count towards their month again, and restored plans resume their reminders. Nothing here disappears on its own.",
                        style = Type.meta,
                        color = Ledger.Muted,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                item(key = "clear") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        TextLink(
                            text = "Clear all",
                            onClick = { pendingClear = true },
                            destructive = true,
                        )
                    }
                }
            }
            item(key = "bottom") {
                PushedBottomSpacer()
            }
        }
    }
}
