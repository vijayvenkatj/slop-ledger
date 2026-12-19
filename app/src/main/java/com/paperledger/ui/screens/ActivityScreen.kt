package com.paperledger.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.BackChevronIcon
import com.paperledger.core.design.Dateline
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Monogram
import com.paperledger.core.design.OrnamentRule
import com.paperledger.core.design.OutlineCircle
import com.paperledger.core.design.RowAmount
import com.paperledger.core.design.SansFamily
import com.paperledger.core.design.SearchIcon
import com.paperledger.core.design.SerifFamily
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnFilter
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.displayName
import com.paperledger.core.money.Money
import com.paperledger.ui.Tab
import com.paperledger.ui.TabScaffold
import com.paperledger.ui.rememberNavBarBottom
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.filter
import com.paperledger.ui.LocalTabReselect
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.paperledger.core.design.LocalToday
import com.paperledger.core.design.DownChevronIcon
import com.paperledger.ui.sheets.MonthPickerSheet
import androidx.compose.foundation.layout.heightIn

/** One line of the Activity ledger, already formatted so rows do no work while scrolling. */
private sealed interface ActivityItem {
    val key: String

    data class Day(val label: String) : ActivityItem {
        override val key: String get() = "day:$label"
    }

    data class Row(
        val id: String,
        val name: String,
        val subtitle: String,
        val amount: String,
        val prefix: String,
    ) : ActivityItem {
        override val key: String get() = id
    }
}

