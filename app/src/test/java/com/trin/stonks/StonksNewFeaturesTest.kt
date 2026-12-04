package com.trin.stonks

import com.trin.stonks.data.CloudInvoice
import com.trin.stonks.data.CloudInvoiceItem
import com.trin.stonks.data.LocalRepository
import com.trin.stonks.data.StorageMode
import com.trin.stonks.data.Transaction
import com.trin.stonks.ui.theme.StonksAccentTheme
import com.trin.stonks.utils.AesGcmDataCipher
import com.trin.stonks.utils.BackupEncryptionUtils
import com.trin.stonks.utils.CalculationUtils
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
import javax.crypto.KeyGenerator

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

    @Test
    fun localRepository_encryptsDatabaseAndReceiptsAtRestAndMigratesLegacyPlaintext() = runBlocking {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val cipher = AesGcmDataCipher { key }

        val dbFile = File(tempFolder.root, "encrypted_db.json")
        val receiptDir = File(tempFolder.root, "enc_receipts")

        // 1. Seed legacy plaintext DB first
        val legacyRepo = LocalRepository(dbFile, receiptDir, cipher = null)
        val wsId = legacyRepo.createWorkspace("Secret Shop", "Owner", "Cash")
        legacyRepo.currentWorkspaceId = wsId
        legacyRepo.insert(Transaction(id = "t1", type = "SALE", itemName = "Confidential Item", amount = 999.0))
        assertTrue(dbFile.readText().contains("Confidential Item"))
        assertFalse(cipher.isEncrypted(dbFile.readBytes()))

        // 2. Re-open with AES-256-GCM cipher -> migrates to encrypted format automatically
        val encryptedRepo = LocalRepository(dbFile, receiptDir, cipher = cipher)
        encryptedRepo.currentWorkspaceId = wsId
        assertEquals(1, encryptedRepo.getAllTransactions().first().size)
        assertEquals("Confidential Item", encryptedRepo.getAllTransactions().first().first().itemName)

        // Verify disk file is now encrypted ciphertext with zero plaintext leakage
        val diskBytes = dbFile.readBytes()
        assertTrue(cipher.isEncrypted(diskBytes))
        assertFalse(String(diskBytes, Charsets.UTF_8).contains("Confidential Item"))

        // 3. Verify local receipt photo bytes are encrypted at rest and round-trip cleanly
        val rawJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 10, 20, 30, 40, 50)
        val ref = encryptedRepo.uploadReceipt(rawJpeg)
        assertNotNull(ref)
        val storedFile = LocalReceiptStorage.resolveLocalFile(receiptDir, ref!!)
        assertNotNull(storedFile)
        assertTrue(cipher.isEncrypted(storedFile!!.readBytes()))
        val decryptedReceipt = LocalReceiptStorage.readReceiptBytes(receiptDir, ref, cipher)
        assertNotNull(decryptedReceipt)
        assertEquals(rawJpeg.toList(), decryptedReceipt!!.toList())
    }

    @Test
    fun backupEncryption_roundTripsWithPassphraseAndRejectsWrongPassphrase() {
        val sampleJson = """{"version":1,"workspaces":[{"id":"w1","name":"Encrypted Shop"}]}"""
        val encrypted = BackupEncryptionUtils.encryptBackup(sampleJson, "SuperSecret#2026")

        assertTrue(BackupEncryptionUtils.isEncryptedBackup(encrypted))
        assertFalse(encrypted.contains("Encrypted Shop"))

        val ok = BackupEncryptionUtils.decryptBackup(encrypted, "SuperSecret#2026")
        assertTrue(ok.isSuccess)
        assertEquals(sampleJson, ok.getOrNull())

        val bad = BackupEncryptionUtils.decryptBackup(encrypted, "WrongPassword")
        assertTrue(bad.isFailure)
    }

    @Test
    fun accentTheme_parsesIdsAndDefaultsToEmerald() {
        assertEquals(StonksAccentTheme.EMERALD, StonksAppSettings().accentTheme)
        assertEquals(StonksAccentTheme.BLUE, StonksAccentTheme.fromId("blue"))
        assertEquals(StonksAccentTheme.PURPLE, StonksAccentTheme.fromId("PURPLE"))
        assertEquals(StonksAccentTheme.ROSE, StonksAccentTheme.fromId("rose"))
        assertEquals(StonksAccentTheme.AMBER, StonksAccentTheme.fromId("amber"))
        assertEquals(StonksAccentTheme.EMERALD, StonksAccentTheme.fromId("unknown"))
        assertEquals(5, StonksAccentTheme.entries.map { it.launcherAliasSuffix }.distinct().size)
    }

    @Test
    fun pendingInvoiceTransactions_excludedFromTaxUntilMarkedPaid() = runBlocking {
        val dbFile = File(tempFolder.root, "pending_inv.json")
        val receiptDir = File(tempFolder.root, "pending_receipts")
        val repo = LocalRepository(dbFile, receiptDir)
        val wsId = repo.createWorkspace("Studio", "Owner", "Bank Transfer")
        repo.currentWorkspaceId = wsId

        val paidSale = Transaction(
            id = "p1",
            type = "SALE",
            itemName = "Paid Service",
            amount = 1000.0,
            status = Transaction.STATUS_PAID
        )
        val pendingSale = Transaction(
            id = "p2",
            type = "SALE",
            itemName = "Unpaid Invoice Item",
            amount = 5000.0,
            status = Transaction.STATUS_PENDING,
            invoiceNumber = "INV-0001"
        )
        repo.insert(paidSale)
        repo.insert(pendingSale)

        val beforePaid = TaxCalculatorUtils.calculateIncomeTax(
            transactions = repo.getAllTransactions().first(),
            mode = TaxRateMode.FLAT,
            flatRatePercent = 10.0
        )
        assertEquals(1000.0, beforePaid.includedSales, 0.001)
        assertEquals(100.0, beforePaid.estimatedTax, 0.001)

        // Marking INV-0001 Paid immediately unlocks the pending sale into realized sales & tax
        repo.updateTransactionsStatusByInvoice("INV-0001", Transaction.STATUS_PAID)
        val afterPaid = TaxCalculatorUtils.calculateIncomeTax(
            transactions = repo.getAllTransactions().first(),
            mode = TaxRateMode.FLAT,
            flatRatePercent = 10.0
        )
        assertEquals(6000.0, afterPaid.includedSales, 0.001)
        assertEquals(600.0, afterPaid.estimatedTax, 0.001)
    }

    @Test
    fun pendingInvoiceEdit_replacesPendingLedgerEntriesAndReconcilesReservedStock() = runBlocking {
        val dbFile = File(tempFolder.root, "inv_edit_db.json")
        val receiptDir = File(tempFolder.root, "inv_edit_receipts")
        val repo = LocalRepository(dbFile, receiptDir)
        val wsId = repo.createWorkspace("Roastery", "Owner", "Invoice")
        repo.currentWorkspaceId = wsId

        repo.addInventoryItem("Matcha Latte Kit", 48.0, 20)
        val skuId = repo.getInventoryItemIdByName("Matcha Latte Kit")
        assertNotNull(skuId)

        // Initial unpaid invoice reserves 5 units (stock: 20 -> 15)
        val initialInvoice = CloudInvoice(
            invoiceNumber = "INV-0099",
            clientName = "Nadia Studio",
            totalDue = 240.0,
            items = listOf(CloudInvoiceItem("Matcha Latte Kit", 5, 48.0)),
            status = "UNPAID"
        )
        repo.saveInvoiceToCloud(initialInvoice)
        repo.insert(
            Transaction(
                type = "SALE",
                itemName = "Matcha Latte Kit",
                amount = 240.0,
                quantity = 5,
                unitPrice = 48.0,
                createdBy = "Owner",
                paymentType = "Invoice",
                affectsStock = true,
                status = Transaction.STATUS_PENDING,
                invoiceNumber = "INV-0099"
            )
        )
        repo.adjustStock(skuId!!, CalculationUtils.calculateStockDelta("SALE", 5))
        assertEquals(15, repo.getInventoryFlow().first().first().currentStock)

        // Editing INV-0099 from 5 -> 8 units reverses the old -5 and applies -8 (stock: 20 -> 12)
        val removed = repo.deletePendingTransactionsByInvoice("INV-0099")
        assertEquals(1, removed.size)
        removed.forEach { tx ->
            if (tx.affectsStock) {
                repo.adjustStock(skuId, -CalculationUtils.calculateStockDelta(tx.type, tx.quantity))
            }
        }
        assertEquals(20, repo.getInventoryFlow().first().first().currentStock)

        val editedInvoice = initialInvoice.copy(
            totalDue = 384.0,
            items = listOf(CloudInvoiceItem("Matcha Latte Kit", 8, 48.0))
        )
        repo.saveInvoiceToCloud(editedInvoice)
        repo.insert(
            Transaction(
                type = "SALE",
                itemName = "Matcha Latte Kit",
                amount = 384.0,
                quantity = 8,
                unitPrice = 48.0,
                createdBy = removed.first().createdBy,
                paymentType = removed.first().paymentType,
                affectsStock = true,
                status = Transaction.STATUS_PENDING,
                invoiceNumber = "INV-0099"
            )
        )
        repo.adjustStock(skuId, CalculationUtils.calculateStockDelta("SALE", 8))

        assertEquals(12, repo.getInventoryFlow().first().first().currentStock)
        val txs = repo.getAllTransactions().first()
        assertEquals(1, txs.size)
        assertEquals(384.0, txs.first().amount, 0.001)
        assertEquals(8, txs.first().quantity)
    }
}
