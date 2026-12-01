package com.trin.stonks.utils

import com.trin.stonks.data.Transaction
import java.util.Calendar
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
        val matching = transactions.filter { it.type == typeFilter }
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
        val todayTxs = transactions.filter { it.timestamp in startOfDay until endOfDay }
        val rev = todayTxs.filter { it.type == "SALE" }.sumOf { it.amount }
        val exp = todayTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        return DailySummary(
            revenue = rev,
            expenses = exp,
            netProfit = rev - exp,
            transactionCount = todayTxs.size
        )
    }

    fun formatCurrency(amount: Double, symbol: String = "RM"): String {
        val negative = amount < 0.0
        val formatted = String.format(Locale.US, "%.2f", abs(amount))
        return if (negative) "-$symbol $formatted" else "$symbol $formatted"
    }

    fun formatSignedCurrency(amount: Double, symbol: String = "RM"): String {
        val sign = if (amount >= 0.0) "+" else "-"
        return "$sign$symbol ${String.format(Locale.US, "%.2f", abs(amount))}"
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
