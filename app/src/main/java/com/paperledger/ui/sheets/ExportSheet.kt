package com.paperledger.ui.sheets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.app.TodayClock
import com.paperledger.core.data.BackupPlanSettings
import com.paperledger.core.data.Exporter
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.LocalSnackbar
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.designsystem.components.Callout
import com.paperledger.core.designsystem.components.CalloutTone
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerToggle
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.ui.ledgerViewModel
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
private data class ExportSheetUiState(
    val snapshot: LedgerSnapshot,
    val plan: BackupPlanSettings,
    val todayStamp: String,
    val txnsCount: Int,
    val jsonEnabled: Boolean,
    val summaryLine: String,
    val backupEnabled: Boolean,
    val folderName: String?,
    val backupFailed: Boolean,
    val backupStateText: String,
    val failureCallout: String?,
    val backupLastAt: Long,
)

private fun exportFolderLabel(uri: String): String {
    val segment = uri.substringAfterLast('/')
    val afterColon = segment.substringAfterLast("%3A", segment)
    val afterSlash = afterColon.substringAfterLast("%2F", afterColon)
    val decoded = afterSlash.replace("%20", " ")
    return decoded.ifBlank { "Chosen folder" }
}

private fun exportSheetUiState(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    today: LocalDate,
): ExportSheetUiState {
    val txnsCount = snapshot.transactions.size
    val autopaysCount = snapshot.autopays.size
    val rulesCount = snapshot.rules.size
    val nothingToExport = txnsCount == 0 && autopaysCount == 0 && rulesCount == 0
    val summaryLine = if (nothingToExport) {
        "Nothing to export yet — add a payment or an autopay first, then come back."
    } else {
        "$txnsCount ${if (txnsCount == 1) "payment" else "payments"}, " +
            "$autopaysCount ${if (autopaysCount == 1) "autopay" else "autopays"} and " +
            "$rulesCount ${if (rulesCount == 1) "rule" else "rules"}. No account, no cloud — you choose where the file goes."
    }
    val folderUri = settings.backupFolderUri
    val backupEnabled = folderUri != null
    val backupFailed = folderUri != null && settings.backupFailed
    val lastSaved = if (settings.backupLastAt > 0L) {
        Dates.formatContext(settings.backupLastAt, today).lowercase()
    } else {
        null
    }
    val backupStateText = when {
        folderUri == null -> "A JSON copy to a folder you pick"
        backupFailed && lastSaved != null -> "Couldn't save · last saved $lastSaved"
        backupFailed -> "Couldn't save · no copy written yet"
        lastSaved != null -> "On · saved $lastSaved"
        else -> "On · saving on every change"
    }
    val failureCallout = when {
        !backupFailed -> null
        lastSaved != null -> "Couldn't save a backup · last saved $lastSaved"
        else -> "Couldn't save a backup · no copy written yet"
    }
    return ExportSheetUiState(
        snapshot = snapshot,
        plan = BackupPlanSettings(
            monthlyBudgetPaise = settings.monthlyBudgetPaise,
            categoryBudgets = settings.categoryBudgets,
            monthlySavingsTargetPaise = settings.monthlySavingsTargetPaise,
        ),
        todayStamp = today.toString(),
        txnsCount = txnsCount,
        jsonEnabled = !nothingToExport,
        summaryLine = summaryLine,
        backupEnabled = backupEnabled,
        folderName = folderUri?.let(::exportFolderLabel),
        backupFailed = backupFailed,
        backupStateText = backupStateText,
        failureCallout = failureCallout,
        backupLastAt = settings.backupLastAt,
    )
}

