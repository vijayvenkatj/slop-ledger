package com.paperledger.core.money

import kotlin.math.abs
import kotlin.math.roundToLong

/** Money is always integer paise. This file is the only place that formats or parses it. */
object Money {

    const val MAX_INTEGER_DIGITS = 9 // up to ₹99,99,99,999

    /** Indian digit grouping: 1234567 -> "12,34,567". */
    fun groupIndian(digits: String): String {
        if (digits.length <= 3) return digits
        val last3 = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val sb = StringBuilder()
        rest.reversed().forEachIndexed { i, ch ->
            if (i > 0 && i % 2 == 0) sb.append(',')
            sb.append(ch)
        }
        return sb.reverse().toString() + "," + last3
    }

    /** "12,400" or "320.50" — decimals only when paise are non-zero. */
    fun formatAmount(paise: Long): String {
        val abs = abs(paise)
        val rupees = abs / 100
        val rem = abs % 100
        val intPart = groupIndian(rupees.toString())
        val body = if (rem == 0L) intPart else "$intPart.${rem.toString().padStart(2, '0')}"
        return if (paise < 0) "-$body" else body
    }

    /** "₹12,400" (or "+₹500" for income rows). */
    fun formatRupees(paise: Long, plus: Boolean = false): String {
        val sign = when {
            paise < 0 -> "-"
            plus && paise > 0 -> "+"
            else -> ""
        }
        return "$sign₹${formatAmount(abs(paise))}"
    }

    /**
     * Parses keypad input ("320", "320.", "320.5", "0.75") into integer paise.
     * Returns 0 for empty or malformed input.
     */
    fun parseInputToPaise(input: String): Long {
        if (input.isEmpty()) return 0L
        val parts = input.split('.')
        val rupees = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return 0L
        val paise = parts.getOrNull(1)?.take(2)?.padEnd(2, '0')?.toLongOrNull() ?: 0L
        return rupees * 100 + paise
    }

    /**
     * Applies one keypad key to the current raw input. Returns the new raw input,
     * or null when the key is not allowed (second dot, third decimal, too many digits).
     */
    fun applyKey(current: String, key: Char): String? {
        if (key in '0'..'9') {
            val dot = current.indexOf('.')
            if (dot >= 0) {
                if (current.length - dot - 1 >= 2) return null
                return current + key
            }
            if (current == "0") return key.toString()
            if (current.length >= MAX_INTEGER_DIGITS) return null
            return current + key
        }
        if (key == '.') {
            if (current.contains('.')) return null
            return if (current.isEmpty()) "0." else "$current."
        }
        return null
    }

    /** Nearest whole rupee, in paise (used for averages). */
    fun roundToRupee(paise: Long): Long = ((paise + 50) / 100) * 100

    /**
     * What a repeating amount costs per month on average, rounded to the nearest rupee:
     * monthly plans are returned untouched, ₹1,200 a year becomes ₹100 a month.
     */
    fun monthlyEquivalent(paise: Long, intervalMonths: Int): Long {
        val months = intervalMonths.coerceAtLeast(1)
        if (months == 1) return paise
        return roundToRupee((paise + months / 2) / months)
    }

    /** E.g. 1240000 / 17 -> ₹729. */
    fun divideRoundedToRupee(totalPaise: Long, parts: Int): Long {
        if (parts <= 0) return 0
        return ((totalPaise.toDouble() / parts) / 100.0).roundToLong() * 100
    }
}
