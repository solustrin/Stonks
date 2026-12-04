package com.trin.stonks.utils

import com.trin.stonks.data.AllTimeGrouping
import com.trin.stonks.data.ChartPeriod
import com.trin.stonks.data.Transaction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class InvoiceTotals(
    val subtotal: Double,
    val discount: Double,
    val postDiscountTotal: Double,
    val taxAmount: Double,
    val totalDue: Double
)

data class StockAdjustment(
    val itemName: String,
    val delta: Int
)

data class PaymentBreakdown(
    val paymentType: String,
    val totalAmount: Double,
    val transactionCount: Int,
    val share: Float
)

data class DailySummary(
    val revenue: Double,
    val expenses: Double,
    val netProfit: Double,
    val transactionCount: Int
)

data class ChartBucket(
    val label: String,
    val detailLabel: String,
    val netProfit: Double,
    val transactionCount: Int
)

enum class TransactionSortOrder(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    AMOUNT_DESC("Amount (High to Low)"),
    AMOUNT_ASC("Amount (Low to High)")
}

object CalculationUtils {
    fun calculateInvoiceTotals(
        items: List<Triple<String, Int, Double>>,
        discount: Double,
        taxPercent: Double
    ): InvoiceTotals {
        val subtotal = items.sumOf { (_, qty, price) -> qty * price }
        val safeDiscount = discount.coerceAtLeast(0.0)
        val safeTaxPercent = taxPercent.coerceAtLeast(0.0)
        val postDiscountTotal = (subtotal - safeDiscount).coerceAtLeast(0.0)
        val taxAmount = postDiscountTotal * (safeTaxPercent / 100.0)
        val totalDue = postDiscountTotal + taxAmount
        return InvoiceTotals(
            subtotal = subtotal,
            discount = safeDiscount,
            postDiscountTotal = postDiscountTotal,
            taxAmount = taxAmount,
            totalDue = totalDue
        )
    }

    fun groupTransactions(transactions: List<Transaction>): List<List<Transaction>> {
        val groups = linkedMapOf<String, MutableList<Transaction>>()
        val ungrouped = mutableListOf<Transaction>()

        for (tx in transactions) {
            if (tx.batchId.isNotEmpty()) {
                groups.getOrPut(tx.batchId) { mutableListOf() }.add(tx)
            } else {
                ungrouped.add(tx)
            }
        }

        val result = groups.values.map { it.toList() }.toMutableList()
        result.addAll(ungrouped.map { listOf(it) })
        result.sortByDescending { group -> group.minOf { it.timestamp } }
        return result
    }

    fun sortTransactionGroups(
        groups: List<List<Transaction>>,
        sortOrder: TransactionSortOrder
    ): List<List<Transaction>> {
        return when (sortOrder) {
            TransactionSortOrder.NEWEST -> groups.sortedByDescending { g -> g.minOf { it.timestamp } }
            TransactionSortOrder.OLDEST -> groups.sortedBy { g -> g.minOf { it.timestamp } }
            TransactionSortOrder.AMOUNT_DESC -> groups.sortedByDescending { g -> g.sumOf { it.amount } }
            TransactionSortOrder.AMOUNT_ASC -> groups.sortedBy { g -> g.sumOf { it.amount } }
        }
    }

    fun calculateStockDelta(type: String, quantity: Int): Int {
        val safeQty = quantity.coerceAtLeast(0)
        return if (type == "SALE") -safeQty else safeQty
    }

    /**
     * Computes exact inventory adjustments required when an existing transaction is edited,
     * including toggling affectsStock ON/OFF, changing type (SALE <-> EXPENSE), quantity, or item name.
     */
    fun calculateStockAdjustmentsForEdit(
        oldItemName: String,
        oldType: String,
        oldQty: Int,
        oldAffectsStock: Boolean,
        newItemName: String,
        newType: String,
        newQty: Int,
        newAffectsStock: Boolean
    ): List<StockAdjustment> {
        if (!oldAffectsStock && !newAffectsStock) return emptyList()

        val reversal = if (oldAffectsStock) -calculateStockDelta(oldType, oldQty) else 0
        val newDelta = if (newAffectsStock) calculateStockDelta(newType, newQty) else 0

        if (oldAffectsStock && newAffectsStock && oldItemName.equals(newItemName, ignoreCase = true)) {
            val netDelta = reversal + newDelta
            return if (netDelta != 0) listOf(StockAdjustment(newItemName, netDelta)) else emptyList()
        }

        val adjustments = mutableListOf<StockAdjustment>()
        if (reversal != 0 && oldItemName.isNotBlank()) {
            adjustments.add(StockAdjustment(oldItemName, reversal))
        }
        if (newDelta != 0 && newItemName.isNotBlank()) {
            adjustments.add(StockAdjustment(newItemName, newDelta))
        }
        return adjustments
    }