private class ExportSheetViewModel(
    store: LedgerStore,
    clock: TodayClock,
    private val actions: LedgerActions,
) : ViewModel() {
    val state: StateFlow<ExportSheetUiState?> = combine(
        store.snapshot.filterNotNull(),
        store.settings,
        clock.today,
    ) { snapshot, settings, today ->
        exportSheetUiState(snapshot, settings, today)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setBackupFolder(uri: Uri?) = actions.setBackupFolder(uri)

    fun backupNow() = actions.backupNow()
}

@Composable
fun ExportSheet(
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel { ExportSheetViewModel(it.store, it.clock, it.actions) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    ExportSheetContent(
        state = current,
        viewModel = viewModel,
        onClose = onClose,
        closeSignal = closeSignal,
        onDismissed = onDismissed,
    )
}

@Composable
private fun ExportSheetContent(
    state: ExportSheetUiState,
    viewModel: ExportSheetViewModel,
    onClose: () -> Unit,
    closeSignal: Int,
    onDismissed: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var savedConfirmed by remember { mutableStateOf(false) }
    var backupBaseline by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(state.backupLastAt, state.backupFailed, backupBaseline) {
        val baseline = backupBaseline
        if (baseline != null) {
            if (state.backupFailed) {
                backupBaseline = null
            } else if (state.backupLastAt != baseline) {
                savedConfirmed = true
                backupBaseline = null
            }
        }
    }

    fun write(uri: Uri, kind: ExportKind, label: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val content = when (kind) {
                        ExportKind.CSV -> Exporter.csv(state.snapshot)
                        ExportKind.JSON -> Exporter.json(snapshot = state.snapshot, plan = state.plan)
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
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setBackupFolder(uri)
    }

    LedgerSheet(
        title = "Export & backup",
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        dragWholePanel = true,
        footer = {
            PrimaryButton(
                text = "Back up now",
                enabled = state.backupEnabled,
                onClick = {
                    backupBaseline = state.backupLastAt
                    viewModel.backupNow()
                },
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (savedConfirmed) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LedgerMark(
                        mark = LedgerMarks.Saved,
                        modifier = Modifier.size(width = 48.dp, height = 36.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Backup saved",
                        style = Type.metaStrong,
                        color = Ledger.Ink,
                    )
                }
            }
            Text(
                text = state.summaryLine,
                style = Type.meta,
                color = Ledger.Muted,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            )
            ListCard {
                ExportOptionRow(
                    title = "Export CSV",
                    copy = "One row per payment, with date, amount, category and note.",
                    enabled = state.txnsCount > 0,
                    onClick = {
                        error = null
                        csvLauncher.launch("paper-ledger-${state.todayStamp}.csv")
                    },
                )
                ListDivider(inset = 16.dp, endInset = 16.dp)
                ExportOptionRow(
                    title = "Export JSON snapshot",
                    copy = "Payments, autopays, labels and rules — everything, with a checksum.",
                    enabled = state.jsonEnabled,
                    onClick = {
                        error = null
                        jsonLauncher.launch("paper-ledger-${state.todayStamp}.json")
                    },
                )
            }
            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    style = Type.meta,
                    color = Ledger.ClayInk,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Label(
                text = "Automatic backup",
                modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(Radius.field)
                    .background(Ledger.Wash)
                    .padding(14.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Automatic backup",
                            style = Type.bodyStrong,
                            color = Ledger.Ink,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = state.backupStateText,
                            style = Type.meta,
                            color = Ledger.Muted,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    LedgerToggle(
                        checked = state.backupEnabled,
                        onCheckedChange = { on ->
                            if (on) {
                                folderLauncher.launch(null)
                            } else {
                                viewModel.setBackupFolder(null)
                            }
                        },
                        contentDescription = "Automatic backup",
                    )
                }
                if (state.folderName != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Folder · ${state.folderName}",
                        style = Type.meta,
                        color = Ledger.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val failure = state.failureCallout
                if (failure != null) {
                    Spacer(Modifier.height(10.dp))
                    Callout(
                        text = failure,
                        tone = CalloutTone.Attention,
                        actionLabel = "Choose folder",
                        onAction = {
                            folderLauncher.launch(null)
                        },
                    )
                } else {
                    Spacer(Modifier.height(2.dp))
                    TextLink(
                        text = if (state.backupEnabled) "Change folder" else "Choose folder",
                        onClick = {
                            folderLauncher.launch(null)
                        },
                    )
                }
            }
            Text(
                text = "Files are written only where you point the system picker. Paper Ledger stays offline.",
                style = Type.meta,
                color = Ledger.Muted,
                modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun ExportOptionRow(
    title: String,
    copy: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val titleColor = if (enabled) Ledger.Ink else Ledger.Muted
    val copyColor = if (enabled) Ledger.Muted else Ledger.Faint
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (enabled) {
                    Modifier.tap(role = Role.Button) {
                        haptics.select()
                        onClick()
                    }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = Type.bodyStrong,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = copy,
                style = Type.meta,
                color = copyColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (enabled) {
            Spacer(Modifier.width(8.dp))
            LedgerIcon(
                icon = LedgerIcons.ChevronRight,
                contentDescription = null,
                size = 17.dp,
                tint = Ledger.Muted,
            )
        }
    }
}

private enum class ExportKind { CSV, JSON }
