package com.paperledger.ui.settings

import androidx.compose.runtime.Immutable
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.date.Dates
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.money.Money
import java.time.LocalDate

@Immutable
data class SettingsUiState(
    val budgetsSummary: String,
    val savingsTargetSummary: String,
    val rulesSummary: String,
    val dailyNudgeTime: String,
    val dailyNudgeEnabled: Boolean,
    val autopayRemindersEnabled: Boolean,
    val hapticsEnabled: Boolean,
    val paymentConfirmationEnabled: Boolean,
    val appLockEnabled: Boolean,
    val exportSummary: String,
    val backupFailed: Boolean,
    val deletedSummary: String,
    val deletedCount: Int,
)

internal fun settingsUiState(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    today: LocalDate,
    deletedCount: Int,
): SettingsUiState {
    val categoryBudgetCount = settings.categoryBudgets.size
    val budgetsSummary = when {
        settings.monthlyBudgetPaise > 0L ->
            "${Money.formatRupees(settings.monthlyBudgetPaise)} a month" +
                if (categoryBudgetCount > 0) " · $categoryBudgetCount ${if (categoryBudgetCount == 1) "label budget" else "label budgets"}" else ""
        categoryBudgetCount > 0 -> "$categoryBudgetCount ${if (categoryBudgetCount == 1) "label budget" else "label budgets"}"
        else -> "None set"
    }
    val savingsTargetSummary = if (settings.monthlySavingsTargetPaise > 0L) {
        "${Money.formatRupees(settings.monthlySavingsTargetPaise)} a month to keep"
    } else {
        "Not set"
    }
    val backupFailed = settings.backupFolderUri != null && settings.backupFailed
    val lastSaved = if (settings.backupLastAt > 0L) {
        Dates.formatContext(settings.backupLastAt, today).lowercase()
    } else {
        null
    }
    val exportSummary = when {
        backupFailed && lastSaved != null -> "Couldn't save · last saved $lastSaved"
        backupFailed -> "Couldn't save · no copy written yet"
        lastSaved != null -> "CSV or JSON · last saved $lastSaved"
        else -> "CSV or JSON · your data, always yours"
    }
    val deletedSummary = when {
        deletedCount == 0 -> "Nothing removed yet"
        deletedCount == 1 -> "1 item to restore"
        else -> "$deletedCount items to restore"
    }
    return SettingsUiState(
        budgetsSummary = budgetsSummary,
        savingsTargetSummary = savingsTargetSummary,
        rulesSummary = "${snapshot.rules.size} remembered",
        dailyNudgeTime = if (settings.dailyReminderEnabled) Dates.formatMinutesOfDay(settings.dailyReminderMinutes) else "Off",
        dailyNudgeEnabled = settings.dailyReminderEnabled,
        autopayRemindersEnabled = settings.autopayRemindersEnabled,
        hapticsEnabled = settings.hapticsEnabled,
        paymentConfirmationEnabled = settings.paymentConfirmationEnabled,
        appLockEnabled = settings.appLockEnabled,
        exportSummary = exportSummary,
        backupFailed = backupFailed,
        deletedSummary = deletedSummary,
        deletedCount = deletedCount,
    )
}
