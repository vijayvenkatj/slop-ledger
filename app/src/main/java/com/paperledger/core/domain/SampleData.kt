package com.paperledger.core.domain

import com.paperledger.core.date.Dates
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.Category
import com.paperledger.core.model.MerchantRule
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.merchantKey
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

/**
 * The December ledger from the approved v2 boards, used by "Load sample ledger".
 * Totals are exact: ₹12,400 across 24 payments, categories 4,836 / 2,604 / 1,488 /
 * 1,364 / 744 / 1,364, heaviest day 5 Dec ₹1,904, two no-spend days.
 * Rows are placed in the month of [today], ending on today, so the prototype always looks alive.
 */
object SampleData {

    data class Seed(
        val transactions: List<Txn>,
        val autopays: List<Autopay>,
        val rules: List<MerchantRule>,
    )

    private data class Row(val day: Int, val hour: Int, val minute: Int, val merchant: String, val categoryId: String, val rupees: Long)

    private val rows = listOf(
        Row(1, 13, 10, "Zomato", Categories.FOOD, 520),
        Row(1, 9, 5, "Metro", Categories.TRANSPORT, 180),
        Row(2, 19, 20, "Big Bazaar", Categories.FOOD, 380),
        Row(3, 21, 14, "Zomato", Categories.FOOD, 740),
        Row(3, 10, 2, "ACT Fibernet", Categories.BILLS, 400),
        Row(5, 20, 5, "Flipkart", Categories.SHOPPING, 640),
        Row(5, 18, 30, "PVR Cinemas", Categories.FUN, 584),
        Row(5, 8, 40, "IndianOil", Categories.TRANSPORT, 680),
        Row(6, 11, 30, "BESCOM", Categories.BILLS, 760),
        Row(7, 20, 50, "Swiggy", Categories.FOOD, 440),
        Row(9, 13, 25, "Zomato", Categories.FOOD, 260),
        Row(10, 19, 5, "Blinkit", Categories.FOOD, 680),
        Row(11, 9, 40, "Ola", Categories.TRANSPORT, 448),
        Row(12, 20, 35, "Zomato", Categories.FOOD, 445),
        Row(12, 10, 15, "Water bill", Categories.BILLS, 204),
        Row(13, 17, 10, "Swiggy", Categories.FOOD, 251),
        Row(14, 22, 10, "Myntra", Categories.SHOPPING, 665),
        Row(14, 18, 5, "Green Trends", Categories.OTHER, 824),
        Row(15, 13, 30, "Zomato", Categories.FOOD, 800),
        Row(15, 18, 0, "Royal Tailors", Categories.OTHER, 540),
        Row(16, 16, 0, "BookMyShow", Categories.FUN, 160),
        Row(17, 20, 42, "Swiggy", Categories.FOOD, 320),
        Row(17, 18, 15, "Uber", Categories.TRANSPORT, 180),
        Row(17, 11, 3, "Amazon", Categories.SHOPPING, 1299),
    )

    private data class Plan(val name: String, val rupees: Long, val categoryId: String, val day: Int, val paused: Boolean)

    private val plans = listOf(
        Plan("Netflix", 199, Categories.FUN, 19, false),
        Plan("Airtel Postpaid", 499, Categories.BILLS, 24, false),
        Plan("Spotify", 119, Categories.FUN, 29, false),
        Plan("Cult Fit", 999, Categories.HEALTH, 9, true),
    )

    private val rulePairs = listOf(
        "Swiggy" to Categories.FOOD,
        "Zomato" to Categories.FOOD,
        "Big Bazaar" to Categories.FOOD,
        "Blinkit" to Categories.FOOD,
        "Uber" to Categories.TRANSPORT,
        "Ola" to Categories.TRANSPORT,
        "Metro" to Categories.TRANSPORT,
        "Amazon" to Categories.SHOPPING,
        "Flipkart" to Categories.SHOPPING,
        "Myntra" to Categories.SHOPPING,
        "Netflix" to Categories.FUN,
        "Airtel Postpaid" to Categories.BILLS,
    )

    /** The boards were drawn on the 17th; the sample keeps that shape and lets its last day land on today. */
    private const val ANCHOR_DAY = 17

    /**
     * The sample date for a board row on [day] of the anchor month: shifted so the anchor's
     * 17th becomes [today], clamped to the 1st when today falls early in the month so every
     * row stays inside the current month and the final day is always today.
     */
    internal fun sampleDate(today: LocalDate, day: Int): LocalDate {
        val first = today.withDayOfMonth(1)
        val shifted = today.plusDays((day - ANCHOR_DAY).toLong())
        return if (shifted.isBefore(first)) first else shifted
    }

    fun build(today: LocalDate = Dates.today(), zone: ZoneId = ZoneId.systemDefault()): Seed {
        val txns = rows.mapIndexed { i, r ->
            val ts = Dates.millisOf(sampleDate(today, r.day), LocalTime.of(r.hour, r.minute), zone)
            Txn(
                id = UUID.randomUUID().toString(),
                type = TxnType.EXPENSE,
                amountPaise = r.rupees * 100,
                merchant = r.merchant,
                categoryId = r.categoryId,
                note = "",
                timestamp = ts,
                autopayId = null,
                source = "manual",
            )
        }

        val autopays = plans.mapIndexed { i, p ->
            Autopay(
                id = UUID.randomUUID().toString(),
                name = p.name,
                amountPaise = p.rupees * 100,
                categoryId = p.categoryId,
                billingDay = p.day,
                nextDueEpochDay = Dates.nextDueOnOrAfter(today, p.day).toEpochDay(),
                paused = p.paused,
                reminderEnabled = true,
                lastPaidAt = null,
            )
        }

        val rules = rulePairs.map { (merchant, cat) ->
            MerchantRule(merchantKey(merchant), merchant, cat)
        }
        return Seed(txns, autopays, rules)
    }
}

/** Stable ids for the seeded default categories. */
object Categories {
    const val FOOD = "cat_expense_food"
    const val GROCERIES = "cat_expense_groceries"
    const val TRANSPORT = "cat_expense_transport"
    const val BILLS = "cat_expense_bills"
    const val SHOPPING = "cat_expense_shopping"
    const val HEALTH = "cat_expense_health"
    const val FUN = "cat_expense_fun"
    const val FAMILY = "cat_expense_family"
    const val OTHER = "cat_expense_other"
    const val SALARY = "cat_income_salary"
    const val REFUND = "cat_income_refund"
    const val INCOME_OTHER = "cat_income_other"

    fun seeds(): List<Category> = listOf(
        Category(FOOD, "Food", TxnType.EXPENSE, true, 0),
        Category(GROCERIES, "Groceries", TxnType.EXPENSE, true, 1),
        Category(TRANSPORT, "Transport", TxnType.EXPENSE, true, 2),
        Category(BILLS, "Bills", TxnType.EXPENSE, true, 3),
        Category(SHOPPING, "Shopping", TxnType.EXPENSE, true, 4),
        Category(HEALTH, "Health", TxnType.EXPENSE, true, 5),
        Category(FUN, "Fun", TxnType.EXPENSE, true, 6),
        Category(FAMILY, "Family", TxnType.EXPENSE, true, 7),
        Category(OTHER, "Other", TxnType.EXPENSE, true, 8),
        Category(SALARY, "Salary", TxnType.INCOME, true, 0),
        Category(REFUND, "Refund", TxnType.INCOME, true, 1),
        Category(INCOME_OTHER, "Other", TxnType.INCOME, true, 2),
    )

    fun otherFor(type: TxnType): String = if (type == TxnType.EXPENSE) OTHER else INCOME_OTHER
}
