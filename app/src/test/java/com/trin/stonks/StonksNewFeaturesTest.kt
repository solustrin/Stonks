package com.trin.stonks

import com.trin.stonks.data.LocalRepository
import com.trin.stonks.data.StorageMode
import com.trin.stonks.data.Transaction
import com.trin.stonks.utils.LocalReceiptStorage
import com.trin.stonks.utils.StonksAppSettings
import com.trin.stonks.utils.TaxBracket
import com.trin.stonks.utils.TaxBracketPreset
import com.trin.stonks.utils.TaxCalculatorUtils
import com.trin.stonks.utils.TaxRateMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Calendar

class StonksNewFeaturesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun localRepository_createsWorkspaceWithDefaultsAndBlocksDeletingLastUserOrPayment() = runBlocking {
        val dbFile = File(tempFolder.root, "test_db.json")
        val receiptDir = File(tempFolder.root, "receipts")
        val repo = LocalRepository(dbFile, receiptDir)

        assertEquals(StorageMode.LOCAL, repo.storageMode)
        assertTrue(repo.hasReceiptSupport())

        val wsId = repo.createWorkspace(
            name = "Coffee Corner",
            defaultUser = "Maya",
            defaultPaymentMethod = "DuitNow QR"
        )
        repo.currentWorkspaceId = wsId

        assertEquals(listOf("Maya"), repo.getProfiles().first())
        assertEquals(listOf("DuitNow QR"), repo.getPaymentTypes().first())

        // Cannot delete sole user or sole payment method
        assertFalse(repo.deleteProfile("Maya"))
        assertEquals(listOf("Maya"), repo.getProfiles().first())

        assertFalse(repo.deletePaymentType("DuitNow QR"))
        assertEquals(listOf("DuitNow QR"), repo.getPaymentTypes().first())

        // Adding a second user & payment method allows deleting one, then blocks again at 1
        repo.addProfile("Alex")
        assertEquals(listOf("Alex", "Maya"), repo.getProfiles().first())
        assertTrue(repo.deleteProfile("Maya"))
        assertEquals(listOf("Alex"), repo.getProfiles().first())
        assertFalse(repo.deleteProfile("Alex"))

