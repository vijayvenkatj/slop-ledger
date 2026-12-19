package com.paperledger.core.data

import android.content.Context
import android.net.Uri
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.Category
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.MerchantRule
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Manual export: CSV for spreadsheets, JSON snapshot for a future restore.
 * No storage permission is needed — the user picks the destination via the system file picker.
 */
object Exporter {

    const val FORMAT_NAME = "paper-ledger-snapshot"
    const val FORMAT_VERSION = 1
    const val SCHEMA_VERSION = 1

    /** One reusable, pretty-printing Json instance: building one per export is needlessly slow. */
    private val PrettyJson = Json { prettyPrint = true }

    fun csv(snapshot: LedgerSnapshot, zone: ZoneId = ZoneId.systemDefault()): String {
        val sb = StringBuilder()
        sb.append("date,time,type,amount,merchant,category,note,autopay,source\r\n")
        val cats = snapshot.categories.associateBy { it.id }
        val autopays = snapshot.autopays.associateBy { it.id }
        val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
        val sorted = snapshot.transactions.sortedBy { it.timestamp }
        for (t in sorted) {
            val dt = Instant.ofEpochMilli(t.timestamp).atZone(zone)
            val amount = if (t.type == TxnType.INCOME) "+${t.amountPaise / 100}.${(t.amountPaise % 100).toString().padStart(2, '0')}"
            else "${t.amountPaise / 100}.${(t.amountPaise % 100).toString().padStart(2, '0')}"
            val fields = listOf(
                dt.format(dateFmt),
                dt.format(timeFmt),
                t.type.key,
                amount,
                t.merchant,
                cats[t.categoryId]?.name ?: "",
                t.note,
                t.autopayId?.let { autopays[it]?.name } ?: "",
                t.source,
            )
            sb.append(fields.joinToString(",") { quote(it) }).append("\r\n")
        }
        return sb.toString()
    }

