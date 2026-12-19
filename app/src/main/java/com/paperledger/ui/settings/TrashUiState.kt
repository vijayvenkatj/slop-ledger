package com.paperledger.ui.settings

import androidx.compose.runtime.Immutable
import com.paperledger.core.date.Dates
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.category
import com.paperledger.core.model.displayName
import com.paperledger.core.money.Money
import java.time.LocalDate
import java.time.ZoneId

@Immutable
data class TrashPaymentItem(
    val id: String,
    val title: String,
    val meta: String,
)

@Immutable
data class TrashPlanItem(
    val id: String,
    val title: String,
    val meta: String,
)

@Immutable
data class TrashUiState(
    val payments: List<TrashPaymentItem>,
    val plans: List<TrashPlanItem>,
    val total: Int,
)

internal fun trashUiState(
    snapshot: LedgerSnapshot,
    deletedTxns: List<Txn>,
    deletedAutopays: List<Autopay>,
    today: LocalDate,
    zone: ZoneId,
): TrashUiState {
    val payments = deletedTxns.map { txn ->
        val name = txn.displayName(snapshot.categories)
        val categoryName = snapshot.category(txn.categoryId)?.name ?: "Other"
        val date = Dates.dateOfMillis(txn.timestamp, zone)
        val amount = Money.formatRupees(txn.amountPaise, plus = txn.type == TxnType.INCOME)
        TrashPaymentItem(
            id = txn.id,
            title = name,
            meta = "$categoryName · ${Dates.formatShort(date, today)} · $amount",
        )
    }
    val plans = deletedAutopays.map { plan ->
        val renews = Dates.ordinal(plan.billingDay.coerceIn(1, 31))
        val amount = Money.formatRupees(plan.amountPaise)
        TrashPlanItem(
            id = plan.id,
            title = plan.name,
            meta = "Monthly plan · renews on the $renews · $amount",
        )
    }
    return TrashUiState(
        payments = payments,
        plans = plans,
        total = payments.size + plans.size,
    )
}
