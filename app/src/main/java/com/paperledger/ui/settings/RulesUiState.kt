package com.paperledger.ui.settings

import androidx.compose.runtime.Immutable
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType

@Immutable
data class RuleItem(
    val merchantKey: String,
    val name: String,
    val subtitle: String,
)

@Immutable
data class RulesUiState(
    val rules: List<RuleItem>,
    val countLabel: String,
)

internal fun rulesUiState(snapshot: LedgerSnapshot): RulesUiState {
    val sorted = snapshot.rules.sortedWith(
        compareBy({ it.merchantDisplay.lowercase() }, { it.merchantKey }),
    )
    val items = sorted.map { rule ->
        val category = snapshot.categories.firstOrNull { it.id == rule.categoryId }
        val subtitle = when {
            category == null -> "Goes under Other"
            category.type == TxnType.INCOME -> "Goes under ${category.name} · income"
            else -> "Goes under ${category.name}"
        }
        RuleItem(
            merchantKey = rule.merchantKey,
            name = rule.merchantDisplay,
            subtitle = subtitle,
        )
    }
    val noun = if (items.size == 1) "rule" else "rules"
    return RulesUiState(
        rules = items,
        countLabel = "${items.size} $noun remembered",
    )
}
