package com.paperledger.ui.activity

import androidx.compose.runtime.Immutable
import com.paperledger.core.date.Dates
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnFilter
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.displayName
import com.paperledger.core.money.Money
import com.paperledger.ui.sheets.MonthPickerRow
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

@Immutable
data class ActivityControls(
    val visibleMonthIndex: Int,
    val filter: TxnFilter = TxnFilter.ALL,
    val searching: Boolean = false,
    val query: String = "",
    val categoryFilterId: String? = null,
    val dayFilterEpoch: Long? = null,
)

enum class ActivityChipKind { Category, Day }

@Immutable
data class ActivityChip(
    val kind: ActivityChipKind,
    val label: String,
)

@Immutable
data class ActivityRowItem(
    val id: String,
    val title: String,
    val initial: String,
    val meta: String,
    val amountPaise: Long,
    val income: Boolean,
)

@Immutable
data class ActivityDayGroup(
    val epochDay: Long,
    val dayName: String,
    val dateLabel: String,
    val totalPaise: Long,
    val rows: List<ActivityRowItem>,
)

enum class ActivityEmptyKind { None, SearchHint, SearchNoResults, FilterEmpty, MonthEmpty }

@Immutable
data class ActivityUiState(
    val searching: Boolean,
    val matchCountText: String?,
    val visibleMonthIndex: Int,
    val monthLabel: String,
    val canGoNext: Boolean,
    val filter: TxnFilter,
    val summaryAmountPaise: Long,
    val summaryVerb: String,
    val summaryCountText: String,
    val chips: List<ActivityChip>,
    val emptyKind: ActivityEmptyKind,
    val monthEmptyBody: String,
    val canAddPayment: Boolean,
    val groups: List<ActivityDayGroup>,
    val monthOptions: List<MonthPickerRow>,
)

private class MonthTally {
    var expensePaise = 0L
    var expenseCount = 0
    var incomePaise = 0L
    var incomeCount = 0
    val hasPayments: Boolean get() = expenseCount + incomeCount > 0
}