        repo.addPaymentType("Cash")
        assertEquals(listOf("Cash", "DuitNow QR"), repo.getPaymentTypes().first())
        assertTrue(repo.deletePaymentType("DuitNow QR"))
        assertEquals(listOf("Cash"), repo.getPaymentTypes().first())
        assertFalse(repo.deletePaymentType("Cash"))
    }

    @Test
    fun localRepository_persistsAcrossReloadAndCleansUpLocalReceipts() = runBlocking {
        val dbFile = File(tempFolder.root, "persist_db.json")
        val receiptDir = File(tempFolder.root, "receipts")
        val repo1 = LocalRepository(dbFile, receiptDir)

        val wsId = repo1.createWorkspace("Bakery", "Owner", "Cash")
        repo1.currentWorkspaceId = wsId

        val receiptRef = repo1.uploadReceipt(byteArrayOf(1, 2, 3, 4, 5))
        assertNotNull(receiptRef)
        assertTrue(LocalReceiptStorage.isLocalReceiptRef(receiptRef))
        assertEquals(1, LocalReceiptStorage.getStoredReceiptsCount(receiptDir))

        val tx1 = Transaction(
            id = "tx-1",
            type = "SALE",
            itemName = "Croissant",
            amount = 24.0,
            quantity = 2,
            unitPrice = 12.0,
            createdBy = "Owner",
            paymentType = "Cash",
            receiptUrl = receiptRef,
            timestamp = 1700000000000L,
            batchId = "batch-a"
        )
        val tx2 = tx1.copy(id = "tx-2", itemName = "Latte", amount = 15.0, quantity = 1, unitPrice = 15.0)
        repo1.insert(tx1)
        repo1.insert(tx2)

        // Reload in a brand-new repository instance reading from disk
        val repo2 = LocalRepository(dbFile, receiptDir)
        repo2.currentWorkspaceId = wsId
        assertEquals(1, repo2.getWorkspacesFlow().first().size)
        assertEquals(2, repo2.getAllTransactions().first().size)

        // Deleting 1 of 2 batch items keeps the shared receipt file intact
        repo2.delete("tx-1")
        assertEquals(1, LocalReceiptStorage.getStoredReceiptsCount(receiptDir))

        // Deleting the last item referencing the receipt cleans up the local file
        repo2.delete("tx-2")
        assertEquals(0, LocalReceiptStorage.getStoredReceiptsCount(receiptDir))
    }

    @Test
    fun localRepository_exportAndRestoreBackupJsonWorksCleanly() = runBlocking {
        val dbFile1 = File(tempFolder.root, "source.json")
        val receiptDir1 = File(tempFolder.root, "r1")
        val source = LocalRepository(dbFile1, receiptDir1)
        val wsId = source.createWorkspace("Shop A", "Alice", "Card")
        source.currentWorkspaceId = wsId
        source.insert(Transaction(id = "t1", type = "SALE", itemName = "Tea", amount = 10.0))

        val exported = source.exportLocalBackupJson()
        assertTrue(exported.contains("Shop A"))
        assertTrue(exported.contains("Tea"))

        val dbFile2 = File(tempFolder.root, "restored.json")
        val receiptDir2 = File(tempFolder.root, "r2")
        val target = LocalRepository(dbFile2, receiptDir2)
        val result = target.importLocalBackupJson(exported)

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull())
        target.currentWorkspaceId = wsId
        assertEquals(listOf("Alice"), target.getProfiles().first())
        assertEquals(listOf("Card"), target.getPaymentTypes().first())
        assertEquals(1, target.getAllTransactions().first().size)
    }

    @Test
    fun taxCalculator_flatRateAndExpenseDeductionToggle() {
        val txs = listOf(
            Transaction(id = "1", type = "SALE", itemName = "Coffee", amount = 1000.0, quantity = 100, unitPrice = 10.0),
            Transaction(id = "2", type = "SALE", itemName = "Cake", amount = 500.0, quantity = 25, unitPrice = 20.0),
            Transaction(id = "3", type = "EXPENSE", itemName = "Beans", amount = 300.0, quantity = 10, unitPrice = 30.0)
        )

        // Net profit mode (1500 - 300 - 200 relief = 1000 chargeable @ 10% = 100 tax)
        val netSummary = TaxCalculatorUtils.calculateIncomeTax(
            transactions = txs,
            deductExpenses = true,
            additionalReliefs = 200.0,
            mode = TaxRateMode.FLAT,
            flatRatePercent = 10.0
        )
        assertEquals(1500.0, netSummary.includedSales, 0.001)
        assertEquals(300.0, netSummary.deductibleExpensesApplied, 0.001)
        assertEquals(1000.0, netSummary.chargeableIncome, 0.001)
        assertEquals(100.0, netSummary.estimatedTax, 0.001)
        assertEquals(10.0, netSummary.effectiveTaxRate, 0.001)
        assertEquals(1100.0, netSummary.afterTaxProfit, 0.001)

        // Gross sales mode (expenses not deducted -> 1500 @ 10% = 150 tax)
        val grossSummary = TaxCalculatorUtils.calculateIncomeTax(
            transactions = txs,
            deductExpenses = false,
            additionalReliefs = 0.0,
            mode = TaxRateMode.FLAT,
            flatRatePercent = 10.0
        )
        assertEquals(0.0, grossSummary.deductibleExpensesApplied, 0.001)
        assertEquals(1500.0, grossSummary.chargeableIncome, 0.001)
        assertEquals(150.0, grossSummary.estimatedTax, 0.001)
    }

    @Test
    fun taxCalculator_progressiveBracketsAndGranularSelectionClarity() {
        val txs = listOf(
            Transaction(id = "s1", type = "SALE", itemName = "Laptop", amount = 30_000.0, quantity = 10, unitPrice = 3_000.0),
            Transaction(id = "s2", type = "SALE", itemName = "Personal Gift", amount = 10_000.0, quantity = 1, unitPrice = 10_000.0),
            Transaction(id = "e1", type = "EXPENSE", itemName = "Laptop", amount = 5_000.0, quantity = 1, unitPrice = 5_000.0),
            Transaction(id = "e2", type = "EXPENSE", itemName = "Personal Lunch", amount = 2_000.0, quantity = 1, unitPrice = 2_000.0)
        )

        // Exclude personal sale (s2) and personal expense (e2)
        // Chargeable = 30,000 - 5,000 = 25,000
        // Custom brackets: 0..5,000 @ 0% = 0; 5,000..20,000 (15,000) @ 1% = 150; 20,000..35,000 (5,000) @ 3% = 150 => total 300
        val summary = TaxCalculatorUtils.calculateIncomeTax(
            transactions = txs,
            excludedTransactionIds = setOf("s2", "e2"),
            deductExpenses = true,
            mode = TaxRateMode.PROGRESSIVE,
            brackets = TaxCalculatorUtils.getPresetBrackets(TaxBracketPreset.MALAYSIA_RESIDENT)
        )

        assertEquals(30_000.0, summary.includedSales, 0.001)
        assertEquals(10_000.0, summary.excludedSales, 0.001)
        assertEquals(5_000.0, summary.includedExpenses, 0.001)
        assertEquals(2_000.0, summary.excludedExpenses, 0.001)
        assertEquals(25_000.0, summary.chargeableIncome, 0.001)
        assertEquals(300.0, summary.estimatedTax, 0.001)
        assertEquals(3, summary.bracketSlices.size)
        assertEquals(1, summary.productBreakdown.size)
        assertEquals("Laptop", summary.productBreakdown.first().itemName)
        assertEquals(300.0, summary.productBreakdown.first().estimatedTaxShare, 0.001)
    }

    @Test
    fun taxCalculator_periodFilterAndReportGeneration() {
        val q1 = Calendar.getInstance().apply { set(2026, Calendar.FEBRUARY, 10, 12, 0, 0) }.timeInMillis
        val q3 = Calendar.getInstance().apply { set(2026, Calendar.AUGUST, 15, 12, 0, 0) }.timeInMillis
        val prevYear = Calendar.getInstance().apply { set(2025, Calendar.MARCH, 5, 12, 0, 0) }.timeInMillis

        val txs = listOf(
            Transaction(id = "1", type = "SALE", itemName = "A", amount = 100.0, timestamp = q1),
            Transaction(id = "2", type = "SALE", itemName = "B", amount = 200.0, timestamp = q3),
            Transaction(id = "3", type = "SALE", itemName = "C", amount = 300.0, timestamp = prevYear)
        )

        assertEquals(listOf(2026, 2025), TaxCalculatorUtils.availableYears(txs))
        assertEquals(2, TaxCalculatorUtils.filterTransactionsByPeriod(txs, 2026, null).size)
        assertEquals(1, TaxCalculatorUtils.filterTransactionsByPeriod(txs, 2026, 1).size)
        assertEquals("A", TaxCalculatorUtils.filterTransactionsByPeriod(txs, 2026, 1).first().itemName)

        val summary = TaxCalculatorUtils.calculateIncomeTax(
            transactions = txs,
            mode = TaxRateMode.PROGRESSIVE,
            brackets = listOf(TaxBracket(100.0, 0.0), TaxBracket(null, 10.0))
        )
        val report = TaxCalculatorUtils.buildTaxReportText("Main Shop", "All Time", "RM", summary, "Custom")
        assertTrue(report.contains("Main Shop"))
        assertTrue(report.contains("Estimated Income Tax: RM 50.00"))
    }

    @Test
    fun taxCalculator_lhdnTaxFreeTierAndOtherIncomeBracketClarity() {
        val smallSale = listOf(
            Transaction(id = "s1", type = "SALE", itemName = "T-Shirt", amount = 2_000.0, quantity = 40, unitPrice = 50.0)
        )

        // Under RM 5,000 chargeable income: LHDN Resident tax is 0.0 with 3,000 remaining before 1% tier
        val underThreshold = TaxCalculatorUtils.calculateIncomeTax(
            transactions = smallSale,
            mode = TaxRateMode.PROGRESSIVE,
            brackets = TaxCalculatorUtils.getPresetBrackets(TaxBracketPreset.MALAYSIA_RESIDENT)
        )
        assertEquals(2_000.0, underThreshold.chargeableIncome, 0.001)
        assertEquals(0.0, underThreshold.estimatedTax, 0.001)
        assertEquals(5_000.0, underThreshold.taxFreeThreshold, 0.001)
        assertEquals(3_000.0, underThreshold.remainingBeforeTaxable, 0.001)
        assertEquals(0.0, underThreshold.marginalTaxRate, 0.001)

        // Adding RM 38,000 other salary -> 40,000 total chargeable:
        // 0..5k @ 0% = 0; 5k..20k (15k) @ 1% = 150; 20k..35k (15k) @ 3% = 450; 35k..40k (5k) @ 6% = 300 => RM 900
        val withSalary = TaxCalculatorUtils.calculateIncomeTax(
            transactions = smallSale,
            otherTaxableIncome = 38_000.0,
            mode = TaxRateMode.PROGRESSIVE,
            brackets = TaxCalculatorUtils.getPresetBrackets(TaxBracketPreset.MALAYSIA_RESIDENT)
        )
        assertEquals(40_000.0, withSalary.chargeableIncome, 0.001)
        assertEquals(900.0, withSalary.estimatedTax, 0.001)
        assertEquals(6.0, withSalary.marginalTaxRate, 0.001)
        assertEquals(0.0, withSalary.remainingBeforeTaxable, 0.001)
    }

    @Test
    fun appSettings_defaultsStockWarningsToEnabledAndSupportsDisabling() {
        val defaultSettings = StonksAppSettings()
        assertTrue(defaultSettings.stockWarningsEnabled)
        val disabled = defaultSettings.copy(stockWarningsEnabled = false)
        assertFalse(disabled.stockWarningsEnabled)
    }
}
