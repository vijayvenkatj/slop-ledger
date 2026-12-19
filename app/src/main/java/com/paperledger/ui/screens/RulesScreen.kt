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
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.MerchantRule
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.PushedTopRow
import com.paperledger.ui.Sheet
import com.paperledger.ui.screens.QuietEmptyBlock

@Composable
fun RulesScreen(
    snapshot: LedgerSnapshot,
    onBack: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val sheets = LocalSheets.current
    val rules = remember(snapshot.rules) {
        snapshot.rules.sortedWith(compareBy({ it.merchantDisplay.lowercase() }, { it.merchantKey }))
    }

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
            label = "Merchant rules",
            dateline = "${rules.size} ${if (rules.size == 1) "rule" else "rules"}",
            modifier = Modifier.padding(top = 4.dp),
        )
        Text("Merchant rules", style = Type.pageTitle, modifier = Modifier.padding(top = 14.dp))
        Text(
            text = "Label a payment once and Paper Ledger remembers the merchant. Next time, the right category is already chosen.",
            style = Type.zeroLine.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Start),
            modifier = Modifier.padding(top = 8.dp),
        )

        if (rules.isEmpty()) {
            QuietEmptyBlock(
                title = "Nothing remembered yet.",
                copy = "Change a payment's category — or teach one below — and it will show up here.",
                linkText = "+ Teach a rule",
                onLink = {
                    haptics.select()
                    sheets.open(Sheet.RuleEditor(merchantKey = null))
                },
            )
        } else {
            Spacer(Modifier.height(14.dp))
            Hairline(color = Ledger.Ink.copy(alpha = 0.85f))
            rules.forEach { rule ->
                val category = snapshot.categories.firstOrNull { it.id == rule.categoryId }
                // Rules are learned for income labels too (a salary merchant keeps going under Salary),
                // so an income label is a live rule, just with a different caption.
                val subtitle = when {
                    category == null -> "goes under Other"
                    category.type == com.paperledger.core.model.TxnType.INCOME -> "goes under ${category.name} · income"
                    else -> "goes under ${category.name}"
                }
                RuleRow(
                    rule = rule,
                    subtitle = subtitle,
                    onEdit = {
                        haptics.select()
                        sheets.open(Sheet.RuleEditor(merchantKey = rule.merchantKey))
                    },
                )
            }
            QuietLink(
                text = "+ Teach a rule",
                onClick = {
                    haptics.select()
                    sheets.open(Sheet.RuleEditor(merchantKey = null))
                },
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        // The bottom bar is persistent: leave room for it under the last row.
        Spacer(Modifier.height(66.dp + 28.dp))
    }
}

@Composable
private fun RuleRow(rule: MerchantRule, subtitle: String, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).tap(onClick = onEdit),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Monogram(rule.merchantDisplay)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(rule.merchantDisplay, style = Type.rowName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = Type.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text("edit", style = Type.kvLink)
    }
    Hairline()
}
