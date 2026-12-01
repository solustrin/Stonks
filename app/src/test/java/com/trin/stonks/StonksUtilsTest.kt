package com.trin.stonks

import com.trin.stonks.data.InventoryItem
import com.trin.stonks.data.InventoryStats
import com.trin.stonks.data.Transaction
import com.trin.stonks.utils.AppPreferences
import com.trin.stonks.utils.CalculationUtils
import com.trin.stonks.utils.CsvExportUtils
import com.trin.stonks.utils.JsonParser
import com.trin.stonks.utils.StockAdjustment
import com.trin.stonks.utils.TransactionSortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class StonksUtilsTest {

    @Test
    fun calculateInvoiceTotals_appliesDiscountBeforeTax() {
        val items = listOf(
            Triple("Coffee", 2, 15.0),
            Triple("Cake", 1, 20.0)
        )
        val totals = CalculationUtils.calculateInvoiceTotals(
            items = items,
            discount = 10.0,
            taxPercent = 6.0
        )

        assertEquals(50.0, totals.subtotal, 0.001)
        assertEquals(10.0, totals.discount, 0.001)
        assertEquals(40.0, totals.postDiscountTotal, 0.001)
        assertEquals(2.4, totals.taxAmount, 0.001)
        assertEquals(42.4, totals.totalDue, 0.001)
    }

    @Test
    fun calculateInvoiceTotals_clampsExcessiveDiscountToZero() {
        val items = listOf(Triple("Sticker", 1, 5.0))
        val totals = CalculationUtils.calculateInvoiceTotals(items, discount = 25.0, taxPercent = 10.0)

        assertEquals(0.0, totals.postDiscountTotal, 0.001)
        assertEquals(0.0, totals.taxAmount, 0.001)
        assertEquals(0.0, totals.totalDue, 0.001)
    }

    @Test
    fun groupTransactions_groupsByBatchIdAndSortsNewestFirst() {
        val tx1 = Transaction(id = "1", type = "SALE", itemName = "Item A", amount = 10.0, timestamp = 1000L, batchId = "batch-1")
        val tx2 = Transaction(id = "2", type = "SALE", itemName = "Item B", amount = 20.0, timestamp = 1000L, batchId = "batch-1")
        val tx3 = Transaction(id = "3", type = "EXPENSE", itemName = "Rent", amount = 500.0, timestamp = 2000L, batchId = "")

        val grouped = CalculationUtils.groupTransactions(listOf(tx1, tx2, tx3))

        assertEquals(2, grouped.size)
        assertEquals(listOf(tx3), grouped[0])
        assertEquals(listOf(tx1, tx2), grouped[1])
    }

    @Test
    fun sortTransactionGroups_supportsAllSortOrders() {
        val g1 = listOf(Transaction(id = "1", type = "SALE", itemName = "Small Old", amount = 15.0, timestamp = 1000L))
        val g2 = listOf(Transaction(id = "2", type = "SALE", itemName = "Big Mid", amount = 200.0, timestamp = 2000L))
        val g3 = listOf(Transaction(id = "3", type = "EXPENSE", itemName = "Medium New", amount = 50.0, timestamp = 3000L))
        val groups = listOf(g1, g2, g3)

        assertEquals(listOf(g3, g2, g1), CalculationUtils.sortTransactionGroups(groups, TransactionSortOrder.NEWEST))
        assertEquals(listOf(g1, g2, g3), CalculationUtils.sortTransactionGroups(groups, TransactionSortOrder.OLDEST))
        assertEquals(listOf(g2, g3, g1), CalculationUtils.sortTransactionGroups(groups, TransactionSortOrder.AMOUNT_DESC))
        assertEquals(listOf(g1, g3, g2), CalculationUtils.sortTransactionGroups(groups, TransactionSortOrder.AMOUNT_ASC))
    }

    @Test
    fun persistentUpdateInventory_resolvesInitialStateProperly() {
        assertFalse(AppPreferences.resolveInitialUpdateInventory(persistEnabled = false, savedValue = true))
        assertFalse(AppPreferences.resolveInitialUpdateInventory(persistEnabled = false, savedValue = false))
        assertTrue(AppPreferences.resolveInitialUpdateInventory(persistEnabled = true, savedValue = true))
        assertFalse(AppPreferences.resolveInitialUpdateInventory(persistEnabled = true, savedValue = false))
        assertTrue(AppPreferences.resolveInitialUpdateInventory(persistEnabled = false, savedValue = false, explicitOverride = true))
        assertFalse(AppPreferences.resolveInitialUpdateInventory(persistEnabled = true, savedValue = true, explicitOverride = false))
    }

    @Test
    fun appPreferences_sanitizesCurrencyAndLowStockThreshold() {
        assertEquals("RM", AppPreferences.sanitizeCurrencySymbol(null))
        assertEquals("RM", AppPreferences.sanitizeCurrencySymbol("   "))
        assertEquals("$", AppPreferences.sanitizeCurrencySymbol(" $ "))
        assertEquals("ABCDE", AppPreferences.sanitizeCurrencySymbol("ABCDEFGH"))

        assertEquals(1, AppPreferences.sanitizeLowStockThreshold(0))
        assertEquals(1, AppPreferences.sanitizeLowStockThreshold(-5))
        assertEquals(10, AppPreferences.sanitizeLowStockThreshold(10))
        assertEquals(9999, AppPreferences.sanitizeLowStockThreshold(50000))
    }

    @Test
    fun calculateStockAdjustmentsForEdit_handlesAllToggleAndMutationCases() {
        // Off -> Off: no adjustments
        assertEquals(
            emptyList<StockAdjustment>(),
            CalculationUtils.calculateStockAdjustmentsForEdit("Latte", "SALE", 2, false, "Latte", "SALE", 5, false)
        )

        // Off -> On (SALE): deducts new quantity
        assertEquals(
            listOf(StockAdjustment("Latte", -3)),
            CalculationUtils.calculateStockAdjustmentsForEdit("Latte", "SALE", 2, false, "Latte", "SALE", 3, true)
        )

        // On -> Off (SALE): restores old quantity
        assertEquals(
            listOf(StockAdjustment("Latte", 4)),
            CalculationUtils.calculateStockAdjustmentsForEdit("Latte", "SALE", 4, true, "Latte", "SALE", 4, false)
        )

        // On -> On same item (case-insensitive) qty changed from 2 to 5 (SALE): net -3
        assertEquals(
            listOf(StockAdjustment("latte", -3)),
            CalculationUtils.calculateStockAdjustmentsForEdit("Latte", "SALE", 2, true, "latte", "SALE", 5, true)
        )

        // On -> On same item switched SALE(2) -> EXPENSE(3): reverse +2 and add +3 = +5
        assertEquals(
            listOf(StockAdjustment("Beans", 5)),
            CalculationUtils.calculateStockAdjustmentsForEdit("Beans", "SALE", 2, true, "Beans", "EXPENSE", 3, true)
        )

        // On -> On renamed item: restores old item and adjusts new item
        assertEquals(
            listOf(StockAdjustment("Latte", 2), StockAdjustment("Mocha", -4)),
            CalculationUtils.calculateStockAdjustmentsForEdit("Latte", "SALE", 2, true, "Mocha", "SALE", 4, true)
        )
    }

    @Test
    fun currencyFormatting_handlesSymbolsAndSigns() {
        assertEquals("RM 12.50", CalculationUtils.formatCurrency(12.5, "RM"))
        assertEquals("-$ 8.00", CalculationUtils.formatCurrency(-8.0, "$"))
        assertEquals("+S$ 45.25", CalculationUtils.formatSignedCurrency(45.25, "S$"))
        assertEquals("-€ 3.10", CalculationUtils.formatSignedCurrency(-3.1, "€"))
    }

    @Test
    fun paymentBreakdown_calculatesSharesSortedDescending() {
        val txs = listOf(
            Transaction(id = "1", type = "SALE", itemName = "A", amount = 60.0, paymentType = "Cash"),
            Transaction(id = "2", type = "SALE", itemName = "B", amount = 40.0, paymentType = "QR"),
            Transaction(id = "3", type = "SALE", itemName = "C", amount = 20.0, paymentType = "Cash"),
            Transaction(id = "4", type = "EXPENSE", itemName = "Rent", amount = 500.0, paymentType = "Bank")
        )

        val breakdown = CalculationUtils.calculatePaymentBreakdown(txs, "SALE")
        assertEquals(2, breakdown.size)
        assertEquals("Cash", breakdown[0].paymentType)
        assertEquals(80.0, breakdown[0].totalAmount, 0.001)
        assertEquals(2, breakdown[0].transactionCount)
        assertEquals(80f / 120f, breakdown[0].share, 0.001f)
        assertEquals("QR", breakdown[1].paymentType)
        assertEquals(40.0, breakdown[1].totalAmount, 0.001)
    }

    @Test
    fun todaySummary_includesOnlyTransactionsFromCurrentDay() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val earlierToday = now - 2 * 60 * 60 * 1000L
        val yesterday = now - 24 * 60 * 60 * 1000L

        val txs = listOf(
            Transaction(id = "1", type = "SALE", itemName = "A", amount = 100.0, timestamp = earlierToday),
            Transaction(id = "2", type = "EXPENSE", itemName = "B", amount = 35.0, timestamp = now),
            Transaction(id = "3", type = "SALE", itemName = "Old", amount = 999.0, timestamp = yesterday)
        )

        val summary = CalculationUtils.calculateTodaySummary(txs, nowMillis = now)
        assertEquals(100.0, summary.revenue, 0.001)
        assertEquals(35.0, summary.expenses, 0.001)
        assertEquals(65.0, summary.netProfit, 0.001)
        assertEquals(2, summary.transactionCount)
    }

    @Test
    fun calculatorOperations_andFormatting_handleEdgeCases() {
        assertEquals(15.0, CalculationUtils.evaluateBinaryOperation(10.0, 5.0, "+")!!, 0.0001)
        assertEquals(5.0, CalculationUtils.evaluateBinaryOperation(10.0, 5.0, "-")!!, 0.0001)
        assertEquals(50.0, CalculationUtils.evaluateBinaryOperation(10.0, 5.0, "×")!!, 0.0001)
        assertEquals(2.0, CalculationUtils.evaluateBinaryOperation(10.0, 5.0, "÷")!!, 0.0001)
        assertNull(CalculationUtils.evaluateBinaryOperation(10.0, 0.0, "÷"))

        assertEquals("5", CalculationUtils.formatCalculatorNumber(5.0))
        assertEquals("0", CalculationUtils.formatCalculatorNumber(-0.0))
        assertEquals("0.3", CalculationUtils.formatCalculatorNumber(0.1 + 0.2))
        assertEquals("Error", CalculationUtils.formatCalculatorNumber(Double.NaN))
    }

    @Test
    fun csvExport_escapesCommasQuotesAndNewlines() {
        val tx = Transaction(
            id = "t1",
            type = "SALE",
            itemName = "Widget, \"Pro\"",
            amount = 25.5,
            quantity = 1,
            unitPrice = 25.5,
            createdBy = "Alex",
            paymentType = "Cash",
            timestamp = 1700000000000L,
            note = "Line 1\nLine 2"
        )
        val csv = CsvExportUtils.buildTransactionsCsv(listOf(tx))

        assertTrue(csv.startsWith("Date,Type,Item,Quantity,Unit Price,Total Amount,Created By,Payment Type,Batch ID,Affects Stock,Note,Receipt URL"))
        assertTrue(csv.contains("\"Widget, \"\"Pro\"\"\""))
        assertTrue(csv.contains("\"Line 1\nLine 2\""))
    }

    @Test
    fun inventoryCsvExport_formatsStockValueAndEscapesNames() {
        val item = InventoryItem(id = "i1", name = "Coffee, \"Roast\"", defaultPrice = 12.5, currentStock = 8)
        val stats = InventoryStats(item = item, totalRevenue = 250.0, totalCost = 90.0, netProfit = 160.0)
        val csv = CsvExportUtils.buildInventoryCsv(listOf(stats))

        assertTrue(csv.startsWith("Item Name,Unit Price,Current Stock,Stock Value,Total Cost,Total Revenue,Net Profit"))
        assertTrue(csv.contains("\"Coffee, \"\"Roast\"\"\",12.50,8,100.00,90.00,250.00,160.00"))
    }

    @Test
    fun jsonParser_parsesValidGoogleServicesJsonAndRejectsInvalid() {
        val validJson = """
            {
              "project_info": {
                "project_id": "stonks-demo"
              },
              "client": [
                {
                  "client_info": {
                    "mobilesdk_app_id": "1:123456:android:abcdef"
                  },
                  "api_key": [
                    { "current_key": "AIzaSyTestKey" }
                  ],
                  "services": {}
                }
              ]
            }
        """.trimIndent()

        val config = JsonParser.parseGoogleServicesJson(validJson)
        assertNotNull(config)
        assertEquals("stonks-demo", config?.projectId)
        assertEquals("1:123456:android:abcdef", config?.appId)
        assertEquals("AIzaSyTestKey", config?.apiKey)

        assertNull(JsonParser.parseGoogleServicesJson("{ invalid json"))
    }
}