    private fun quote(value: String): String {
        val needs = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needs) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }

    /**
     * Full JSON backup. [plan] (optional) carries the budget ceilings, so a restore puts the
     * ledger back exactly as it was — not just the payments, also the quiet limits around them.
     * The settings ride inside `data`, so the checksum covers them too.
     */
    fun json(
        snapshot: LedgerSnapshot,
        plan: BackupPlanSettings? = null,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val exportedAt = Instant.ofEpochMilli(nowMillis).atZone(zone).toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        val data: JsonObject = buildJsonObject {
            putJsonArray("categories") {
                for (c in snapshot.categories) add(buildJsonObject {
                    put("id", c.id)
                    put("name", c.name)
                    put("type", c.type.key)
                    put("isSeed", c.isSeed)
                    put("sortOrder", c.sortOrder)
                })
            }
            putJsonArray("transactions") {
                for (t in snapshot.transactions) add(buildJsonObject {
                    put("id", t.id)
                    put("type", t.type.key)
                    put("amountPaise", t.amountPaise)
                    put("merchant", t.merchant)
                    put("categoryId", t.categoryId)
                    put("note", t.note)
                    put("timestamp", t.timestamp)
                    put("autopayId", t.autopayId)
                    put("source", t.source)
                })
            }
            putJsonArray("autopays") {
                for (a in snapshot.autopays) add(buildJsonObject {
                    put("id", a.id)
                    put("name", a.name)
                    put("amountPaise", a.amountPaise)
                    put("categoryId", a.categoryId)
                    put("billingDay", a.billingDay)
                    put("nextDueEpochDay", a.nextDueEpochDay)
                    put("paused", a.paused)
                    put("reminderEnabled", a.reminderEnabled)
                    put("lastPaidAt", a.lastPaidAt)
                    put("type", a.type.key)
                    put("intervalMonths", a.intervalMonths.coerceIn(0, 60))
                    put("completedAt", a.completedAt)
                })
            }
            putJsonArray("merchantRules") {
                for (r in snapshot.rules) add(buildJsonObject {
                    put("merchantKey", r.merchantKey)
                    put("merchantDisplay", r.merchantDisplay)
                    put("categoryId", r.categoryId)
                })
            }
            if (plan != null && !plan.isEmpty) {
                putJsonObject("settings") {
                    put("monthlyBudgetPaise", plan.monthlyBudgetPaise)
                    if (plan.monthlySavingsTargetPaise > 0L) put("monthlySavingsTargetPaise", plan.monthlySavingsTargetPaise)
                    putJsonObject("categoryBudgets") {
                        plan.categoryBudgets.forEach { (id, paise) -> if (paise > 0L) put(id, paise) }
                    }
                }
            }
        }
        val checksum = sha256(Json.encodeToString(JsonObject.serializer(), data))
        return buildJsonObject {
            put("format", FORMAT_NAME)
            put("formatVersion", FORMAT_VERSION)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAt", exportedAt)
            put("checksum", "sha256:$checksum")
            put("data", data)
        }.let { PrettyJson.encodeToString(JsonObject.serializer(), it) }
    }

    /**
     * Reads a JSON backup produced by [json]: checks the format, version and SHA-256 checksum,
     * then rebuilds the snapshot. Anything malformed or tampered with is rejected with a reason
     * that can be shown to the user; nothing here touches the database.
     */
    fun parseBackup(text: String): BackupCheck {
        val root = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            ?: return BackupCheck.Invalid("That file isn't a Paper Ledger backup.")
        if (root.string("format") != FORMAT_NAME) {
            return BackupCheck.Invalid("That file isn't a Paper Ledger backup.")
        }
        val version = root.long("formatVersion")
            ?: return BackupCheck.Invalid("The backup file is incomplete.")
        if (version < 1L || version > FORMAT_VERSION) {
            return BackupCheck.Invalid("This backup was made by a newer version of Paper Ledger.")
        }
        val data = root["data"] as? JsonObject
            ?: return BackupCheck.Invalid("The backup file is incomplete.")
        val checksum = root.string("checksum")
            ?.takeIf { it.startsWith("sha256:") }
            ?.removePrefix("sha256:")
            ?: return BackupCheck.Invalid("The backup is missing its checksum, so it can't be trusted.")
        val actual = sha256(Json.encodeToString(JsonObject.serializer(), data))
        if (!checksum.equals(actual, ignoreCase = true)) {
            return BackupCheck.Invalid("The backup's checksum doesn't match. The file may be incomplete or edited.")
        }
        // Every section must be present and well-formed: nothing is skipped silently, so a
        // damaged file can never preview as a smaller, valid-looking ledger.
        val catArr = data["categories"] as? JsonArray
            ?: return BackupCheck.Invalid("The backup file is incomplete.")
        val txnArr = data["transactions"] as? JsonArray
            ?: return BackupCheck.Invalid("The backup file is incomplete.")
        val planArr = data["autopays"] as? JsonArray
            ?: return BackupCheck.Invalid("The backup file is incomplete.")
        val ruleArr = data["merchantRules"] as? JsonArray
            ?: return BackupCheck.Invalid("The backup file is incomplete.")

        val categories = catArr.map { el ->
            val o = el as? JsonObject ?: return BackupCheck.Invalid("A label entry in the backup is damaged.")
            val id = o.string("id")?.takeIf { it.isNotBlank() } ?: return BackupCheck.Invalid("A label entry in the backup is damaged.")
            val name = o.string("name")?.takeIf { it.isNotBlank() } ?: return BackupCheck.Invalid("A label entry in the backup is damaged.")
            val typeKey = o.string("type") ?: "expense"
            if (typeKey != "expense" && typeKey != "income") return BackupCheck.Invalid("A label entry in the backup is damaged.")
            Category(
                id = id,
                name = name.take(24),
                type = TxnType.fromKey(typeKey),
                isSeed = o.bool("isSeed") ?: false,
                sortOrder = (o.long("sortOrder") ?: 0L).toInt(),
            )
        }
        if (categories.isEmpty()) return BackupCheck.Invalid("The backup has no labels in it.")
        if (categories.map { it.id }.toSet().size != categories.size) {
            return BackupCheck.Invalid("The backup has duplicate labels.")
        }

        val transactions = txnArr.map { el ->
            val o = el as? JsonObject ?: return BackupCheck.Invalid("A payment in the backup is damaged.")
            val id = o.string("id")?.takeIf { it.isNotBlank() } ?: return BackupCheck.Invalid("A payment in the backup is damaged.")
            val ts = o.long("timestamp") ?: return BackupCheck.Invalid("A payment in the backup is damaged.")
            val amount = o.long("amountPaise")?.takeIf { it >= 0 } ?: return BackupCheck.Invalid("A payment in the backup is damaged.")
            val typeKey = o.string("type") ?: "expense"
            if (typeKey != "expense" && typeKey != "income") return BackupCheck.Invalid("A payment in the backup is damaged.")
            Txn(
                id = id,
                type = TxnType.fromKey(typeKey),
                amountPaise = amount,
                merchant = (o.string("merchant") ?: "").take(60),
                categoryId = o.string("categoryId") ?: "",
                note = (o.string("note") ?: "").take(200),
                timestamp = ts,
                autopayId = o.string("autopayId"),
                source = o.string("source") ?: "manual",
            )
        }
        if (transactions.map { it.id }.toSet().size != transactions.size) {
            return BackupCheck.Invalid("The backup has duplicate payments.")
        }

        val autopays = planArr.map { el ->
            val o = el as? JsonObject ?: return BackupCheck.Invalid("An autopay in the backup is damaged.")
            val id = o.string("id")?.takeIf { it.isNotBlank() } ?: return BackupCheck.Invalid("An autopay in the backup is damaged.")
            val name = o.string("name")?.take(60)?.takeIf { it.isNotBlank() } ?: return BackupCheck.Invalid("An autopay in the backup is damaged.")
            val amount = o.long("amountPaise")?.takeIf { it >= 0 } ?: return BackupCheck.Invalid("An autopay in the backup is damaged.")
            val interval = (o.long("intervalMonths") ?: 1L).takeIf { it in 0L..60L }
                ?: return BackupCheck.Invalid("An autopay in the backup is damaged.")
            Autopay(
                id = id,
                name = name,
                amountPaise = amount,
                categoryId = o.string("categoryId") ?: "",
                billingDay = (o.long("billingDay") ?: 1L).toInt().coerceIn(1, 31),
                nextDueEpochDay = o.long("nextDueEpochDay") ?: 0L,
                paused = o.bool("paused") ?: false,
                reminderEnabled = o.bool("reminderEnabled") ?: true,
                lastPaidAt = o.long("lastPaidAt"),
                type = if (o.string("type") == "income") TxnType.INCOME else TxnType.EXPENSE,
                intervalMonths = interval.toInt(),
                completedAt = o.long("completedAt"),
            )
        }
        if (autopays.map { it.id }.toSet().size != autopays.size) {
            return BackupCheck.Invalid("The backup has duplicate autopays.")
        }

        val rules = ruleArr.map { el ->
            val o = el as? JsonObject ?: return BackupCheck.Invalid("A merchant rule in the backup is damaged.")
            val key = o.string("merchantKey")?.takeIf { it.isNotBlank() } ?: return BackupCheck.Invalid("A merchant rule in the backup is damaged.")
            val cat = o.string("categoryId")?.takeIf { it.isNotBlank() } ?: return BackupCheck.Invalid("A merchant rule in the backup is damaged.")
            MerchantRule(key, (o.string("merchantDisplay") ?: key).take(60), cat)
        }
        if (rules.map { it.merchantKey }.toSet().size != rules.size) {
            return BackupCheck.Invalid("The backup has duplicate merchant rules.")
        }

        // Optional settings block (added after format v1 shipped): older backups simply don't
        // have it. When present it must be well-formed, and its checksum was verified above.
        val settingsEl = data["settings"]
        val plan: BackupPlanSettings? = when {
            settingsEl == null || settingsEl is JsonNull -> null
            settingsEl !is JsonObject -> return BackupCheck.Invalid("The budget settings in the backup are damaged.")
            else -> {
                val monthly = settingsEl.long("monthlyBudgetPaise") ?: 0L
                if (monthly < 0L) return BackupCheck.Invalid("The budget settings in the backup are damaged.")
                val catEl = settingsEl["categoryBudgets"]
                val budgets = LinkedHashMap<String, Long>()
                when {
                    catEl == null || catEl is JsonNull -> Unit
                    catEl !is JsonObject -> return BackupCheck.Invalid("The budget settings in the backup are damaged.")
                    else -> for ((id, value) in catEl) {
                        val paise = (value as? JsonPrimitive)?.takeIf { it !is JsonNull }?.longOrNull
                        if (id.isBlank() || paise == null || paise < 0L) {
                            return BackupCheck.Invalid("The budget settings in the backup are damaged.")
                        }
                        if (paise > 0L) budgets[id] = paise
                    }
                }
                val savings = settingsEl.long("monthlySavingsTargetPaise") ?: 0L
                if (savings < 0L) return BackupCheck.Invalid("The budget settings in the backup are damaged.")
                // A budget for a label that isn't in this backup can't mean anything: drop it.
                val labelIds = categories.map { it.id }.toSet()
                BackupPlanSettings(monthly, budgets.filterKeys { it in labelIds }, savings)
            }
        }

        return BackupCheck.Valid(
            snapshot = LedgerSnapshot(
                categories = categories,
                transactions = transactions,
                autopays = autopays,
                rules = rules,
            ),
            exportedAt = root.string("exportedAt"),
            plan = plan,
        )
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    private fun JsonObject.long(key: String): Long? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.longOrNull

    private fun JsonObject.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.booleanOrNull

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    fun write(context: Context, uri: Uri, content: String) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Could not open the chosen file")
    }
}

/** Budget ceilings that travel with a backup (optional: older backups don't carry them). */
data class BackupPlanSettings(
    val monthlyBudgetPaise: Long = 0L,
    val categoryBudgets: Map<String, Long> = emptyMap(),
    val monthlySavingsTargetPaise: Long = 0L,
) {
    val isEmpty: Boolean get() = monthlyBudgetPaise <= 0L && categoryBudgets.isEmpty() && monthlySavingsTargetPaise <= 0L
}

/** Outcome of reading a JSON backup before it is applied. */
sealed interface BackupCheck {
    data class Valid(
        val snapshot: LedgerSnapshot,
        val exportedAt: String?,
        val plan: BackupPlanSettings? = null,
    ) : BackupCheck
    data class Invalid(val reason: String) : BackupCheck
}
