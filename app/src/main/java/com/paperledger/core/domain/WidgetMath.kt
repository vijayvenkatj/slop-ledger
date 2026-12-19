package com.paperledger.core.domain

import com.paperledger.core.date.Dates
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** The figures the home-screen widget shows, in paise. */
data class WidgetFigures(
    val monthSpentPaise: Long,
    val todaySpentPaise: Long,
    val todayIncomePaise: Long,
    val monthlyBudgetPaise: Long,
) {
    val hasBudget: Boolean get() = monthlyBudgetPaise > 0L

    /** What is left of the monthly budget (negative when over); 0 when no budget is set. */
    val budgetLeftPaise: Long get() = if (hasBudget) monthlyBudgetPaise - monthSpentPaise else 0L
}

/**
 * Pure arithmetic behind the widget, kept apart from Android's RemoteViews plumbing so the unit
 * tests can pin the exact numbers: this month's expenses, today's expenses, today's income and
 * the monthly ceiling. Income never counts as spending.
 */
object WidgetMath {

    fun figures(
        transactions: List<Txn>,
        today: LocalDate,
        monthlyBudgetPaise: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): WidgetFigures {
        val range = MonthMath.monthRange(YearMonth.from(today), zone)
        var monthSpent = 0L
        var todaySpent = 0L
        var todayIncome = 0L
        for (t in transactions) {
            val isExpense = t.type == TxnType.EXPENSE
            if (isExpense && t.timestamp in range) monthSpent += t.amountPaise
            if (Dates.dateOfMillis(t.timestamp, zone) == today) {
                if (isExpense) todaySpent += t.amountPaise
                else if (t.type == TxnType.INCOME) todayIncome += t.amountPaise
            }
        }
        return WidgetFigures(
            monthSpentPaise = monthSpent,
            todaySpentPaise = todaySpent,
            todayIncomePaise = todayIncome,
            monthlyBudgetPaise = monthlyBudgetPaise.coerceAtLeast(0L),
        )
    }
}
