package com.paperledger.ui.settings

import androidx.compose.runtime.Immutable
import com.paperledger.core.domain.Categories
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import java.time.LocalDate
import java.time.YearMonth

@Immutable
data class CategoryItem(
    val id: String,
    val name: String,
    val usage: String,
)

@Immutable
data class CategoriesUiState(
    val expense: List<CategoryItem>,
    val income: List<CategoryItem>,
)

internal fun categoriesUiState(
    snapshot: LedgerSnapshot,
    today: LocalDate,
): CategoriesUiState {
    val monthRange = MonthMath.monthRange(YearMonth.from(today))
    fun build(type: TxnType): List<CategoryItem> = categoriesOfTypeFor(snapshot.categories, type).map { cat ->
        val monthCount = snapshot.transactions.count {
            it.categoryId == cat.id && it.type == type && it.timestamp in monthRange
        }
        val usage = when {
            cat.id == Categories.OTHER && cat.type == TxnType.EXPENSE -> "Where unlabelled payments land"
            cat.id == Categories.INCOME_OTHER && cat.type == TxnType.INCOME -> "Where unlabelled income lands"
            monthCount == 0 -> "No payments this month"
            monthCount == 1 -> "1 payment this month"
            else -> "$monthCount payments this month"
        }
        CategoryItem(id = cat.id, name = cat.name, usage = usage)
    }
    return CategoriesUiState(
        expense = build(TxnType.EXPENSE),
        income = build(TxnType.INCOME),
    )
}
