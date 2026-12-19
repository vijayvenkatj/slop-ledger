package com.paperledger.app

import android.content.Context
import android.net.Uri
import com.paperledger.core.data.AutoBackup
import com.paperledger.core.data.BackupPlanSettings
import com.paperledger.core.data.Exporter
import com.paperledger.core.data.SettingsRepository
import com.paperledger.core.model.LedgerSnapshot
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupWriter(
    private val context: Context,
    private val settings: SettingsRepository,
) {
    suspend fun write(folder: String, snapshot: LedgerSnapshot): Boolean {
        val uri = runCatching { Uri.parse(folder) }.getOrNull() ?: return false
        val prefs = runCatching { settings.current() }.getOrNull() ?: return false
        val ok = withContext(Dispatchers.IO) {
            val content = Exporter.json(
                snapshot = snapshot,
                plan = BackupPlanSettings(prefs.monthlyBudgetPaise, prefs.categoryBudgets, prefs.monthlySavingsTargetPaise),
                zone = ZoneId.systemDefault(),
            )
            AutoBackup.write(context, uri, content)
        }
        runCatching {
            if (ok) settings.setBackupLastAt(System.currentTimeMillis())
            else if (!prefs.backupFailed) settings.setBackupFailed()
        }
        return ok
    }
}
