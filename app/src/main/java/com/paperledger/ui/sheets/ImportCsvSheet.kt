package com.paperledger.ui.sheets

import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.core.data.CsvImport
import com.paperledger.core.data.CsvImportPreview
import com.paperledger.core.data.CsvImportRow
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.Callout
import com.paperledger.core.designsystem.components.CalloutTone
import com.paperledger.core.designsystem.components.DetailRow
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.components.MetaField
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.money.Money
import com.paperledger.ui.ledgerViewModel
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class ImportCsvSheetViewModel(
    private val actions: LedgerActions,
) : ViewModel() {
    fun importCsv(rows: List<CsvImportRow>, onResult: (Boolean) -> Unit) = actions.importCsv(rows, onResult)
}

@Composable
fun ImportCsvSheet(
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel { ImportCsvSheetViewModel(it.actions) }
    ImportCsvContent(
        viewModel = viewModel,
        onClose = onClose,
        closeSignal = closeSignal,
        onDismissed = onDismissed,
    )
}

@Composable
private fun ImportCsvContent(
    viewModel: ImportCsvSheetViewModel,
    onClose: () -> Unit,
    closeSignal: Int,
    onDismissed: () -> Unit,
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
                fileName = readDisplayName(context, uri)
                val text = readTextCapped(context, uri, MAX_CSV_CHARS)
                preview = when {
                    text == null -> CsvImportPreview(error = "That file couldn't be read, or it is too large to be a Paper Ledger CSV export.")
                    else -> CsvImport.parse(text)
                }
                loading = false
                val parsed = preview
                if (parsed != null && parsed.error == null && !parsed.isEmpty) haptics.confirm() else haptics.reject()
            }
        }
    }

    val openPicker: () -> Unit = {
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

    val result = preview
    val ready = result != null && result.error == null && !result.isEmpty && !loading

    LedgerSheet(
        title = "Import CSV",
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        footer = {
            PrimaryButton(
                text = if (writing) "Importing…" else "Import payments",
                enabled = ready && !writing,
                onClick = {
                    val readyResult = result
                    if (!writing && readyResult != null && readyResult.error == null && !readyResult.isEmpty && !loading) {
                        writing = true
                        failed = false
                        viewModel.importCsv(readyResult.rows) { ok ->
                            if (ok) {
                                onClose()
                            } else {
                                writing = false
                                failed = true
                                haptics.reject()
                            }
                        }
                    }
                },
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "Choose a Paper Ledger CSV export. We'll check every row before anything is added; existing payments stay untouched.",
                style = Type.meta,
                color = Ledger.Muted,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            )
            MetaField(
                label = "CSV file",
                value = fileName.orEmpty(),
                placeholder = if (loading) "Reading the file…" else "Choose a file",
                onClick = {
                    if (!loading && !writing) openPicker()
                },
            )
            Spacer(Modifier.height(12.dp))
            when {
                result == null -> {
                    Text(
                        text = if (loading) "Reading the file…" else "No CSV chosen yet.",
                        style = Type.meta,
                        color = Ledger.Muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                result.error != null -> {
                    Callout(
                        text = result.error.orEmpty(),
                        tone = CalloutTone.Attention,
                    )
                }
                else -> {
                    ListCard {
                        val details = buildList {
                            add("Payments" to "${result.rows.size}")
                            add("Dates" to formatImportDates(result.firstDate, result.lastDate))
                            if (result.totalIncomePaise > 0L) add("Money in" to Money.formatRupees(result.totalIncomePaise))
                            if (result.totalExpensePaise > 0L) add("Money out" to Money.formatRupees(result.totalExpensePaise))
                        }
                        details.forEachIndexed { index, (key, value) ->
                            DetailRow(key = key, value = value)
                            if (index != details.lastIndex) ListDivider(inset = 16.dp, endInset = 16.dp)
                        }
                    }
                    if (result.skipped > 0) {
                        Spacer(Modifier.height(10.dp))
                        Callout(
                            text = "${result.skipped} ${if (result.skipped == 1) "row" else "rows"} couldn't be read and will be skipped.",
                            tone = CalloutTone.Attention,
                        )
                    }
                }
            }
            if (failed) {
                Text(
                    text = "Couldn't import the CSV. Nothing was changed — your ledger is safe.",
                    style = Type.meta,
                    color = Ledger.ClayInk,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

private const val MAX_CSV_CHARS = 4_000_000

private suspend fun readDisplayName(context: android.content.Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    } ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')

private suspend fun readTextCapped(context: android.content.Context, uri: Uri, maxChars: Int): String? =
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

private fun formatImportDates(first: LocalDate?, last: LocalDate?): String {
    if (first == null || last == null) return "—"
    fun full(date: LocalDate) = "${date.dayOfMonth} ${Dates.monthShort(date.monthValue)} ${date.year}"
    fun day(date: LocalDate) = "${date.dayOfMonth} ${Dates.monthShort(date.monthValue)}"
    return when {
        first == last -> full(first)
        first.year == last.year && first.monthValue == last.monthValue -> "${first.dayOfMonth}–${day(last)} ${last.year}"
        first.year == last.year -> "${day(first)} – ${day(last)} ${last.year}"
        else -> "${full(first)} – ${full(last)}"
    }
}
