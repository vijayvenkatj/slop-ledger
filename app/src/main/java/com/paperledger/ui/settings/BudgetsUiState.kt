package com.paperledger.ui.settings

import androidx.compose.runtime.Immutable
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

@Immutable
data class BudgetCategoryItem(
    val id: String,
    val name: String,
    val budgetPaise: Long,
    val hasBudget: Boolean,
    val over: Boolean,
    val fraction: Float,
    val meta: String,
    val leftText: String?,
)

@Immutable
data class BudgetsUiState(
    val monthlyBudgetPaise: Long,
    val hasAnyBudget: Boolean,
    val overallOver: Boolean,
    val overallFraction: Float,
    val overallLeftText: String,
    val overallPercentText: String,
    val categories: List<BudgetCategoryItem>,
    val setCount: Int,
)

internal fun budgetsUiState(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    today: LocalDate,
): BudgetsUiState {
    val ym = YearMonth.from(today)
    val range = MonthMath.monthRange(ym)
    val spentByCategory = snapshot.transactions
        .filter { it.type == TxnType.EXPENSE && it.timestamp in range }
        .groupBy { it.categoryId }
        .mapValues { entry -> entry.value.sumOf { it.amountPaise } }
    val totalSpent = spentByCategory.values.sum()
    val categories = categoriesOfTypeFor(snapshot.categories, TxnType.EXPENSE)
    val monthly = settings.monthlyBudgetPaise.coerceAtLeast(0L)
    val overallOver = monthly > 0L && totalSpent > monthly
    val overallFraction = if (monthly > 0L) (totalSpent.toFloat() / monthly.toFloat()).coerceIn(0f, 1f) else 0f
    val overallLeftText = when {
        monthly <= 0L -> ""
        totalSpent > monthly -> "${Money.formatRupees(totalSpent - monthly)} over"
        else -> "${Money.formatRupees(monthly - totalSpent)} left"
    }
    val overallPercent = if (monthly > 0L) ((totalSpent * 100.0) / monthly).roundToInt() else 0
    val items = categories.map { cat ->
        val budget = (settings.categoryBudgets[cat.id] ?: 0L).coerceAtLeast(0L)
        val spent = spentByCategory[cat.id] ?: 0L
        if (budget > 0L) {
            val over = spent > budget
            val left = if (over) {
                "${Money.formatRupees(spent - budget)} over"
            } else {
                "${Money.formatRupees(budget - spent)} left"
            }
            BudgetCategoryItem(
                id = cat.id,
                name = cat.name,
                budgetPaise = budget,
                hasBudget = true,
                over = over,
                fraction = (spent.toFloat() / budget.toFloat()).coerceIn(0f, 1f),
                meta = "${Money.formatRupees(spent)} of ${Money.formatRupees(budget)} spent",
                leftText = left,
            )
        } else {
            BudgetCategoryItem(
                id = cat.id,
                name = cat.name,
                budgetPaise = 0L,
                hasBudget = false,
                over = false,
                fraction = 0f,
                meta = "No budget set",
                leftText = null,
            )
        }
    }
    val setCount = items.count { it.hasBudget }
    return BudgetsUiState(
        monthlyBudgetPaise = monthly,
        hasAnyBudget = monthly > 0L || setCount > 0,
        overallOver = overallOver,
        overallFraction = overallFraction,
        overallLeftText = overallLeftText,
        overallPercentText = "$overallPercent% used",
        categories = items,
        setCount = setCount,
    )
}
