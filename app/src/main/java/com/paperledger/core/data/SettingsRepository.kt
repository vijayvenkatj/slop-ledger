package com.paperledger.core.data

import androidx.compose.runtime.Immutable
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

@Immutable
data class LedgerSettings(
    val hapticsEnabled: Boolean = true,
    val autopayRemindersEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderMinutes: Int = 21 * 60,
    val paymentConfirmationEnabled: Boolean = true,
    /** Optional monthly ceiling across all expenses; 0 = no overall budget. */
    val monthlyBudgetPaise: Long = 0L,
    /** Optional per-label ceilings for expense categories (categoryId -> paise). */
    val categoryBudgets: Map<String, Long> = emptyMap(),
    /** SAF tree URI of the folder that receives an automatic JSON backup, or null when off. */
    val backupFolderUri: String? = null,
    /** When the automatic backup last succeeded (0 = never). */
    val backupLastAt: Long = 0L,
    /** True when the most recent automatic backup write failed (folder gone, permission revoked). */
    val backupFailed: Boolean = false,
    /** Optional monthly amount to keep (what stays of income after spending); 0 = no target. */
    val monthlySavingsTargetPaise: Long = 0L,
    /** When true, opening the app or returning after a while asks for the device screen lock. */
    val appLockEnabled: Boolean = false,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ledger_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val AUTOPAY_REMINDERS = booleanPreferencesKey("autopay_reminders_enabled")
        val DAILY_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val DAILY_MINUTES = intPreferencesKey("daily_reminder_minutes")
        val PAYMENT_CONFIRMATION = booleanPreferencesKey("payment_confirmation_enabled")
        val BUDGET_TOTAL = longPreferencesKey("budget_total_paise")
        val BUDGET_CATEGORIES = stringPreferencesKey("budget_categories")
        val BACKUP_TREE_URI = stringPreferencesKey("backup_tree_uri")
        val BACKUP_LAST_AT = longPreferencesKey("backup_last_at")
        val BACKUP_FAILED = booleanPreferencesKey("backup_failed")
        val SAVINGS_TARGET = longPreferencesKey("savings_target_paise")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
    }

    private val prefs: Flow<Preferences> = context.dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val settings: Flow<LedgerSettings> = prefs.map { p ->
        LedgerSettings(
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            autopayRemindersEnabled = p[Keys.AUTOPAY_REMINDERS] ?: true,
            dailyReminderEnabled = p[Keys.DAILY_ENABLED] ?: false,
            dailyReminderMinutes = p[Keys.DAILY_MINUTES] ?: (21 * 60),
            paymentConfirmationEnabled = p[Keys.PAYMENT_CONFIRMATION] ?: true,
            monthlyBudgetPaise = p[Keys.BUDGET_TOTAL] ?: 0L,
            categoryBudgets = decodeBudgets(p[Keys.BUDGET_CATEGORIES]),
            backupFolderUri = p[Keys.BACKUP_TREE_URI]?.takeIf { it.isNotBlank() },
            backupLastAt = p[Keys.BACKUP_LAST_AT] ?: 0L,
            backupFailed = p[Keys.BACKUP_FAILED] ?: false,
            monthlySavingsTargetPaise = p[Keys.SAVINGS_TARGET] ?: 0L,
            appLockEnabled = p[Keys.APP_LOCK] ?: false,
        )
    }

    suspend fun current(): LedgerSettings = settings.first()

    suspend fun setHaptics(enabled: Boolean) = edit { it[Keys.HAPTICS] = enabled }
    suspend fun setAutopayReminders(enabled: Boolean) = edit { it[Keys.AUTOPAY_REMINDERS] = enabled }
    suspend fun setDailyEnabled(enabled: Boolean) = edit { it[Keys.DAILY_ENABLED] = enabled }
    suspend fun setDailyMinutes(minutes: Int) = edit { it[Keys.DAILY_MINUTES] = minutes.coerceIn(0, 23 * 60 + 59) }
    suspend fun setPaymentConfirmation(enabled: Boolean) = edit { it[Keys.PAYMENT_CONFIRMATION] = enabled }

    // ---- budgets (optional; 0 / absent means "no budget") ----

    suspend fun setMonthlyBudget(paise: Long) = edit { p ->
        if (paise > 0) p[Keys.BUDGET_TOTAL] = paise else p.remove(Keys.BUDGET_TOTAL)
    }

    /** Replaces both budget layers in one write (restore, sample, start over). */
    suspend fun setBudgets(monthlyPaise: Long, categoryBudgets: Map<String, Long>) = edit { p ->
        if (monthlyPaise > 0L) p[Keys.BUDGET_TOTAL] = monthlyPaise else p.remove(Keys.BUDGET_TOTAL)
        val clean = categoryBudgets.filterValues { it > 0L }
        if (clean.isEmpty()) p.remove(Keys.BUDGET_CATEGORIES) else p[Keys.BUDGET_CATEGORIES] = encodeBudgets(clean)
    }

    // ---- savings target (optional monthly goal; 0 = none) ----

    suspend fun setSavingsTarget(paise: Long) = edit { p ->
        if (paise > 0L) p[Keys.SAVINGS_TARGET] = paise else p.remove(Keys.SAVINGS_TARGET)
    }

    suspend fun setAppLock(enabled: Boolean) = edit { it[Keys.APP_LOCK] = enabled }

    suspend fun setCategoryBudget(categoryId: String, paise: Long) = edit { p ->
        val map = decodeBudgets(p[Keys.BUDGET_CATEGORIES]).toMutableMap()
        if (paise > 0) map[categoryId] = paise else map.remove(categoryId)
        if (map.isEmpty()) p.remove(Keys.BUDGET_CATEGORIES) else p[Keys.BUDGET_CATEGORIES] = encodeBudgets(map)
    }

    // ---- automatic backup ----

    suspend fun setBackupFolder(uri: String?) = edit { p ->
        if (uri.isNullOrBlank()) {
            p.remove(Keys.BACKUP_TREE_URI)
            p.remove(Keys.BACKUP_LAST_AT)
            p.remove(Keys.BACKUP_FAILED)
        } else {
            val changed = p[Keys.BACKUP_TREE_URI] != uri
            p[Keys.BACKUP_TREE_URI] = uri
            p[Keys.BACKUP_FAILED] = false
            if (changed) p.remove(Keys.BACKUP_LAST_AT)
        }
    }

    suspend fun setBackupLastAt(millis: Long) = edit {
        it[Keys.BACKUP_LAST_AT] = millis
        it[Keys.BACKUP_FAILED] = false
    }

    /** Remembers that a background write failed, so Settings can say so instead of pretending. */
    suspend fun setBackupFailed() = edit { it[Keys.BACKUP_FAILED] = true }

    private fun encodeBudgets(map: Map<String, Long>): String =
        Json.encodeToString(JsonObject.serializer(), buildJsonObject { map.forEach { (k, v) -> put(k, v) } })

    private fun decodeBudgets(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            (Json.parseToJsonElement(raw) as JsonObject).mapNotNull { (k, v) ->
                (v as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 }?.let { k to it }
            }.toMap()
        }.getOrDefault(emptyMap())
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