    fun calculatePaymentBreakdown(
        transactions: List<Transaction>,
        typeFilter: String = "SALE"
    ): List<PaymentBreakdown> {
        val matching = transactions.filter { it.type == typeFilter && it.isPaid }
        val grandTotal = matching.sumOf { it.amount }
        if (grandTotal <= 0.0) return emptyList()

        return matching
            .groupBy { it.paymentType.ifBlank { "Other" } }
            .map { (method, list) ->
                val sum = list.sumOf { it.amount }
                PaymentBreakdown(
                    paymentType = method,
                    totalAmount = sum,
                    transactionCount = list.size,
                    share = (sum / grandTotal).toFloat().coerceIn(0f, 1f)
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    fun calculateTodaySummary(
        transactions: List<Transaction>,
        nowMillis: Long = System.currentTimeMillis()
    ): DailySummary {
        val startOfDay = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val endOfDay = startOfDay + 24 * 60 * 60 * 1000L
        val todayTxs = transactions.filter { it.isPaid && it.timestamp in startOfDay until endOfDay }
        val rev = todayTxs.filter { it.type == "SALE" }.sumOf { it.amount }
        val exp = todayTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        return DailySummary(
            revenue = rev,
            expenses = exp,
            netProfit = rev - exp,
            transactionCount = todayTxs.size
        )
    }

    /**
     * Returns the exact calendar [startInclusive, endExclusive) bounds in epoch millis for [period],
     * or null for [ChartPeriod.ALL_TIME].
     */
    fun getPeriodBounds(
        period: ChartPeriod,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Long>? {
        if (period == ChartPeriod.ALL_TIME) return null
        val startCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
        }
        when (period) {
            ChartPeriod.HOUR -> {
                startCal.set(Calendar.MINUTE, 0)
                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.HOUR_OF_DAY, 1)
            }
            ChartPeriod.DAY -> {
                startCal.set(Calendar.HOUR_OF_DAY, 0)
                startCal.set(Calendar.MINUTE, 0)
                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.DAY_OF_MONTH, 1)
            }
            ChartPeriod.WEEK -> {
                startCal.set(Calendar.HOUR_OF_DAY, 0)
                startCal.set(Calendar.MINUTE, 0)
                val dow = startCal.get(Calendar.DAY_OF_WEEK)
                val daysFromMonday = (dow - Calendar.MONDAY + 7) % 7
                startCal.add(Calendar.DAY_OF_MONTH, -daysFromMonday)
                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.DAY_OF_MONTH, 7)
            }
            ChartPeriod.MONTH -> {
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                startCal.set(Calendar.HOUR_OF_DAY, 0)
                startCal.set(Calendar.MINUTE, 0)
                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.MONTH, 1)
            }
            ChartPeriod.YEAR -> {
                startCal.set(Calendar.MONTH, Calendar.JANUARY)
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                startCal.set(Calendar.HOUR_OF_DAY, 0)
                startCal.set(Calendar.MINUTE, 0)
                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.YEAR, 1)
            }
            ChartPeriod.ALL_TIME -> return null
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    /**
     * Human-readable label describing the active calendar window (e.g., "Mon 30 Nov – Sun 6 Dec" or "December 2026 (1–31)").
     */
    fun getPeriodRangeLabel(
        period: ChartPeriod,
        allTimeGrouping: AllTimeGrouping = AllTimeGrouping.MONTH,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val locale = Locale.getDefault()
        val bounds = getPeriodBounds(period, nowMillis)
        return when (period) {
            ChartPeriod.HOUR -> {
                val start = Calendar.getInstance().apply { timeInMillis = bounds!!.first }
                val hr = String.format(Locale.US, "%02d", start.get(Calendar.HOUR_OF_DAY))
                "This hour • $hr:00 – $hr:59"
            }
            ChartPeriod.DAY -> {
                val fmt = SimpleDateFormat("EEE, d MMM yyyy", locale)
                "Today • ${fmt.format(Date(bounds!!.first))}"
            }
            ChartPeriod.WEEK -> {
                val fmt = SimpleDateFormat("d MMM", locale)
                val endInclusive = bounds!!.second - 1L
                "This week • ${fmt.format(Date(bounds.first))} – ${fmt.format(Date(endInclusive))}"
            }
            ChartPeriod.MONTH -> {
                val start = Calendar.getInstance().apply { timeInMillis = bounds!!.first }
                val monthFmt = SimpleDateFormat("MMMM yyyy", locale)
                val maxDay = start.getActualMaximum(Calendar.DAY_OF_MONTH)
                "${monthFmt.format(start.time)} (1 – $maxDay)"
            }
            ChartPeriod.YEAR -> {
                val start = Calendar.getInstance().apply { timeInMillis = bounds!!.first }
                "Year ${start.get(Calendar.YEAR)} (Jan – Dec)"
            }
            ChartPeriod.ALL_TIME -> "All time • Grouped ${allTimeGrouping.label.lowercase(locale)}"
        }
    }

