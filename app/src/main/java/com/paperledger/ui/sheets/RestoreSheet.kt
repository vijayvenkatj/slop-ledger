package com.paperledger.ui.sheets

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import com.paperledger.app.LedgerActions
import com.paperledger.core.data.BackupCheck
import com.paperledger.core.data.BackupPlanSettings
import com.paperledger.core.data.Exporter
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.Callout
import com.paperledger.core.designsystem.components.CalloutTone
import com.paperledger.core.designsystem.components.ConfirmDialog
import com.paperledger.core.designsystem.components.DetailRow
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.components.MetaField
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.money.Money
import com.paperledger.ui.ledgerViewModel
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class RestoreSheetViewModel(
    private val actions: LedgerActions,
) : ViewModel() {
    fun restoreBackup(
        backup: LedgerSnapshot,
        plan: BackupPlanSettings?,
        onResult: (Boolean) -> Unit,
    ) = actions.restoreBackup(backup, plan, onResult)
}

@Composable
fun RestoreSheet(
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel { RestoreSheetViewModel(it.actions) }
    RestoreContent(
        viewModel = viewModel,
        onClose = onClose,
        closeSignal = closeSignal,
        onDismissed = onDismissed,
    )
}

@Composable
private fun RestoreContent(
    viewModel: RestoreSheetViewModel,
    onClose: () -> Unit,
    closeSignal: Int,
    onDismissed: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var check by remember { mutableStateOf<BackupCheck?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            loading = true
            check = null
            failed = false
            scope.launch {
                fileName = readBackupDisplayName(context, uri)
                val text = readBackupTextCapped(context, uri, MAX_BACKUP_CHARS)
                check = when {
                    text == null -> BackupCheck.Invalid("That file couldn't be read, or it is too large to be a Paper Ledger backup.")
                    else -> Exporter.parseBackup(text)
                }
                loading = false
                if (check is BackupCheck.Valid) haptics.confirm() else if (check is BackupCheck.Invalid) haptics.reject()
            }
        }
    }

    LaunchedEffect(restored) {
        if (restored) {
            delay(1800)
            onClose()
        }
    }

    val valid = check as? BackupCheck.Valid

    if (showConfirm && valid != null) {
        ConfirmDialog(
            kicker = "Restore backup",
            title = "Restore this backup?",
            body = "This replaces everything in the ledger right now — payments, autopays, labels, rules and budgets. It can't be undone.",
            confirmLabel = "Restore ledger",
            destructive = false,
            onConfirm = {
                showConfirm = false
                writing = true
                failed = false
                viewModel.restoreBackup(valid.snapshot, valid.plan) { ok ->
                    if (ok) {
                        restored = true
                    } else {
                        writing = false
                        failed = true
                        haptics.reject()
                    }
                }
            },
            onDismiss = { showConfirm = false },
        )
    }

    val openPicker: () -> Unit = {
        picker.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
    }

    LedgerSheet(
        title = "Restore a backup",
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        footer = {
            if (!restored) {
                PrimaryButton(
                    text = if (writing) "Restoring…" else "Restore ledger",
                    enabled = valid != null && !writing,
                    onClick = {
                        if (valid != null && !writing) showConfirm = true
                    },
                )
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (restored) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }
                        .padding(top = 18.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LedgerMark(
                        mark = LedgerMarks.Saved,
                        modifier = Modifier.size(width = 96.dp, height = 72.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Ledger restored.",
                        style = Type.sectionTitle.copy(fontSize = 20.sp, lineHeight = 26.sp),
                        color = Ledger.Ink,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Your backup is back.",
                        style = Type.body,
                        color = Ledger.Muted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Text(
                    text = "Choose a Paper Ledger JSON backup (automatic backups are saved as paper-ledger-autobackup.json). Restoring replaces everything in the ledger right now — payments, autopays, labels, rules and budgets.",
                    style = Type.meta,
                    color = Ledger.Muted,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                )
                MetaField(
                    label = "Backup file",
                    value = fileName.orEmpty(),
                    placeholder = if (loading) "Reading the file…" else "Choose a file",
                    onClick = {
                        if (!loading && !writing) openPicker()
                    },
                )
                Spacer(Modifier.height(12.dp))
                when (val result = check) {
                    null -> {
                        Text(
                            text = if (loading) "Reading the file…" else "No backup chosen yet.",
                            style = Type.meta,
                            color = Ledger.Muted,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                    is BackupCheck.Invalid -> {
                        Callout(
                            text = result.reason,
                            tone = CalloutTone.Attention,
                        )
                    }
                    is BackupCheck.Valid -> {
                        ListCard {
                            val details = buildList {
                                add("Payments" to "${result.snapshot.transactions.size}")
                                add("Autopays" to "${result.snapshot.autopays.size}")
                                add("Labels" to "${result.snapshot.categories.size}")
                                add("Merchant rules" to "${result.snapshot.rules.size}")
                                val plan = result.plan
                                if (plan != null) {
                                    add("Budgets" to budgetsSummary(plan))
                                    if (plan.monthlySavingsTargetPaise > 0L) {
                                        add(
                                            "Savings target" to
                                                "${Money.formatRupees(plan.monthlySavingsTargetPaise)} a month",
                                        )
                                    }
                                }
                                add("Saved on" to formatBackupDate(result.exportedAt))
                            }
                            details.forEachIndexed { index, (key, value) ->
                                DetailRow(key = key, value = value)
                                if (index != details.lastIndex) ListDivider(inset = 16.dp, endInset = 16.dp)
                            }
                        }
                    }
                }
                if (failed) {
                    Text(
                        text = "Couldn't restore the backup. Nothing was changed — your ledger is safe.",
                        style = Type.meta,
                        color = Ledger.ClayInk,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                } else if (valid != null) {
                    Text(
                        text = "This replaces what's in the ledger now and can't be undone.",
                        style = Type.meta,
                        color = Ledger.Muted,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

private const val MAX_BACKUP_CHARS = 4_000_000

private suspend fun readBackupDisplayName(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    } ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')

private suspend fun readBackupTextCapped(context: Context, uri: Uri, maxChars: Int): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val sb = StringBuilder()
                val buffer = CharArray(8192)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    sb.append(buffer, 0, count)
                    if (sb.length > maxChars) return@use null
                }
                sb.toString()
            }
        }.getOrNull()
    }

private fun budgetsSummary(plan: BackupPlanSettings): String {
    val parts = buildList {
        if (plan.monthlyBudgetPaise > 0L) add("${Money.formatRupees(plan.monthlyBudgetPaise)} a month")
        val labels = plan.categoryBudgets.size
        if (labels > 0) add("$labels ${if (labels == 1) "label" else "labels"}")
    }
    return if (parts.isEmpty()) "None" else parts.joinToString(" · ")
}

private fun formatBackupDate(iso: String?): String = try {
    if (iso == null) {
        "Unknown date"
    } else {
        OffsetDateTime.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH))
    }
} catch (_: Exception) {
    iso?.take(10) ?: "Unknown date"
}