internal fun activityUiState(
    snapshot: LedgerSnapshot,
    today: LocalDate,
    zone: ZoneId,
    controls: ActivityControls,
): ActivityUiState {
    val currentYm = YearMonth.from(today)
    val visibleYm = YearMonth.of(controls.visibleMonthIndex / 12, controls.visibleMonthIndex % 12 + 1)
    val names = snapshot.categories.associate { it.id to it.name }
    val categoryFilterId = controls.categoryFilterId?.takeIf { id -> snapshot.categories.any { it.id == id } }
    val focusDay = controls.dayFilterEpoch?.let { LocalDate.ofEpochDay(it) }
    val monthRange = MonthMath.monthRange(visibleYm, zone)
    val monthTxns = snapshot.transactions.filter { it.timestamp in monthRange }
    val source = if (controls.searching || focusDay != null) snapshot.transactions else monthTxns
    val q = controls.query.trim().lowercase(Locale.ROOT)
    val amountQuery = q.replace(",", "").replace("₹", "").trim()
    val amountSearch = amountQuery.isNotEmpty() && amountQuery.all { it.isDigit() || it == '.' }
    val searched = when {
        !controls.searching -> source
        q.isEmpty() -> emptyList()
        else -> source.filter { t ->
            t.merchant.lowercase(Locale.ROOT).contains(q) ||
                t.note.lowercase(Locale.ROOT).contains(q) ||
                (names[t.categoryId]?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                (amountSearch && Money.formatAmount(t.amountPaise).replace(",", "").contains(amountQuery))
        }
    }
    val visible = searched.filter { t ->
        val typeOk = when (controls.filter) {
            TxnFilter.ALL -> true
            TxnFilter.EXPENSE -> t.type == TxnType.EXPENSE
            TxnFilter.INCOME -> t.type == TxnType.INCOME
        }
        val categoryOk = categoryFilterId == null || t.categoryId == categoryFilterId
        val dayOk = focusDay == null || Dates.dateOfMillis(t.timestamp, zone) == focusDay
        typeOk && categoryOk && dayOk
    }

    var expTotal = 0L
    var expCount = 0
    var incTotal = 0L
    var incCount = 0
    for (t in visible) {
        if (t.type == TxnType.EXPENSE) {
            expTotal += t.amountPaise
            expCount++
        } else {
            incTotal += t.amountPaise
            incCount++
        }
    }
    val showReceived = controls.filter == TxnFilter.INCOME || (expCount == 0 && incCount > 0)
    val summaryAmount = if (showReceived) incTotal else expTotal
    val summaryVerb = if (showReceived) "received" else "spent"
    val summaryCount = if (showReceived) incCount else expCount

    val chips = buildList {
        if (categoryFilterId != null) {
            add(ActivityChip(ActivityChipKind.Category, names[categoryFilterId] ?: "Other"))
        }
        if (controls.dayFilterEpoch != null) {
            val date = LocalDate.ofEpochDay(controls.dayFilterEpoch)
            add(ActivityChip(ActivityChipKind.Day, Dates.formatShort(date, today)))
        }
    }

    val monthHasPayments = monthTxns.isNotEmpty()
    val hasFilters = controls.filter != TxnFilter.ALL || categoryFilterId != null || controls.dayFilterEpoch != null
    val emptyKind = when {
        controls.searching && q.isEmpty() -> ActivityEmptyKind.SearchHint
        controls.searching -> if (visible.isEmpty()) ActivityEmptyKind.SearchNoResults else ActivityEmptyKind.None
        visible.isNotEmpty() -> ActivityEmptyKind.None
        controls.dayFilterEpoch != null || monthHasPayments -> ActivityEmptyKind.FilterEmpty
        else -> ActivityEmptyKind.MonthEmpty
    }
    val futureMonth = visibleYm > currentYm
    val monthEmptyBody = if (futureMonth) {
        "When the month arrives, its days will fill in here."
    } else {
        "No payments were logged in this month."
    }
    val canAddPayment = emptyKind == ActivityEmptyKind.MonthEmpty && visibleYm == currentYm && !hasFilters

    val grouped = visible
        .groupBy { Dates.dateOfMillis(it.timestamp, zone) }
        .entries
        .sortedByDescending { it.key }
    val groups = grouped.map { (date, txns) ->
        val dayName = if (controls.searching) {
            Dates.formatShort(date, today)
        } else {
            when (date) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                else -> Dates.weekdayLong(date)
            }
        }
        val dateLabel = if (controls.searching) "" else Dates.formatShort(date, today)
        val rows = txns.map { t ->
            val title = t.displayName(snapshot.categories)
            ActivityRowItem(
                id = t.id,
                title = title,
                initial = initialOf(title),
                meta = "${names[t.categoryId] ?: "Other"} · ${Dates.formatTime(t.timestamp, zone)}",
                amountPaise = t.amountPaise,
                income = t.type == TxnType.INCOME,
            )
        }
        ActivityDayGroup(
            epochDay = date.toEpochDay(),
            dayName = dayName,
            dateLabel = dateLabel,
            totalPaise = txns.sumOf { it.amountPaise },
            rows = rows,
        )
    }

    val tallies = HashMap<YearMonth, MonthTally>()
    for (t in snapshot.transactions) {
        val ym = YearMonth.from(Dates.dateOfMillis(t.timestamp, zone))
        if (ym > currentYm) continue
        val tally = tallies.getOrPut(ym) { MonthTally() }
        if (t.type == TxnType.INCOME) {
            tally.incomePaise += t.amountPaise
            tally.incomeCount += 1
        } else {
            tally.expensePaise += t.amountPaise
            tally.expenseCount += 1
        }
    }
    val months = buildSet {
        add(currentYm)
        addAll(tallies.keys)
        if (visibleYm <= currentYm) add(visibleYm)
    }.sortedDescending()
    val monthOptions = months.map { ym ->
        val tally = tallies[ym]
        val summary = when {
            tally == null || !tally.hasPayments -> "No payments"
            tally.expenseCount > 0 ->
                "${Money.formatRupees(tally.expensePaise)} spent · ${paymentCount(tally.expenseCount)}"
            else ->
                "${Money.formatRupees(tally.incomePaise)} received · ${paymentCount(tally.incomeCount)}"
        }
        MonthPickerRow(
            year = ym.year,
            month = ym.monthValue,
            label = "${Dates.monthName(ym.monthValue)} ${ym.year}",
            summary = summary,
            hasPayments = tally?.hasPayments == true,
        )
    }

    val matchCountText = if (controls.searching && q.isNotEmpty()) {
        "${visible.size} ${if (visible.size == 1) "match" else "matches"}"
    } else {
        null
    }

    return ActivityUiState(
        searching = controls.searching,
        matchCountText = matchCountText,
        visibleMonthIndex = controls.visibleMonthIndex,
        monthLabel = "${Dates.monthName(visibleYm.monthValue)} ${visibleYm.year}",
        canGoNext = visibleYm < currentYm,
        filter = controls.filter,
        summaryAmountPaise = summaryAmount,
        summaryVerb = summaryVerb,
        summaryCountText = paymentCount(summaryCount),
        chips = chips,
        emptyKind = emptyKind,
        monthEmptyBody = monthEmptyBody,
        canAddPayment = canAddPayment,
        groups = groups,
        monthOptions = monthOptions,
    )
}

private fun paymentCount(count: Int): String = "$count ${if (count == 1) "payment" else "payments"}"

internal fun initialOf(name: String): String =
    name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "·"
