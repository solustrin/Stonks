package com.trin.stonks

import com.trin.stonks.data.AllTimeGrouping
import com.trin.stonks.data.ChartPeriod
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
        assertEquals("RM 12,345.67", CalculationUtils.formatCurrency(12_345.67, "RM"))
        assertEquals("-$ 8.00", CalculationUtils.formatCurrency(-8.0, "$"))
        assertEquals("+S$ 45.25", CalculationUtils.formatSignedCurrency(45.25, "S$"))
        assertEquals("-€ 3.10", CalculationUtils.formatSignedCurrency(-3.1, "€"))

        assertEquals("RM 9,999.50", CalculationUtils.formatCompactCurrency(9_999.50, "RM"))
        assertEquals("RM 38K", CalculationUtils.formatCompactCurrency(38_000.0, "RM"))
        assertEquals("RM 29M", CalculationUtils.formatCompactCurrency(29_000_000.0, "RM"))
        assertEquals("-RM 3.5M", CalculationUtils.formatCompactCurrency(-3_500_000.0, "RM"))
        assertEquals("RM 1.25B", CalculationUtils.formatCompactCurrency(1_250_000_000.0, "RM"))
        assertEquals("+RM 26M", CalculationUtils.formatCompactSignedCurrency(26_000_000.0, "RM"))
        assertEquals("-RM 12.5K", CalculationUtils.formatCompactSignedCurrency(-12_500.0, "RM"))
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
    fun calendarPeriodChartBuckets_enforceExactCalendarWindowsAndAllTimeGrouping() {
        // Fixed reference: Wednesday, 18 Nov 2026 at 14:35:00 (November has 30 days, Mon of this week = 16 Nov)
        fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long {
            return Calendar.getInstance().apply {
                set(year, month, day, hour, minute, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val now = at(2026, Calendar.NOVEMBER, 18, 14, 35)

        val txs = listOf(
            // Within THIS hour (14:00 - 14:59 on 18 Nov)
            Transaction(id = "h1", type = "SALE", itemName = "Latte", amount = 50.0, timestamp = at(2026, Calendar.NOVEMBER, 18, 14, 15)),
            // Earlier TODAY (10:00 on 18 Nov -> excluded from HOUR, included in DAY/WEEK/MONTH/YEAR/ALL_TIME)
            Transaction(id = "d1", type = "SALE", itemName = "Cake", amount = 120.0, timestamp = at(2026, Calendar.NOVEMBER, 18, 10, 0)),
            // Monday of THIS week (16 Nov -> excluded from DAY, included in WEEK Mon slot)
            Transaction(id = "w1", type = "EXPENSE", itemName = "Beans", amount = 40.0, timestamp = at(2026, Calendar.NOVEMBER, 16, 9, 0)),
            // Sunday of PREVIOUS week (15 Nov -> excluded from WEEK, included in MONTH day 15)
            Transaction(id = "m1", type = "SALE", itemName = "Merch", amount = 200.0, timestamp = at(2026, Calendar.NOVEMBER, 15, 18, 0)),
            // Earlier THIS year (March 2026 -> excluded from MONTH, included in YEAR Mar slot)
            Transaction(id = "y1", type = "SALE", itemName = "Wholesale", amount = 500.0, timestamp = at(2026, Calendar.MARCH, 5, 12, 0)),
            // PREVIOUS year (2025 -> excluded from YEAR, included in ALL_TIME)
            Transaction(id = "a1", type = "SALE", itemName = "Legacy", amount = 1000.0, timestamp = at(2025, Calendar.DECEMBER, 20, 12, 0)),
            // Pending tx right now -> must NEVER count in realized charts
            Transaction(id = "p1", type = "SALE", itemName = "Pending", amount = 9999.0, timestamp = now, status = Transaction.STATUS_PENDING)
        )

        // 1. HOUR: strictly 14:00..14:59 (6 ten-minute slots)
        val hourBuckets = CalculationUtils.buildPeriodChartBuckets(txs, ChartPeriod.HOUR, nowMillis = now)
        assertEquals(6, hourBuckets.size)
        assertEquals("14:00", hourBuckets[0].label)
        assertEquals("14:10", hourBuckets[1].label)
        assertEquals(50.0, hourBuckets[1].netProfit, 0.001)
        assertEquals(50.0, hourBuckets.sumOf { it.netProfit }, 0.001)

        // 2. DAY (Today): strictly 18 Nov 00:00..23:59 (24 hourly slots)
        val dayBuckets = CalculationUtils.buildPeriodChartBuckets(txs, ChartPeriod.DAY, nowMillis = now)
        assertEquals(24, dayBuckets.size)
        assertEquals(120.0, dayBuckets[10].netProfit, 0.001)
        assertEquals(50.0, dayBuckets[14].netProfit, 0.001)
        assertEquals(170.0, dayBuckets.sumOf { it.netProfit }, 0.001)

        // 3. WEEK: strictly Mon 16 Nov .. Sun 22 Nov (7 days Mon..Sun)
        val weekBuckets = CalculationUtils.buildPeriodChartBuckets(txs, ChartPeriod.WEEK, nowMillis = now)
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), weekBuckets.map { it.label })
        assertEquals(-40.0, weekBuckets[0].netProfit, 0.001) // Mon 16 Nov
        assertEquals(170.0, weekBuckets[2].netProfit, 0.001) // Wed 18 Nov
        assertEquals(130.0, weekBuckets.sumOf { it.netProfit }, 0.001) // Excludes Sun 15 Nov (200.0)

        // 4. MONTH: strictly 1 Nov .. 30 Nov (30 days for November!)
        val monthBuckets = CalculationUtils.buildPeriodChartBuckets(txs, ChartPeriod.MONTH, nowMillis = now)
        assertEquals(30, monthBuckets.size)
        assertEquals("1", monthBuckets.first().label)
        assertEquals("30", monthBuckets.last().label)
        assertEquals(200.0, monthBuckets[14].netProfit, 0.001) // Day 15
        assertEquals(-40.0, monthBuckets[15].netProfit, 0.001) // Day 16
        assertEquals(170.0, monthBuckets[17].netProfit, 0.001) // Day 18
        assertEquals(330.0, monthBuckets.sumOf { it.netProfit }, 0.001) // Excludes March 2026

        // 5. YEAR: strictly Jan..Dec 2026 (12 months)
        val yearBuckets = CalculationUtils.buildPeriodChartBuckets(txs, ChartPeriod.YEAR, nowMillis = now)
        assertEquals(12, yearBuckets.size)
        assertEquals("Jan", yearBuckets.first().label)
        assertEquals("Dec", yearBuckets.last().label)
        assertEquals(500.0, yearBuckets[2].netProfit, 0.001) // Mar
        assertEquals(330.0, yearBuckets[10].netProfit, 0.001) // Nov
        assertEquals(830.0, yearBuckets.sumOf { it.netProfit }, 0.001) // Excludes 2025

        // 6. ALL_TIME: includes 2025 + 2026 grouped cleanly by YEAR or MONTH
        val allTimeByYear = CalculationUtils.buildPeriodChartBuckets(txs, ChartPeriod.ALL_TIME, AllTimeGrouping.YEAR, nowMillis = now)
        assertEquals(listOf("2025", "2026"), allTimeByYear.map { it.label })
        assertEquals(1000.0, allTimeByYear[0].netProfit, 0.001)
        assertEquals(830.0, allTimeByYear[1].netProfit, 0.001)

        val allTimeByMonth = CalculationUtils.buildPeriodChartBuckets(txs, ChartPeriod.ALL_TIME, AllTimeGrouping.MONTH, nowMillis = now)
        assertEquals(3, allTimeByMonth.size)
        assertEquals(1830.0, allTimeByMonth.sumOf { it.netProfit }, 0.001)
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
