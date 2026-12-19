package com.paperledger.core.data

import com.paperledger.core.date.Dates
import com.paperledger.core.model.TxnType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** One payment read from a Paper Ledger CSV export, ready to be added to the ledger. */
data class CsvImportRow(
    val type: TxnType,
    val amountPaise: Long,
    val merchant: String,
    val categoryName: String,
    val note: String,
    val timestamp: Long,
    val date: LocalDate,
)

/** Everything the Import CSV sheet needs to know before anything is written. */
data class CsvImportPreview(
    val rows: List<CsvImportRow> = emptyList(),
    val skipped: Int = 0,
    val totalExpensePaise: Long = 0L,
    val totalIncomePaise: Long = 0L,
    val firstDate: LocalDate? = null,
    val lastDate: LocalDate? = null,
    /** Set when the file as a whole can't be imported (wrong format or nothing readable). */
    val error: String? = null,
) {
    val isEmpty: Boolean get() = rows.isEmpty()
}

/**
 * Reads the CSV written by [Exporter.csv]: the header `date,time,type,amount,merchant,category,note,autopay,source`
 * followed by one payment per row. Quoted fields may contain commas, quotes (`""`) and line
 * breaks. Nothing here touches the database: rows that can't be read are counted and skipped, a
 * wrong header rejects the whole file with a reason the sheet can show, and only the caller
 * decides whether to import.
 */
object CsvImport {

    private val HEADER = listOf("date", "time", "type", "amount", "merchant", "category", "note", "autopay", "source")

    fun parse(text: String, zone: ZoneId = ZoneId.systemDefault()): CsvImportPreview {
        val records = readRecords(text.removePrefix("\uFEFF"))
        if (records.isEmpty()) return CsvImportPreview(error = WRONG_FILE)
        val header = records.first().map { it.trim().lowercase() }
        if (header != HEADER) return CsvImportPreview(error = WRONG_FILE)

        val rows = ArrayList<CsvImportRow>()
        var skipped = 0
        for (index in 1 until records.size) {
            val rec = records[index]
            if (rec.size == 1 && rec[0].isBlank()) continue // trailing blank line
            val row = parseRow(rec, zone)
            if (row == null) skipped++ else rows.add(row)
        }
        if (rows.isEmpty()) {
            return CsvImportPreview(skipped = skipped, error = "No payments could be read from this CSV.")
        }
        val dates = rows.map { it.date }
        return CsvImportPreview(
            rows = rows,
            skipped = skipped,
            totalExpensePaise = rows.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountPaise },
            totalIncomePaise = rows.filter { it.type == TxnType.INCOME }.sumOf { it.amountPaise },
            firstDate = dates.minOrNull(),
            lastDate = dates.maxOrNull(),
        )
    }

    private fun parseRow(rec: List<String>, zone: ZoneId): CsvImportRow? {
        if (rec.size < HEADER.size) return null
        val date = runCatching { LocalDate.parse(rec[0].trim()) }.getOrNull() ?: return null
        val time = parseTime(rec[1].trim()) ?: return null
        val type = when (rec[2].trim().lowercase()) {
            "expense" -> TxnType.EXPENSE
            "income" -> TxnType.INCOME
            else -> return null
        }
        val paise = parseAmount(rec[3].trim()) ?: return null
        if (paise <= 0L) return null
        return CsvImportRow(
            type = type,
            amountPaise = paise,
            merchant = rec[4].trim().take(60),
            categoryName = rec[5].trim().take(24),
            note = rec[6].trim().replace("\r\n", "\n").take(200),
            timestamp = Dates.millisOf(date, time, zone),
            date = date,
        )
    }

    /** "HH:mm", "H:mm" or "HH:mm:ss"; seconds are accepted and dropped. */
    private fun parseTime(raw: String): LocalTime? {
        if (raw.isEmpty()) return null
        val parts = raw.split(':')
        if (parts.size !in 2..3) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        if (parts.size == 3) {
            val s = parts[2].toIntOrNull() ?: return null
            if (s !in 0..59) return null
        }
        return LocalTime.of(h, m)
    }

    /** "1234.50", "+1234.50" or "₹1,234.50" → paise; anything else is unreadable. */
    private fun parseAmount(raw: String): Long? {
        val cleaned = raw.trim().removePrefix("+").trim().removePrefix("₹").replace(",", "").trim()
        if (cleaned.isEmpty() || !cleaned.all { it.isDigit() || it == '.' }) return null
        val parts = cleaned.split('.')
        if (parts.size > 2) return null
        val rupees = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return null
        val decimals = parts.getOrNull(1).orEmpty()
        if (decimals.length > 2) return null
        val paise = decimals.padEnd(2, '0').toLongOrNull() ?: return null
        if (rupees > Long.MAX_VALUE / 1000) return null
        return rupees * 100 + paise
    }

    /** RFC-4180-style records: quoted fields keep commas, quotes (`""` → `"`) and line breaks. */
    private fun readRecords(text: String): List<List<String>> {
        val records = ArrayList<List<String>>()
        var record = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    }
                    inQuotes = false
                } else {
                    field.append(c)
                }
                i++
                continue
            }
            when (c) {
                '"' -> {
                    // A quote only opens a quoted field at the start of that field.
                    if (field.isEmpty()) inQuotes = true else field.append(c)
                    i++
                }
                ',' -> {
                    record.add(field.toString())
                    field.setLength(0)
                    i++
                }
                '\r', '\n' -> {
                    if (c == '\r' && i + 1 < n && text[i + 1] == '\n') i++
                    record.add(field.toString())
                    field.setLength(0)
                    records.add(record)
                    record = ArrayList()
                    i++
                }
                else -> {
                    field.append(c)
                    i++
                }
            }
        }
        if (inQuotes || field.isNotEmpty() || record.isNotEmpty()) {
            record.add(field.toString())
            records.add(record)
        }
        // A file ending in a newline leaves no phantom empty record; drop a lone blank one anyway.
        while (records.isNotEmpty()) {
            val last = records.last()
            if (last.size == 1 && last[0].isEmpty()) records.removeAt(records.size - 1) else break
        }
        return records
    }

    private const val WRONG_FILE = "This isn't a Paper Ledger CSV export. Choose a CSV made by Paper Ledger."
}
