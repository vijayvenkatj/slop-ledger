package com.paperledger.ui.activity

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalToday
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.AmountText
import com.paperledger.core.designsystem.components.Chip
import com.paperledger.core.designsystem.components.EmptyState
import com.paperledger.core.designsystem.components.IconCircleButton
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.components.ListRow
import com.paperledger.core.designsystem.components.MonogramTile
import com.paperledger.core.designsystem.components.MonthPickerPill
import com.paperledger.core.designsystem.components.PageHeader
import com.paperledger.core.designsystem.components.RowAmount
import com.paperledger.core.designsystem.components.SearchField
import com.paperledger.core.designsystem.components.SegmentedControl
import com.paperledger.core.designsystem.components.StepArrows
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerIcons
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.core.model.TxnFilter
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.LocalTabBarPadding
import com.paperledger.ui.LocalTabReselect
import com.paperledger.ui.Tab
import com.paperledger.ui.ledgerViewModel
import com.paperledger.ui.sheets.MonthPickerSheet
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

private val SummaryAmountStyle = Type.statValue.copy(fontSize = 20.sp, lineHeight = 25.sp)
private val DayNameStyle = Type.body.copy(fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
private val DayDateStyle = Type.meta.copy(fontSize = 12.5.sp, lineHeight = 19.sp)
private val DayTotalStyle = Type.meta.copy(
    fontSize = 12.5.sp,
    lineHeight = 19.sp,
    fontWeight = FontWeight.SemiBold,
    color = Ledger.Ink,
)

@Composable
fun ActivityScreen() {
    val viewModel = ledgerViewModel { ActivityViewModel(it.store, it.clock) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    val today = LocalToday.current

    var query by rememberSaveable { mutableStateOf("") }
    var searchFocusPending by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val reselect = LocalTabReselect.current

    LaunchedEffect(query) {
        viewModel.setQuery(query)
    }

    LaunchedEffect(current.searching, searchFocusPending) {
        if (current.searching && searchFocusPending) {
            delay(140)
            searchFocusPending = false
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    val closeSearch: () -> Unit = {
        searchFocusPending = false
        query = ""
        viewModel.closeSearch()
        keyboard?.hide()
        focusManager.clearFocus()
    }

    BackHandler(enabled = current.searching) {
        closeSearch()
    }

    val searchingNow by rememberUpdatedState(current.searching)
    LaunchedEffect(reselect) {
        reselect.events.filter { it == Tab.ACTIVITY }.collect {
            if (searchingNow) {
                searchFocusPending = false
                query = ""
                viewModel.closeSearch()
                keyboard?.hide()
                focusManager.clearFocus()
            } else {
                scope.launch { listState.animateScrollToItem(0) }
            }
        }
    }

    val pendingFocus = navigator.pendingActivityFocus
    LaunchedEffect(pendingFocus) {
        if (pendingFocus == null) return@LaunchedEffect
        if (pendingFocus.categoryId == null && pendingFocus.dayEpoch == null) return@LaunchedEffect
        searchFocusPending = false
        query = ""
        keyboard?.hide()
        focusManager.clearFocus()
        viewModel.applyFocus(pendingFocus)
        navigator.consumeActivityFocus()
        listState.scrollToItem(0)
    }

    val currentYm = YearMonth.from(today)
    val visibleYm = YearMonth.of(current.visibleMonthIndex / 12, current.visibleMonthIndex % 12 + 1)
    val clearQuery: () -> Unit = {
        query = ""
        viewModel.clearQuery()
    }
    val scrollTop: () -> Unit = {
        scope.launch { listState.scrollToItem(0) }
    }

    ActivityContent(
        state = current,
        query = query,
        focusRequester = focusRequester,
        listState = listState,
        currentYm = currentYm,
        visibleYm = visibleYm,
        showMonthPicker = showMonthPicker,
        onQueryChange = { value ->
            val clean = value.take(60)
            query = clean
            viewModel.setQuery(clean)
        },
        onOpenSearch = {
            searchFocusPending = true
            viewModel.startSearch()
        },
        onCancelSearch = closeSearch,
        onClearQuery = clearQuery,
        onFilterSelect = viewModel::setFilter,
        onPrevMonth = {
            viewModel.previousMonth()
            scrollTop()
        },
        onNextMonth = {
            if (current.canGoNext) {
                viewModel.nextMonth()
                scrollTop()
            }
        },
        onOpenMonthPicker = { showMonthPicker = true },
        onDismissMonthPicker = { showMonthPicker = false },
        onPickMonth = { ym ->
            showMonthPicker = false
            viewModel.selectMonth(ym.year, ym.monthValue)
            scrollTop()
        },
        onClearChip = { chip ->
            when (chip.kind) {
                ActivityChipKind.Category -> viewModel.clearCategoryFilter()
                ActivityChipKind.Day -> viewModel.clearDayFilter()
            }
        },
        onClearFilter = viewModel::clearFilter,
        onAddPayment = { sheets.openAddPayment(TxnType.EXPENSE) },
        onOpenReceipt = { id -> navigator.openReceipt(id) },
    )
}

@Composable
private fun ActivityContent(
    state: ActivityUiState,
    query: String,
    focusRequester: FocusRequester,
    listState: LazyListState,
    currentYm: YearMonth,
    visibleYm: YearMonth,
    showMonthPicker: Boolean,
    onQueryChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onCancelSearch: () -> Unit,
    onClearQuery: () -> Unit,
    onFilterSelect: (TxnFilter) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenMonthPicker: () -> Unit,
    onDismissMonthPicker: () -> Unit,
    onPickMonth: (YearMonth) -> Unit,
    onClearChip: (ActivityChip) -> Unit,
    onClearFilter: () -> Unit,
    onAddPayment: () -> Unit,
    onOpenReceipt: (String) -> Unit,
) {
    val bottomPadding = LocalTabBarPadding.current + 24.dp

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(Ledger.Linen)
            .imePadding(),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        item(key = "header", contentType = "header") {
            if (state.searching) {
                SearchHeader(
                    query = query,
                    state = state,
                    focusRequester = focusRequester,
                    onQueryChange = onQueryChange,
                    onCancelSearch = onCancelSearch,
                    onClearQuery = onClearQuery,
                )
            } else {
                MonthHeader(
                    state = state,
                    onOpenSearch = onOpenSearch,
                    onPrevMonth = onPrevMonth,
                    onNextMonth = onNextMonth,
                    onOpenMonthPicker = onOpenMonthPicker,
                    onFilterSelect = onFilterSelect,
                    onClearChip = onClearChip,
                )
            }
        }

        when (state.emptyKind) {
            ActivityEmptyKind.SearchHint -> Unit
            ActivityEmptyKind.SearchNoResults -> item(key = "empty", contentType = "empty") {
                ActivityEmptyBlock(
                    title = "No matches.",
                    body = "Try a merchant, a note, a label or an amount.",
                    actionLabel = "Clear search",
                    onAction = onClearQuery,
                )
            }
            ActivityEmptyKind.FilterEmpty -> item(key = "empty", contentType = "empty") {
                ActivityEmptyBlock(
                    title = "Nothing here with that filter.",
                    body = "Try clearing it.",
                    actionLabel = "Clear filter",
                    onAction = onClearFilter,
                )
            }
            ActivityEmptyKind.MonthEmpty -> item(key = "empty", contentType = "empty") {
                ActivityEmptyBlock(
                    title = "A quiet month.",
                    body = state.monthEmptyBody,
                    actionLabel = if (state.canAddPayment) "+ Add a payment" else null,
                    onAction = if (state.canAddPayment) onAddPayment else null,
                )
            }
            ActivityEmptyKind.None -> {
                state.groups.forEach { group ->
                    item(key = "day-head-${group.epochDay}", contentType = "dayhead") {
                        DayHead(group)
                    }
                    item(key = "day-card-${group.epochDay}", contentType = "daycard") {
                        ListCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                            group.rows.forEachIndexed { index, row ->
                                if (index > 0) ListDivider()
                                ListRow(
                                    title = row.title,
                                    meta = row.meta,
                                    leading = { MonogramTile(text = row.initial) },
                                    trailing = {
                                        RowAmount(
                                            paise = row.amountPaise,
                                            income = row.income,
                                        )
                                    },
                                    onClick = { onOpenReceipt(row.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMonthPicker && !state.searching) {
        MonthPickerSheet(
            rows = state.monthOptions,
            currentYm = currentYm,
            visibleYm = visibleYm,
            onPick = onPickMonth,
            onDismiss = onDismissMonthPicker,
        )
    }
}

@Composable
private fun SearchHeader(
    query: String,
    state: ActivityUiState,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onCancelSearch: () -> Unit,
    onClearQuery: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                modifier = Modifier.weight(1f),
                onClear = onClearQuery,
                focusRequester = focusRequester,
            )
            Spacer(Modifier.width(8.dp))
            TextLink(text = "Cancel", onClick = onCancelSearch)
        }
        when {
            state.emptyKind == ActivityEmptyKind.SearchHint -> {
                Text(
                    text = "Search across all months.",
                    style = Type.body.copy(color = Ledger.Muted),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 14.dp),
                )
            }
            state.matchCountText != null -> {
                Text(
                    text = state.matchCountText,
                    style = Type.meta,
                    color = Ledger.Muted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun MonthHeader(
    state: ActivityUiState,
    onOpenSearch: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenMonthPicker: () -> Unit,
    onFilterSelect: (TxnFilter) -> Unit,
    onClearChip: (ActivityChip) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        PageHeader(
            title = "Activity",
            trailing = {
                IconCircleButton(
                    icon = LedgerIcons.Search,
                    contentDescription = "Search payments",
                    onClick = onOpenSearch,
                    size = 40.dp,
                )
            },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MonthPickerPill(
                    text = state.monthLabel,
                    onClick = onOpenMonthPicker,
                )
                StepArrows(
                    onPrevious = onPrevMonth,
                    onNext = onNextMonth,
                    previousEnabled = true,
                    nextEnabled = state.canGoNext,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AmountText(
                        text = Money.formatRupees(state.summaryAmountPaise),
                        style = SummaryAmountStyle,
                        minScale = 0.8f,
                        color = Ledger.Ink,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = state.summaryVerb,
                        style = Type.meta,
                        color = Ledger.Muted,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = state.summaryCountText,
                    style = Type.meta,
                    color = Ledger.Muted,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(13.dp))
            SegmentedControl(
                options = listOf("All", "Expense", "Income"),
                selectedIndex = state.filter.ordinal,
                onSelect = { index -> onFilterSelect(TxnFilter.entries[index]) },
            )
        }
        if (state.chips.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.chips.forEach { chip ->
                    Chip(
                        text = chip.label,
                        selected = true,
                        small = true,
                        leadingIcon = LedgerIcons.Close,
                        role = Role.Button,
                        actionLabel = "remove filter",
                        onClick = { onClearChip(chip) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityEmptyBlock(
    title: String,
    body: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    EmptyState(
        title = title,
        body = body,
        modifier = Modifier.padding(top = 34.dp),
        mark = {
            LedgerMark(
                mark = LedgerMarks.Quiet,
                modifier = Modifier.size(126.dp, 78.dp),
            )
        },
        actionLabel = actionLabel,
        onAction = onAction,
    )
}

@Composable
private fun DayHead(group: ActivityDayGroup) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = group.dayName,
            style = DayNameStyle,
            color = Ledger.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (group.dateLabel.isNotEmpty()) {
            Spacer(Modifier.width(7.dp))
            Text(
                text = group.dateLabel,
                style = DayDateStyle,
                color = Ledger.Muted,
                maxLines = 1,
            )
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(
            text = Money.formatRupees(group.totalPaise),
            style = DayTotalStyle,
            color = Ledger.Ink,
            maxLines = 1,
        )
    }
}
