package com.paperledger.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.data.BackupCheck
import com.paperledger.core.data.Exporter
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.InkRule
import com.paperledger.core.design.KeyValueRow
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.app.LedgerActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.paperledger.core.data.BackupPlanSettings
import com.paperledger.core.money.Money

/**
 * Restore from a JSON backup: pick a file, verify format + checksum, show exactly what is inside,
 * and only then replace the ledger. Errors are explained inline in the sheet.
 */
@Composable
fun RestoreSheet(
    vm: LedgerActions,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var check by remember { mutableStateOf<BackupCheck?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            loading = true
            check = null
            scope.launch {
                fileName = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        }
                    }.getOrNull()
                } ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                            val sb = StringBuilder()
                            val buffer = CharArray(8192)
                            while (true) {
                                val n = reader.read(buffer)
                                if (n < 0) break
                                sb.append(buffer, 0, n)
                                if (sb.length > MAX_BACKUP_CHARS) return@use null
                            }
                            sb.toString()
                        }
                    }.getOrNull()
                }
                check = when {
                    text == null -> BackupCheck.Invalid("That file couldn't be read, or it is too large to be a Paper Ledger backup.")
                    else -> Exporter.parseBackup(text)
                }
                loading = false
                if (check is BackupCheck.Valid) haptics.confirm() else if (check is BackupCheck.Invalid) haptics.reject()
            }
        }
    }

    var failed by remember { mutableStateOf(false) }

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal) {
        // Scrollable: a valid preview on a short screen (or large font) must still reach the buttons.
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Label("Restore backup", Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(6.dp))
        Text("Bring your ledger back.", style = Type.serifTitleSheet)
        Text(
            text = "Choose a Paper Ledger JSON backup (automatic backups are saved as paper-ledger-autobackup.json). Restoring replaces everything in the ledger right now — payments, autopays, labels, rules and budgets.",
            style = Type.zeroLine.copy(textAlign = TextAlign.Start),
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )

        when (val result = check) {
            null -> {
                Hairline()
                Text(
                    text = if (loading) "Reading the file…" else "No backup chosen yet.",
                    style = Type.caption,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            }
            is BackupCheck.Invalid -> {
                Hairline()
                Text(
                    text = result.reason,
                    style = Type.caption.copy(color = Ledger.Accent, fontSize = 13.sp, lineHeight = 19.sp),
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            is BackupCheck.Valid -> {
                InkRule()
                KeyValueRow(key = "Payments") {
                    Text("${result.snapshot.transactions.size}", style = Type.kvValue)
                }
                KeyValueRow(key = "Autopays") {
                    Text("${result.snapshot.autopays.size}", style = Type.kvValue)
                }
                KeyValueRow(key = "Labels") {
                    Text("${result.snapshot.categories.size}", style = Type.kvValue)
                }
                KeyValueRow(key = "Merchant rules") {
                    Text("${result.snapshot.rules.size}", style = Type.kvValue)
                }
                val plan = result.plan
                if (plan != null) {
                    KeyValueRow(key = "Budgets") {
                        Text(budgetsSummary(plan), style = Type.kvValue)
                    }
                    if (plan.monthlySavingsTargetPaise > 0L) {
                        KeyValueRow(key = "Savings target") {
                            Text("${Money.formatRupees(plan.monthlySavingsTargetPaise)} a month", style = Type.kvValue)
                        }
                    }
                }
                KeyValueRow(key = "Saved on", showDivider = false) {
                    Text(formatBackupDate(result.exportedAt), style = Type.kvValue)
                }
            }
        }

        if (fileName != null) {
            Text(
                text = "File · $fileName",
                style = Type.caption.copy(fontSize = 11.5.sp),
                modifier = Modifier.padding(top = 10.dp),
            )
        }

        InkButton(
            text = if (check is BackupCheck.Valid) "Choose a different file" else "Choose backup file",
            enabled = !loading && !writing,
            height = 52.dp,
            haptic = { select() },
            modifier = Modifier.padding(top = 16.dp),
            onClick = {
                haptics.select()
                picker.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
            },
        )

        val valid = check as? BackupCheck.Valid
        if (valid != null) {
            InkButton(
                text = if (writing) "Restoring…" else "Replace ledger",
                enabled = !writing,
                height = 52.dp,
                modifier = Modifier.padding(top = 10.dp),
                onClick = {
                    if (writing) return@InkButton
                    writing = true
                    failed = false
                    vm.restoreBackup(valid.snapshot, valid.plan) { ok ->
                        if (ok) {
                            onClose()
                        } else {
                            writing = false
                            failed = true
                            haptics.reject()
                        }
                    }
                },
            )
            if (failed) {
                Text(
                    text = "Couldn't restore the backup. Nothing was changed — your ledger is safe.",
                    style = Type.caption.copy(color = Ledger.Accent, fontSize = 13.sp, lineHeight = 19.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
            } else {
                Text(
                    text = "This replaces the current ledger and can't be undone.",
                    style = Type.caption,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
                )
            }
        } else {
            Spacer(Modifier.height(8.dp))
        }
        }
    }
}

private const val MAX_BACKUP_CHARS = 4_000_000

private fun budgetsSummary(plan: BackupPlanSettings): String {
    val parts = buildList {
        if (plan.monthlyBudgetPaise > 0L) add("${Money.formatRupees(plan.monthlyBudgetPaise)} a month")
        val labels = plan.categoryBudgets.size
        if (labels > 0) add("$labels ${if (labels == 1) "label" else "labels"}")
    }
    return if (parts.isEmpty()) "None" else parts.joinToString(" · ")
}

private fun formatBackupDate(iso: String?): String = try {
    if (iso == null) "Unknown date"
    else OffsetDateTime.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH))
} catch (_: Exception) {
    iso?.take(10) ?: "Unknown date"
}