    /**
     * Filters paid transactions strictly within the current calendar period (or all paid transactions for ALL_TIME).
     */
    fun filterTransactionsForPeriod(
        transactions: List<Transaction>,
        period: ChartPeriod,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Transaction> {
        val bounds = getPeriodBounds(period, nowMillis)
            ?: return transactions.filter { it.isPaid }
        val (startInclusive, endExclusive) = bounds
        return transactions.filter { it.isPaid && it.timestamp in startInclusive until endExclusive }
    }

    /**
     * Builds complete, chronologically ordered calendar chart buckets for [period].
     * - HOUR: 6 ten-minute slots within this clock hour (:00 .. :50)
     * - DAY: 24 hourly slots within today (00:00 .. 23:00)
     * - WEEK: 7 days Mon .. Sun of this calendar week
     * - MONTH: Days 1 .. 28/30/31 of this calendar month
     * - YEAR: 12 months Jan .. Dec of this calendar year
     * - ALL_TIME: All paid transactions grouped chronologically by [allTimeGrouping]
     */
    fun buildPeriodChartBuckets(
        transactions: List<Transaction>,
        period: ChartPeriod,
        allTimeGrouping: AllTimeGrouping = AllTimeGrouping.MONTH,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ChartBucket> {
        val locale = Locale.getDefault()
        val filtered = filterTransactionsForPeriod(transactions, period, nowMillis)
        if (period == ChartPeriod.ALL_TIME) {
            if (filtered.isEmpty()) return emptyList()
            val cal = Calendar.getInstance().apply { firstDayOfWeek = Calendar.MONDAY }
            val yearsSpan = filtered.map {
                cal.timeInMillis = it.timestamp
                cal.get(Calendar.YEAR)
            }.distinct().size

            val dayShortFmt = SimpleDateFormat(if (yearsSpan > 1) "d MMM yy" else "d MMM", locale)
            val dayDetailFmt = SimpleDateFormat("EEE, d MMM yyyy", locale)
            val monthShortFmt = SimpleDateFormat("MMM yy", locale)
            val monthDetailFmt = SimpleDateFormat("MMMM yyyy", locale)
            val yearFmt = SimpleDateFormat("yyyy", locale)

            data class GroupKey(val sortKey: Long, val shortLabel: String, val detailLabel: String)
            val grouped = linkedMapOf<Long, Pair<GroupKey, MutableList<Transaction>>>()

            filtered.sortedBy { it.timestamp }.forEach { tx ->
                cal.timeInMillis = tx.timestamp
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)

                val key = when (allTimeGrouping) {
                    AllTimeGrouping.DAY -> {
                        val ms = cal.timeInMillis
                        val d = Date(ms)
                        GroupKey(ms, dayShortFmt.format(d), dayDetailFmt.format(d))
                    }
                    AllTimeGrouping.WEEK -> {
                        val dow = cal.get(Calendar.DAY_OF_WEEK)
                        val daysFromMonday = (dow - Calendar.MONDAY + 7) % 7
                        cal.add(Calendar.DAY_OF_MONTH, -daysFromMonday)
                        val ms = cal.timeInMillis
                        val endCal = Calendar.getInstance().apply {
                            timeInMillis = ms
                            add(Calendar.DAY_OF_MONTH, 6)
                        }
                        GroupKey(
                            ms,
                            dayShortFmt.format(Date(ms)),
                            "Week ${dayShortFmt.format(Date(ms))} – ${dayShortFmt.format(endCal.time)}"
                        )
                    }
                    AllTimeGrouping.MONTH -> {
                        cal.set(Calendar.DAY_OF_MONTH, 1)
                        val ms = cal.timeInMillis
                        val d = Date(ms)
                        GroupKey(ms, monthShortFmt.format(d), monthDetailFmt.format(d))
                    }
                    AllTimeGrouping.YEAR -> {
                        cal.set(Calendar.MONTH, Calendar.JANUARY)
                        cal.set(Calendar.DAY_OF_MONTH, 1)
                        val ms = cal.timeInMillis
                        val y = yearFmt.format(Date(ms))
                        GroupKey(ms, y, "Year $y")
                    }
                }
                val entry = grouped.getOrPut(key.sortKey) { key to mutableListOf() }
                entry.second.add(tx)
            }

            return grouped.values
                .sortedBy { it.first.sortKey }
                .map { (key, txs) ->
                    ChartBucket(
                        label = key.shortLabel,
                        detailLabel = key.detailLabel,
                        netProfit = txs.sumOf { if (it.type == "SALE") it.amount else -it.amount },
                        transactionCount = txs.size
                    )
                }
        }

        val (startMillis, _) = getPeriodBounds(period, nowMillis)!!
        val startCal = Calendar.getInstance().apply {
            timeInMillis = startMillis
            firstDayOfWeek = Calendar.MONDAY
        }
        val txCal = Calendar.getInstance().apply { firstDayOfWeek = Calendar.MONDAY }

        return when (period) {
            ChartPeriod.HOUR -> {
                val hr = String.format(Locale.US, "%02d", startCal.get(Calendar.HOUR_OF_DAY))
                val sums = DoubleArray(6)
                val counts = IntArray(6)
                filtered.forEach { tx ->
                    txCal.timeInMillis = tx.timestamp
                    val slot = (txCal.get(Calendar.MINUTE) / 10).coerceIn(0, 5)
                    sums[slot] += if (tx.type == "SALE") tx.amount else -tx.amount
                    counts[slot]++
                }
                (0 until 6).map { slot ->
                    val startMin = slot * 10
                    val endMin = startMin + 9
                    val startStr = String.format(Locale.US, "%s:%02d", hr, startMin)
                    val endStr = String.format(Locale.US, "%s:%02d", hr, endMin)
                    ChartBucket(
                        label = startStr,
                        detailLabel = "$startStr – $endStr",
                        netProfit = sums[slot],
                        transactionCount = counts[slot]
                    )
                }
            }
            ChartPeriod.DAY -> {
                val sums = DoubleArray(24)
                val counts = IntArray(24)
                filtered.forEach { tx ->
                    txCal.timeInMillis = tx.timestamp
                    val h = txCal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                    sums[h] += if (tx.type == "SALE") tx.amount else -tx.amount
                    counts[h]++
                }
                (0 until 24).map { h ->
                    val label = String.format(Locale.US, "%02d:00", h)
                    ChartBucket(
                        label = label,
                        detailLabel = "Today $label – ${String.format(Locale.US, "%02d:59", h)}",
                        netProfit = sums[h],
                        transactionCount = counts[h]
                    )
                }
            }
            ChartPeriod.WEEK -> {
                val dayNames = arrayOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                val detailFmt = SimpleDateFormat("EEE, d MMM", locale)
                val sums = DoubleArray(7)
                val counts = IntArray(7)
                filtered.forEach { tx ->
                    txCal.timeInMillis = tx.timestamp
                    val dow = txCal.get(Calendar.DAY_OF_WEEK)
                    val idx = ((dow - Calendar.MONDAY + 7) % 7).coerceIn(0, 6)
                    sums[idx] += if (tx.type == "SALE") tx.amount else -tx.amount
                    counts[idx]++
                }
                (0 until 7).map { idx ->
                    val slotCal = Calendar.getInstance().apply {
                        timeInMillis = startMillis
                        add(Calendar.DAY_OF_MONTH, idx)
                    }
                    ChartBucket(
                        label = dayNames[idx],
                        detailLabel = detailFmt.format(slotCal.time),
                        netProfit = sums[idx],
                        transactionCount = counts[idx]
                    )
                }
            }
            ChartPeriod.MONTH -> {
                val daysInMonth = startCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val monthShort = SimpleDateFormat("MMM", locale).format(startCal.time)
                val sums = DoubleArray(daysInMonth)
                val counts = IntArray(daysInMonth)
                filtered.forEach { tx ->
                    txCal.timeInMillis = tx.timestamp
                    val dayIdx = (txCal.get(Calendar.DAY_OF_MONTH) - 1).coerceIn(0, daysInMonth - 1)
                    sums[dayIdx] += if (tx.type == "SALE") tx.amount else -tx.amount
                    counts[dayIdx]++
                }
                (0 until daysInMonth).map { idx ->
                    val dayNum = idx + 1
                    ChartBucket(
                        label = dayNum.toString(),
                        detailLabel = "$dayNum $monthShort",
                        netProfit = sums[idx],
                        transactionCount = counts[idx]
                    )
                }
            }
            ChartPeriod.YEAR -> {
                val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                val yearNum = startCal.get(Calendar.YEAR)
                val sums = DoubleArray(12)
                val counts = IntArray(12)
                filtered.forEach { tx ->
                    txCal.timeInMillis = tx.timestamp
                    val mIdx = txCal.get(Calendar.MONTH).coerceIn(0, 11)
                    sums[mIdx] += if (tx.type == "SALE") tx.amount else -tx.amount
                    counts[mIdx]++
                }
                (0 until 12).map { mIdx ->
                    ChartBucket(
                        label = monthNames[mIdx],
                        detailLabel = "${monthNames[mIdx]} $yearNum",
                        netProfit = sums[mIdx],
                        transactionCount = counts[mIdx]
                    )
                }
            }
            ChartPeriod.ALL_TIME -> emptyList()
        }
    }

    fun formatCurrency(amount: Double, symbol: String = "RM"): String {
        val negative = amount < 0.0
        val formatted = String.format(Locale.US, "%,.2f", abs(amount))
        return if (negative) "-$symbol $formatted" else "$symbol $formatted"
    }

    fun formatSignedCurrency(amount: Double, symbol: String = "RM"): String {
        val sign = if (amount >= 0.0) "+" else "-"
        return "$sign$symbol ${String.format(Locale.US, "%,.2f", abs(amount))}"
    }

    private fun formatCompactNumber(absVal: Double): String {
        fun cleanDecimal(v: Double, suffix: String): String {
            val s = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
            return "$s$suffix"
        }
        return when {
            absVal >= 1_000_000_000.0 -> cleanDecimal(absVal / 1_000_000_000.0, "B")
            absVal >= 1_000_000.0 -> cleanDecimal(absVal / 1_000_000.0, "M")
            absVal >= 10_000.0 -> cleanDecimal(absVal / 1_000.0, "K")
            else -> String.format(Locale.US, "%,.2f", absVal)
        }
    }

    fun formatCompactCurrency(amount: Double, symbol: String = "RM"): String {
        val negative = amount < 0.0
        val formatted = formatCompactNumber(abs(amount))
        return if (negative) "-$symbol $formatted" else "$symbol $formatted"
    }

    fun formatCompactSignedCurrency(amount: Double, symbol: String = "RM"): String {
        val sign = if (amount >= 0.0) "+" else "-"
        return "$sign$symbol ${formatCompactNumber(abs(amount))}"
    }

    fun evaluateBinaryOperation(num1: Double, num2: Double, operator: String): Double? {
        return when (operator) {
            "+" -> num1 + num2
            "-" -> num1 - num2
            "×" -> num1 * num2
            "÷" -> if (num2 != 0.0) num1 / num2 else null
            else -> num2
        }
    }

    fun formatCalculatorNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        val rounded = if (abs(value - kotlin.math.round(value)) < 1e-10) {
            kotlin.math.round(value).toLong().toString()
        } else {
            String.format(Locale.US, "%.8f", value).trimEnd('0').trimEnd('.')
        }
        return if (rounded == "-0") "0" else rounded
    }
}