private class ActivityFeed(
    val summary: String,
    val items: List<ActivityItem>,
    val empty: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityScreen(
    snapshot: LedgerSnapshot,
    onTab: (Tab) -> Unit,
    onAdd: () -> Unit,
    onOpenReceipt: (String) -> Unit,
    /** One-shot drill-down requests coming from The Month (a category row or a pulse bar). */
    focusCategoryId: String? = null,
    focusMonthInt: Int? = null,
    focusDayEpoch: Long? = null,
    onFocusConsumed: () -> Unit = {},
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    val currentYm = YearMonth.from(today)

    // Saveable so the month, filter and search survive a receipt round-trip, tab switches
    // and rotation. The month is kept as a single Int (year * 12 + monthIndex).
    var visibleMonth by rememberSaveable { mutableStateOf(currentYm.year * 12 + currentYm.monthValue - 1) }
    val visibleYm = YearMonth.of(visibleMonth / 12, visibleMonth % 12 + 1)
    var filterName by rememberSaveable { mutableStateOf(TxnFilter.ALL.name) }
    val filter = TxnFilter.valueOf(filterName)
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    // Active drill-down filters (removable chips beside the All / Expense / Income pills).
    var categoryFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var dayFilterEpoch by rememberSaveable { mutableStateOf<Long?>(null) }

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    // Not saveable: returning to a restored search (after a receipt or a tab switch) keeps
    // the results but does not pop the keyboard on its own.
    var searchFocusPending by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }

    fun closeSearch() {
        searching = false
        searchFocusPending = false
        query = ""
        keyboard?.hide()
        focusManager.clearFocus()
    }

    LaunchedEffect(searching, searchFocusPending) {
        if (searching && searchFocusPending) {
            delay(140)
            searchFocusPending = false
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }
    BackHandler(enabled = searching) { closeSearch() }

    // Filter, search, totals and day grouping happen once per input change — not on every
    // recomposition or scroll frame.
    val q = query.trim().lowercase(Locale.ROOT)
    val feed = remember(
        snapshot.transactions, snapshot.categories, visibleYm, filter, searching, q, today,
        categoryFilterId, dayFilterEpoch,
    ) {
        buildFeed(snapshot, visibleYm, filter, searching, q, today, categoryFilterId, dayFilterEpoch)
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.events.filter { it == Tab.ACTIVITY }.collect {
            // First re-tap closes an open search; the next one returns to the top of the ledger.
            if (searching) closeSearch() else listState.animateScrollToItem(0)
        }
    }

    // Drill-down from The Month: land on the right month, apply the category / day filter and
    // scroll to the top. Consumed once so later visits start from whatever the user left.
    LaunchedEffect(focusCategoryId, focusMonthInt, focusDayEpoch) {
        if (focusCategoryId == null && focusDayEpoch == null) return@LaunchedEffect
        if (focusDayEpoch != null) {
            val date = LocalDate.ofEpochDay(focusDayEpoch)
            dayFilterEpoch = focusDayEpoch
            categoryFilterId = null
            visibleMonth = date.year * 12 + date.monthValue - 1
        } else if (focusCategoryId != null) {
            categoryFilterId = focusCategoryId
            dayFilterEpoch = null
            // The report shows one specific month; land on that month, whatever Activity was
            // browsing before.
            if (focusMonthInt != null) visibleMonth = focusMonthInt
        }
        // Pulse bars and category rows are expense-only: a leftover Income pill would hide them.
        filterName = TxnFilter.ALL.name
        searching = false
        searchFocusPending = false
        query = ""
        keyboard?.hide()
        focusManager.clearFocus()
        listState.scrollToItem(0)
        onFocusConsumed()
    }
    // A deleted label clears its own filter.
    LaunchedEffect(categoryFilterId, snapshot.categories) {
        val id = categoryFilterId
        if (id != null && snapshot.categories.none { it.id == id }) categoryFilterId = null
    }

    TabScaffold {
        // Lazy so only visible days are composed and measured; the tab bar floats above it.
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding(),
            contentPadding = PaddingValues(bottom = 66.dp + 28.dp + rememberNavBarBottom()),
        ) {
            item(key = "header", contentType = "header") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp).padding(top = 6.dp)) {
                    // ---- masthead: label + month switcher (hidden while searching)
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Label("Your money")
                        if (!searching) {
                            MonthSwitcher(
                                ym = visibleYm,
                                current = currentYm,
                                onPickMonth = {
                                    haptics.select()
                                    showMonthPicker = true
                                },
                                onPrev = {
                                    haptics.select()
                                    visibleMonth -= 1
                                    // A different month is a different ledger: start it at the top.
                                    scope.launch { listState.scrollToItem(0) }
                                },
                                onNext = {
                                    if (visibleYm < currentYm) {
                                        haptics.select()
                                        visibleMonth += 1
                                        scope.launch { listState.scrollToItem(0) }
                                    }
                                },
                            )
                        }
                    }

                    if (!searching) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Activity", style = Type.pageTitle)
                            OutlineCircle(
                                onClick = {
                                    searching = true
                                    searchFocusPending = true
                                },
                                contentDescription = "Search payments",
                            ) { SearchIcon() }
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlineCircle(
                                onClick = { closeSearch() },
                                contentDescription = "Close search",
                                align = Alignment.CenterStart,
                            ) { BackChevronIcon() }
                            Spacer(Modifier.width(2.dp))
                            BasicTextField(
                                value = query,
                                onValueChange = { if (it.length <= 60) query = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = SansFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 17.sp,
                                    letterSpacing = (-0.2).sp,
                                    color = Ledger.Ink,
                                ),
                                cursorBrush = SolidColor(Ledger.Accent),
                                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (query.isEmpty()) {
                                            Text(
                                                "Search payments",
                                                style = TextStyle(
                                                    fontFamily = SerifFamily,
                                                    fontStyle = FontStyle.Italic,
                                                    fontSize = 17.sp,
                                                    color = Ledger.Muted.copy(alpha = 0.85f),
                                                ),
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                            if (query.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Clear",
                                    style = Type.kvLink,
                                    modifier = Modifier
                                        .tap { haptics.select(); query = "" }
                                        .padding(6.dp),
                                )
                            }
                        }
                    }

                    // While the search box is still empty there is nothing to total.
                    if (!(searching && q.isEmpty())) {
                        Text(
                            feed.summary,
                            style = Type.tiny.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
                            color = Ledger.Muted,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }

                    // Pills, then the active drill-down chips (tap to clear).
                    FlowRow(
                        Modifier.padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val drilled = categoryFilterId != null || dayFilterEpoch != null
                        TxnFilter.entries.forEach { f ->
                            // While a drill-down chip is active, "All" steps back so only the
                            // active narrowing reads as selected.
                            val active = filter == f && !(f == TxnFilter.ALL && drilled)
                            FilterPill(f.label, active) {
                                haptics.select()
                                if (f == TxnFilter.ALL && drilled) {
                                    categoryFilterId = null
                                    dayFilterEpoch = null
                                }
                                filterName = f.name
                            }
                        }
                        categoryFilterId?.let { id ->
                            val name = snapshot.categories.firstOrNull { it.id == id }?.name
                            if (name != null) {
                                FilterPill("$name  ×", selected = true) {
                                    haptics.select()
                                    categoryFilterId = null
                                }
                            }
                        }
                        dayFilterEpoch?.let { epoch ->
                            val date = LocalDate.ofEpochDay(epoch)
                            FilterPill("${Dates.formatShort(date, today)}  ×", selected = true) {
                                haptics.select()
                                dayFilterEpoch = null
                            }
                        }
                    }
                }
            }

            if (feed.empty) {
                item(key = "empty", contentType = "empty") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 26.dp).padding(top = 46.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        OrnamentRule()
                        Spacer(Modifier.height(20.dp))
                        when {
                            searching && q.isEmpty() -> Text(
                                "Search across every month — merchant, note or category.",
                                style = Type.zeroLine,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            )
                            searching -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Nothing matches yet.", style = Type.zeroTitle.copy(fontSize = 22.sp))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Try a shorter word or a different spelling.",
                                    style = Type.zeroLine,
                                )
                            }
                            categoryFilterId != null || dayFilterEpoch != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Nothing here for this filter.", style = Type.zeroTitle.copy(fontSize = 22.sp))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Tap the chip above to clear it and see every payment again.",
                                    style = Type.zeroLine,
                                )
                            }
                            else -> Text(
                                "Nothing here yet. Your first payment takes two taps.",
                                style = Type.zeroLine,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                        }
                    }
                }
            } else {
                items(
                    items = feed.items,
                    key = { it.key },
                    contentType = { if (it is ActivityItem.Day) "day" else "row" },
                ) { item ->
                    when (item) {
                        is ActivityItem.Day -> Text(
                            text = item.label,
                            style = Type.micro.copy(letterSpacing = 1.2.sp),
                            color = Ledger.Muted,
                            modifier = Modifier
                                .padding(horizontal = 26.dp)
                                .padding(top = 18.dp, bottom = 2.dp),
                        )
                        is ActivityItem.Row -> ActivityRow(
                            item = item,
                            modifier = Modifier.padding(horizontal = 26.dp),
                        ) {
                            haptics.select()
                            onOpenReceipt(item.id)
                        }
                    }
                }
            }
        }
    }

    // "Jump to a month": pick a month from a calm list instead of stepping with the arrows.
    if (showMonthPicker) {
        MonthPickerSheet(
            snapshot = snapshot,
            currentYm = currentYm,
            visibleYm = visibleYm,
            onPick = { ym ->
                showMonthPicker = false
                // A day filter from the old month would be meaningless in the new one.
                dayFilterEpoch = null
                visibleMonth = ym.year * 12 + ym.monthValue - 1
                scope.launch { listState.scrollToItem(0) }
            },
            onDismiss = { showMonthPicker = false },
        )
    }
}

