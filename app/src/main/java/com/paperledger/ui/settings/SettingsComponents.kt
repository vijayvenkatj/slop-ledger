package com.paperledger.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.Ledger
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.Category
import com.paperledger.core.model.TxnType

internal fun categoriesOfTypeFor(categories: List<Category>, type: TxnType): List<Category> =
    categories.filter { it.type == type }
        .sortedWith(compareBy({ it.id == Categories.otherFor(type) }, { it.sortOrder }))

@Composable
internal fun SettingChevron(modifier: Modifier = Modifier) {
    LedgerIcon(
        icon = LedgerIcons.ChevronRight,
        contentDescription = null,
        modifier = modifier,
        size = 17.dp,
        tint = Ledger.Muted,
    )
}

@Composable
internal fun SettingsRowDivider() {
    ListDivider(inset = 16.dp, endInset = 16.dp)
}
