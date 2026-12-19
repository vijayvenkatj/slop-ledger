package com.paperledger.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.data.Exporter
import com.paperledger.core.design.Dot
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.LocalSnackbar
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.ui.screens.Chevron
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.paperledger.core.data.BackupPlanSettings
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.design.LocalToday

/**
 * Export sheet: CSV for spreadsheets, JSON snapshot for backups.
 * Uses the Storage Access Framework, so no storage permission is ever requested.
 */
@Composable
fun ExportSheet(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val today = LocalToday.current
    val stamp = remember(today) { today.toString() }
    val txnsCount = snapshot.transactions.size
    val nothingToExport = snapshot.transactions.isEmpty() && snapshot.autopays.isEmpty() && snapshot.rules.isEmpty()
    var error by remember { mutableStateOf<String?>(null) }

    // Errors stay inside the sheet: a snackbar in the screen underneath would be hidden by the
    // dialog. The file's text is built on the IO thread only once a destination is chosen, so
    // opening the sheet or recomposing it never serialises a large ledger on the main thread.
    fun write(uri: android.net.Uri, kind: ExportKind, label: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val content = when (kind) {
                        ExportKind.CSV -> Exporter.csv(snapshot)
                        ExportKind.JSON -> Exporter.json(
                            snapshot = snapshot,
                            plan = BackupPlanSettings(
                                settings.monthlyBudgetPaise,
                                settings.categoryBudgets,
                                settings.monthlySavingsTargetPaise,
                            ),
                        )
                    }
                    Exporter.write(context, uri, content)
                }.isSuccess
            }
            if (ok) {
                snackbar.show("$label exported")
                onClose()
            } else {
                error = "Couldn't write that file. Try another location."
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) write(uri, ExportKind.CSV, "CSV")
    }
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) write(uri, ExportKind.JSON, "JSON")
    }

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal, dragWholePanel = true) {
        Label("Export", Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(6.dp))
        Text("Take your ledger with you.", style = Type.serifTitleSheet)
        Text(
            text = if (nothingToExport) "Nothing to export yet — add a payment or an autopay first, then come back."
            else "${txnsCount} ${if (txnsCount == 1) "payment" else "payments"}, ${snapshot.autopays.size} ${if (snapshot.autopays.size == 1) "autopay" else "autopays"} and ${snapshot.rules.size} ${if (snapshot.rules.size == 1) "rule" else "rules"}. No account, no cloud — you choose where the file goes.",
            style = Type.zeroLine.copy(textAlign = TextAlign.Start),
            modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
        )

        Hairline(color = Ledger.Ink.copy(alpha = 0.85f))
        ExportOption(
            title = "CSV",
            kicker = "FOR SPREADSHEETS",
            copy = "One row per payment, with date, amount, category and note.",
            enabled = txnsCount > 0,
            onClick = {
                error = null
                haptics.select()
                csvLauncher.launch("paper-ledger-$stamp.csv")
            },
        )
        ExportOption(
            title = "JSON",
            kicker = "FULL SNAPSHOT",
            copy = "Payments, autopays, labels and rules — everything, with a checksum.",
            enabled = !nothingToExport,
            onClick = {
                error = null
                haptics.select()
                jsonLauncher.launch("paper-ledger-$stamp.json")
            },
        )
        if (error != null) {
            Text(
                text = error ?: "",
                style = Type.caption,
                color = Ledger.Accent,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        Text(
            text = "Files are written only where you point the system picker. Paper Ledger stays offline.",
            style = Type.caption,
            modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
        )
    }
}

/** Hairline ledger row: serif format name, small-caps kicker, caption and a chevron. */
@Composable
private fun ExportOption(
    title: String,
    kicker: String,
    copy: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val content: Color = if (enabled) Ledger.Ink else Ledger.Muted.copy(alpha = 0.6f)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (enabled) Modifier.tap(onClick = onClick) else Modifier)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = title,
                        style = Type.rowAmount.copy(fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
                        color = content,
                    )
                    Spacer(Modifier.width(8.dp))
                    Dot(Ledger.LinkDot, 3.dp, Modifier.padding(bottom = 6.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = kicker,
                        style = Type.micro.copy(letterSpacing = 1.2.sp),
                        color = if (enabled) Ledger.Muted else Ledger.Muted.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(copy, style = Type.caption, color = if (enabled) Ledger.Muted else Ledger.Muted.copy(alpha = 0.6f))
            }
            if (enabled) {
                Spacer(Modifier.width(10.dp))
                Chevron()
            }
        }
        Hairline()
    }
}

/** Which file [ExportSheet] builds once the user has picked where it goes. */
private enum class ExportKind { CSV, JSON }
