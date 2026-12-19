package com.paperledger.core

import com.paperledger.core.data.BackupCheck
import com.paperledger.core.data.BackupPlanSettings
import com.paperledger.core.data.Exporter
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.Category
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.MerchantRule
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class GoldenBackupTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val exportedAtMillis = 1_797_840_000_000L

    private val snapshot = LedgerSnapshot(
        categories = Categories.seeds() + Category("cat_custom_pets", "Pets", TxnType.EXPENSE, false, 9),
        transactions = listOf(
            Txn("t1", TxnType.EXPENSE, 45_000L, "Blue Tokai", Categories.FOOD, "Flat white, \"double\"", 1_797_400_000_000L, null),
            Txn("t2", TxnType.EXPENSE, 1_299_00L, "Airtel", Categories.BILLS, "", 1_797_500_000_000L, "a1", "autopay"),
            Txn("t3", TxnType.INCOME, 1_20_000_00L, "Acme Payroll", Categories.SALARY, "December", 1_797_600_000_000L, "a2", "autopay"),
            Txn("t4", TxnType.EXPENSE, 12_345L, "Vet, Indiranagar", "cat_custom_pets", "line1\nline2", 1_797_700_000_000L, null, "csv"),
        ),
        autopays = listOf(
            Autopay("a1", "Airtel", 1_299_00L, Categories.BILLS, 5, 20_823L, false, true, 1_797_500_000_000L),
            Autopay("a2", "Salary", 1_20_000_00L, Categories.SALARY, 1, 20_819L, false, false, 1_797_600_000_000L, type = TxnType.INCOME),
            Autopay("a3", "Insurance", 24_000_00L, Categories.HEALTH, 12, 20_891L, true, true, null, intervalMonths = 3),
            Autopay("a4", "Car service", 8_500_00L, Categories.TRANSPORT, 20, 20_808L, false, true, 1_797_700_000_000L, intervalMonths = 0, completedAt = 1_797_700_000_000L),
        ),
        rules = listOf(MerchantRule("blue tokai", "Blue Tokai", Categories.FOOD)),
    )

    private val plan = BackupPlanSettings(
        monthlyBudgetPaise = 40_000_00L,
        categoryBudgets = mapOf(Categories.FOOD to 8_000_00L),
        monthlySavingsTargetPaise = 50_000_00L,
    )

    private fun golden(): String =
        requireNotNull(javaClass.getResource("/backup-golden.json")) { "missing golden" }.readText()

    @Test fun `export is byte-identical to the golden backup`() {
        val json = Exporter.json(snapshot, plan, exportedAtMillis, zone)
        assertEquals(golden(), json)
    }

    @Test fun `golden backup restores the exact ledger and plan`() {
        val parsed = Exporter.parseBackup(golden())
        assertTrue(parsed is BackupCheck.Valid)
        parsed as BackupCheck.Valid
        assertEquals(snapshot, parsed.snapshot)
        assertEquals(plan, parsed.plan)
    }
}
