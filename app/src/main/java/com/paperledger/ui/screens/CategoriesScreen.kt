package com.paperledger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Monogram
import com.paperledger.core.design.QuietLink
import com.paperledger.core.design.SectionHeader
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.Categories
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.Category
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.PushedTopRow
import com.paperledger.ui.Sheet
import com.paperledger.ui.sheets.categoriesOfType
import java.time.YearMonth
import com.paperledger.core.design.LocalToday

@Composable
fun CategoriesScreen(
    snapshot: LedgerSnapshot,
    onBack: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val sheets = LocalSheets.current
    val today = LocalToday.current
    val ym = remember(today) { YearMonth.from(today) }
    val monthRange = remember(ym) { MonthMath.monthRange(ym) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ledger.Bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 26.dp),
    ) {
        PushedTopRow(
            onBack = onBack,
            label = "Labels",
            dateline = "${snapshot.categories.size} total",
            modifier = Modifier.padding(top = 4.dp),
        )
        Text("Categories", style = Type.pageTitle, modifier = Modifier.padding(top = 14.dp))
        Text(
            text = "The words you file payments under. Rename them, add your own, or remove the ones you never use.",
            style = Type.zeroLine.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Start),
            modifier = Modifier.padding(top = 8.dp),
        )

        TxnType.entries.forEach { type ->
            val list = remember(snapshot.categories, type) { categoriesOfType(snapshot.categories, type) }
            SectionHeader(
                left = if (type == TxnType.EXPENSE) "Expense labels" else "Income labels",
                right = "${list.size}",
                topPadding = 22.dp,
            )
            list.forEach { cat ->
                val monthCount = remember(snapshot.transactions, cat.id, type, monthRange) {
                    snapshot.transactions.count {
                        it.categoryId == cat.id && it.type == type && it.timestamp in monthRange
                    }
                }
                CategoryRow(
                    category = cat,
                    monthCount = monthCount,
                    onEdit = {
                        haptics.select()
                        sheets.open(Sheet.CategoryEditor(categoryId = cat.id, type = type))
                    },
                )
            }
            QuietLink(
                text = if (type == TxnType.EXPENSE) "+ Add an expense label" else "+ Add an income label",
                onClick = {
                    haptics.select()
                    sheets.open(Sheet.CategoryEditor(categoryId = null, type = type))
                },
                modifier = Modifier.padding(top = 14.dp).align(Alignment.Start),
            )
        }
        // The bottom bar is persistent: leave room for it under the last row.
        Spacer(Modifier.height(66.dp + 28.dp))
    }
}

@Composable
private fun CategoryRow(category: Category, monthCount: Int, onEdit: () -> Unit) {
    val sub = when {
        category.id == Categories.OTHER && category.type == TxnType.EXPENSE -> "where unlabelled payments land"
        category.id == Categories.INCOME_OTHER && category.type == TxnType.INCOME -> "where unlabelled income lands"
        monthCount == 0 -> "no payments this month"
        monthCount == 1 -> "1 payment this month"
        else -> "$monthCount payments this month"
    }
    Row(
        Modifier.fillMaxWidth().height(56.dp).tap(onClick = onEdit),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Monogram(category.name, soft = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(category.name, style = Type.rowName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text(sub, style = Type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text("edit", style = Type.kvLink)
    }
    Hairline()
}
