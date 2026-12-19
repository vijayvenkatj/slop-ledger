package com.paperledger.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.paperledger.core.data.CsvImport
import com.paperledger.core.data.CsvImportPreview
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.InkRule
import com.paperledger.core.design.KeyValueRow
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.QuietLink
import com.paperledger.core.design.Type
import com.paperledger.core.money.Money
import com.paperledger.app.LedgerActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import com.paperledger.core.date.Dates

/**
 * Import CSV: pick a Paper Ledger CSV export, check every row on the IO thread, preview what
 * would be added (count, dates, money in and out, skipped rows), and only then add the payments.
 * Nothing is ever removed; existing payments stay untouched. Errors are explained inline.
 */
@Composable
fun ImportCsvSheet(
    vm: LedgerActions,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var preview by remember { mutableStateOf<CsvImportPreview?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            loading = true
            preview = null
            failed = false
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
                                if (sb.length > MAX_CSV_CHARS) return@use null
                            }
                            sb.toString()
                        }
                    }.getOrNull()
                }
                preview = when {
                    text == null -> CsvImportPreview(error = "That file couldn't be read, or it is too large to be a Paper Ledger CSV export.")
                    else -> CsvImport.parse(text)
                }
                loading = false
                val p = preview
                if (p != null && p.error == null && !p.isEmpty) haptics.confirm() else haptics.reject()
            }
        }
    }

    val openPicker: () -> Unit = {
        haptics.select()
        picker.launch(
            arrayOf(
                "text/csv",
                "text/comma-separated-values",
                "application/csv",
                "text/plain",
                "application/octet-stream",
            ),
        )
    }

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal) {
        // Scrollable: a preview on a short screen (or large font) must still reach the buttons.
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Label("Import CSV", Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(6.dp))
            Text("Bring payments back in.", style = Type.serifTitleSheet)
            Text(
                text = "Choose a Paper Ledger CSV export. We'll check every row before anything is added; existing payments stay untouched.",
                style = Type.zeroLine.copy(textAlign = TextAlign.Start),
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
            )

            val result = preview
            when {
                result == null -> {
                    Hairline()
                    Text(
                        text = if (loading) "Reading the file…" else "No CSV chosen yet.",
                        style = Type.caption,
                        modifier = Modifier.padding(vertical = 14.dp),
                    )
                }
                result.error != null -> {
                    Hairline()
                    Text(
                        text = result.error.orEmpty(),
                        style = Type.caption.copy(color = Ledger.Accent, fontSize = 13.sp, lineHeight = 19.sp),
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
                else -> {
                    InkRule()
                    KeyValueRow(key = "Payments") {
                        Text("${result.rows.size}", style = Type.kvValue)
                    }
                    KeyValueRow(key = "Dates") {
                        Text(formatImportDates(result.firstDate, result.lastDate), style = Type.kvValue)
                    }
                    if (result.totalIncomePaise > 0L) {
                        KeyValueRow(key = "Money in") {
                            Text(Money.formatRupees(result.totalIncomePaise), style = Type.kvValue)
                        }
                    }
                    if (result.totalExpensePaise > 0L) {
                        KeyValueRow(key = "Money out", showDivider = result.skipped > 0) {
                            Text(Money.formatRupees(result.totalExpensePaise), style = Type.kvValue)
                        }
                    }
                    if (result.skipped > 0) {
                        Text(
                            text = "${result.skipped} ${if (result.skipped == 1) "row" else "rows"} couldn't be read and will be skipped.",
                            style = Type.caption.copy(color = Ledger.Accent, fontSize = 13.sp, lineHeight = 19.sp),
                            modifier = Modifier.padding(top = 10.dp),
                        )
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

            val ready = result != null && result.error == null && !result.isEmpty && !loading
            if (ready && result != null) {
                val n = result.rows.size
                InkButton(
                    text = if (writing) "Importing…" else "Import $n ${if (n == 1) "payment" else "payments"}",
                    enabled = !writing,
                    height = 52.dp,
                    modifier = Modifier.padding(top = 16.dp),
                    onClick = {
                        if (writing) return@InkButton
                        writing = true
                        failed = false
                        vm.importCsv(result.rows) { ok ->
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
                        text = "Couldn't import the CSV. Nothing was changed — your ledger is safe.",
                        style = Type.caption.copy(color = Ledger.Accent, fontSize = 13.sp, lineHeight = 19.sp),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                }
                QuietLink(
                    text = "Choose a different file",
                    onClick = { if (!writing) openPicker() },
                    modifier = Modifier.padding(top = 12.dp),
                )
            } else {
                InkButton(
                    text = "Choose CSV file",
                    enabled = !loading && !writing,
                    height = 52.dp,
                    haptic = { select() },
                    modifier = Modifier.padding(top = 16.dp),
                    onClick = openPicker,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

private const val MAX_CSV_CHARS = 4_000_000

/** "1–17 Dec 2026", "28 Dec 2025 – 3 Jan 2026" or "17 Dec 2026". */
private fun formatImportDates(first: LocalDate?, last: LocalDate?): String {
    if (first == null || last == null) return "—"
    fun full(d: LocalDate) = "${d.dayOfMonth} ${Dates.monthShort(d.monthValue)} ${d.year}"
    fun day(d: LocalDate) = "${d.dayOfMonth} ${Dates.monthShort(d.monthValue)}"
    return when {
        first == last -> full(first)
        first.year == last.year && first.monthValue == last.monthValue -> "${first.dayOfMonth}–${day(last)} ${last.year}"
        first.year == last.year -> "${day(first)} – ${day(last)} ${last.year}"
        else -> "${full(first)} – ${full(last)}"
    }
}