/** Pure, one-pass derivation of the visible Activity list. */
private fun buildFeed(
    snapshot: LedgerSnapshot,
    ym: YearMonth,
    filter: TxnFilter,
    searching: Boolean,
    q: String,
    today: LocalDate,
    categoryFilterId: String?,
    dayFilterEpoch: Long?,
): ActivityFeed {
    val names = snapshot.categories.associate { it.id to it.name }
    val range = MonthMath.monthRange(ym)
    val focusDay = dayFilterEpoch?.let { LocalDate.ofEpochDay(it) }
    val source = if (searching || focusDay != null) snapshot.transactions
    else snapshot.transactions.filter { it.timestamp in range }
    // Amount search: "320" or "1,299" matches the rupee figure of a payment.
    val amountQuery = q.replace(",", "").replace("₹", "").trim()
    val amountSearch = amountQuery.isNotEmpty() && amountQuery.all { it.isDigit() || it == '.' }
    val searched = when {
        !searching -> source
        q.isEmpty() -> emptyList()
        else -> source.filter { t ->
            t.merchant.lowercase(Locale.ROOT).contains(q) ||
                t.note.lowercase(Locale.ROOT).contains(q) ||
                (names[t.categoryId]?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                (amountSearch && Money.formatAmount(t.amountPaise).replace(",", "").contains(amountQuery))
        }
    }
    val visible = searched.filter { t ->
        val typeOk = when (filter) {
            TxnFilter.ALL -> true
            TxnFilter.EXPENSE -> t.type == TxnType.EXPENSE
            TxnFilter.INCOME -> t.type == TxnType.INCOME
        }
        val categoryOk = categoryFilterId == null || t.categoryId == categoryFilterId
        val dayOk = focusDay == null || Dates.dateOfMillis(t.timestamp) == focusDay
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
    val received = "${Money.formatRupees(incTotal)} received  ·  $incCount ${if (incCount == 1) "payment" else "payments"}"
    val spent = "${Money.formatRupees(expTotal)} spent  ·  $expCount ${if (expCount == 1) "payment" else "payments"}"
    // With the All pill, an income-only result (e.g. searching a salary) is described as received.
    val summary = if (filter == TxnFilter.INCOME || (expCount == 0 && incCount > 0)) received else spent
    if (visible.isEmpty()) return ActivityFeed(summary, emptyList(), empty = true)

    val items = ArrayList<ActivityItem>(visible.size + 8)
    val byDay = visible.groupBy { Dates.dateOfMillis(it.timestamp) }.entries.sortedByDescending { it.key }
    for ((date, txns) in byDay) {
        items += ActivityItem.Day(Dates.formatDayHeader(date, today).uppercase(Locale.ROOT))
        for (t in txns) {
            items += ActivityItem.Row(
                id = t.id,
                name = t.displayName(snapshot.categories),
                subtitle = "${names[t.categoryId] ?: "Other"} · ${Dates.formatTime(t.timestamp)}",
                amount = Money.formatAmount(t.amountPaise),
                prefix = if (t.type == TxnType.INCOME) "+" else "",
            )
        }
    }
    return ActivityFeed(summary, items, empty = false)
}

@Composable
private fun MonthSwitcher(
    ym: YearMonth,
    current: YearMonth,
    onPickMonth: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val canNext = ym < current
    val label = if (ym.year == current.year) Dates.monthName(ym.monthValue)
    else "${Dates.monthName(ym.monthValue)} ${ym.year}"
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "‹",
            style = Type.dateline.copy(fontSize = 19.sp, lineHeight = 22.sp),
            color = Ledger.Muted,
            modifier = Modifier.tap { onPrev() }.padding(horizontal = 8.dp, vertical = 4.dp),
        )
        // The month itself is the way into the "Jump to a month" sheet: a 44dp target with a
        // small muted chevron beside the italic dateline.
        Row(
            modifier = Modifier
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(8.dp))
                .tap { onPickMonth() }
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Dateline(label)
            Spacer(Modifier.width(5.dp))
            DownChevronIcon()
        }
        Text(
            "›",
            style = Type.dateline.copy(fontSize = 19.sp, lineHeight = 22.sp),
            color = if (canNext) Ledger.Muted else Ledger.Muted.copy(alpha = 0.3f),
            modifier = Modifier
                .tap(enabled = canNext) { onNext() }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .tap(role = Role.Tab, onClick = onClick)
            .background(if (selected) Ledger.Ink else Color.Transparent)
            .border(1.dp, if (selected) Ledger.Ink else Ledger.Line, RoundedCornerShape(999.dp))
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            style = Type.tiny.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
                lineHeight = 16.sp,
            ),
            color = if (selected) Ledger.Bg else Ledger.Muted,
        )
    }
}

@Composable
private fun ActivityRow(item: ActivityItem.Row, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // [modifier] (the 26dp gutter) wraps both the row and its hairline so dividers stay inset
    // like every other list in the app.
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).tap(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Monogram(item.name, soft = true)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(1.dp))
                Text(item.subtitle, style = Type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            RowAmount(text = item.amount, prefix = item.prefix)
        }
        Hairline()
    }
}
