package com.trin.stonks.utils

import com.trin.stonks.data.Transaction
import java.util.Calendar
import java.util.Locale

enum class TaxRateMode(val label: String) {
    FLAT("Flat Rate"),
    PROGRESSIVE("Progressive Brackets")
}

enum class TaxBracketPreset(val label: String, val subtitle: String) {
    MALAYSIA_RESIDENT("Malaysia (LHDN)", "0% first 5k • 1% (5k–20k) • 3% (20k–35k) • up to 30%"),
    MALAYSIA_SME("Malaysia SME", "15% first 150k • 17% (150k–600k) • 24% above"),
    US_SINGLE("US Federal", "10% first 11.6k • 12% (11.6k–47.15k) • up to 37%"),
    CUSTOM("Custom", "Build your own progressive brackets")
}

data class TaxBracket(
    val upperLimit: Double?,
    val ratePercent: Double
)

data class BracketTaxSlice(
    val lowerBound: Double,
    val upperBound: Double?,
    val ratePercent: Double,
    val taxableAmount: Double,
    val taxAmount: Double
)

data class ProductTaxGroup(
    val key: String,
    val itemName: String,
    val type: String,
    val transactionIds: List<String>,
    val totalUnits: Int,
    val totalAmount: Double,
    val transactionCount: Int
)

data class ProductTaxAttribution(
    val itemName: String,
    val revenue: Double,
    val deductibleExpense: Double,
    val netContribution: Double,
    val estimatedTaxShare: Double
)

data class IncomeTaxSummary(
    val includedSales: Double,
    val excludedSales: Double,
    val includedExpenses: Double,
    val excludedExpenses: Double,
    val deductibleExpensesApplied: Double,
    val otherIncomeApplied: Double = 0.0,
    val reliefsApplied: Double,
    val chargeableIncome: Double,
    val estimatedTax: Double,
    val effectiveTaxRate: Double,
    val marginalTaxRate: Double = 0.0,
    val taxFreeThreshold: Double = 0.0,
    val remainingBeforeTaxable: Double = 0.0,
    val afterTaxProfit: Double,
    val includedSaleCount: Int,
    val totalSaleCount: Int,
    val includedExpenseCount: Int,
    val totalExpenseCount: Int,
    val bracketSlices: List<BracketTaxSlice>,
    val productBreakdown: List<ProductTaxAttribution>
)

object TaxCalculatorUtils {

    fun getPresetBrackets(preset: TaxBracketPreset): List<TaxBracket> = when (preset) {
        TaxBracketPreset.MALAYSIA_RESIDENT -> listOf(
            TaxBracket(5_000.0, 0.0),
            TaxBracket(20_000.0, 1.0),
            TaxBracket(35_000.0, 3.0),
            TaxBracket(50_000.0, 6.0),
            TaxBracket(70_000.0, 11.0),
            TaxBracket(100_000.0, 19.0),
            TaxBracket(400_000.0, 25.0),
            TaxBracket(600_000.0, 26.0),
            TaxBracket(2_000_000.0, 28.0),
            TaxBracket(null, 30.0)
        )
        TaxBracketPreset.MALAYSIA_SME -> listOf(
            TaxBracket(150_000.0, 15.0),
            TaxBracket(600_000.0, 17.0),
            TaxBracket(null, 24.0)
        )
        TaxBracketPreset.US_SINGLE -> listOf(
            TaxBracket(11_600.0, 10.0),
            TaxBracket(47_150.0, 12.0),
            TaxBracket(100_525.0, 22.0),
            TaxBracket(191_950.0, 24.0),
            TaxBracket(243_725.0, 32.0),
            TaxBracket(609_350.0, 35.0),
            TaxBracket(null, 37.0)
        )
        TaxBracketPreset.CUSTOM -> listOf(
            TaxBracket(10_000.0, 0.0),
            TaxBracket(50_000.0, 10.0),
            TaxBracket(null, 20.0)
        )
    }

    fun availableYears(transactions: List<Transaction>): List<Int> {
        val cal = Calendar.getInstance()
        return transactions.map { tx ->
            cal.timeInMillis = tx.timestamp
            cal.get(Calendar.YEAR)
        }.distinct().sortedDescending()
    }

    fun filterTransactionsByPeriod(
        transactions: List<Transaction>,
        year: Int?,
        quarter: Int? = null
    ): List<Transaction> {
        if (year == null && quarter == null) return transactions
        val cal = Calendar.getInstance()
        return transactions.filter { tx ->
            cal.timeInMillis = tx.timestamp
            val txYear = cal.get(Calendar.YEAR)
            val txQuarter = (cal.get(Calendar.MONTH) / 3) + 1
            val yearMatches = year == null || txYear == year
            val quarterMatches = quarter == null || txQuarter == quarter
            yearMatches && quarterMatches
        }
    }

    fun groupProductsForSelection(transactions: List<Transaction>): List<ProductTaxGroup> {
        return transactions
            .groupBy { "${it.type}::${it.itemName.trim().lowercase(Locale.ROOT)}" }
            .map { (key, list) ->
                val sample = list.first()
                ProductTaxGroup(
                    key = key,
                    itemName = sample.itemName.ifBlank { "Unnamed Item" },
                    type = sample.type,
                    transactionIds = list.map { it.id },
                    totalUnits = list.sumOf { it.quantity },
                    totalAmount = list.sumOf { it.amount },
                    transactionCount = list.size
                )
            }
            .sortedWith(compareBy<ProductTaxGroup> { if (it.type == "SALE") 0 else 1 }.thenByDescending { it.totalAmount })
    }

    fun calculateProgressiveTax(
        chargeableIncome: Double,
        brackets: List<TaxBracket>
    ): Pair<Double, List<BracketTaxSlice>> {
        val safeIncome = chargeableIncome.coerceAtLeast(0.0)
        if (safeIncome <= 0.0 || brackets.isEmpty()) return 0.0 to emptyList()

        val sorted = brackets
            .filter { it.ratePercent >= 0.0 }
            .sortedWith(compareBy<TaxBracket> { it.upperLimit ?: Double.POSITIVE_INFINITY })

        var lower = 0.0
        var totalTax = 0.0
        val slices = mutableListOf<BracketTaxSlice>()

        for (bracket in sorted) {
            val upper = bracket.upperLimit
            if (upper != null && upper <= lower) continue
            if (safeIncome <= lower) break

            val sliceEnd = if (upper != null) minOf(safeIncome, upper) else safeIncome
            val taxableInSlice = (sliceEnd - lower).coerceAtLeast(0.0)
            if (taxableInSlice > 0.0) {
                val sliceTax = taxableInSlice * (bracket.ratePercent.coerceIn(0.0, 100.0) / 100.0)
                totalTax += sliceTax
                slices.add(
                    BracketTaxSlice(
                        lowerBound = lower,
                        upperBound = upper,
                        ratePercent = bracket.ratePercent.coerceIn(0.0, 100.0),
                        taxableAmount = taxableInSlice,
                        taxAmount = sliceTax
                    )
                )
            }
            if (upper == null) break
            lower = upper
        }

        return totalTax to slices
    }

    fun calculateIncomeTax(
        transactions: List<Transaction>,
        excludedTransactionIds: Set<String> = emptySet(),
        deductExpenses: Boolean = true,
        otherTaxableIncome: Double = 0.0,
        additionalReliefs: Double = 0.0,
        mode: TaxRateMode = TaxRateMode.PROGRESSIVE,
        flatRatePercent: Double = 10.0,
        brackets: List<TaxBracket> = getPresetBrackets(TaxBracketPreset.MALAYSIA_RESIDENT)
    ): IncomeTaxSummary {
        var includedSales = 0.0
        var excludedSales = 0.0
        var includedExpenses = 0.0
        var excludedExpenses = 0.0
        var includedSaleCount = 0
        var totalSaleCount = 0
        var includedExpenseCount = 0
        var totalExpenseCount = 0

        val includedTxs = mutableListOf<Transaction>()

        for (tx in transactions) {
            if (tx.isPending) continue
            val isIncluded = tx.id !in excludedTransactionIds
            if (tx.type == "SALE") {
                totalSaleCount++
                if (isIncluded) {
                    includedSales += tx.amount
                    includedSaleCount++
                    includedTxs.add(tx)
                } else {
                    excludedSales += tx.amount
                }
            } else {
                totalExpenseCount++
                if (isIncluded) {
                    includedExpenses += tx.amount
                    includedExpenseCount++
                    includedTxs.add(tx)
                } else {
                    excludedExpenses += tx.amount
                }
            }
        }

        val deductibleExpensesApplied = if (deductExpenses) includedExpenses else 0.0
        val safeOtherIncome = otherTaxableIncome.coerceAtLeast(0.0)
        val safeReliefs = additionalReliefs.coerceAtLeast(0.0)
        val preReliefProfit = includedSales + safeOtherIncome - deductibleExpensesApplied
        val chargeableIncome = (preReliefProfit - safeReliefs).coerceAtLeast(0.0)

        val taxFreeThreshold = if (mode == TaxRateMode.PROGRESSIVE) {
            val sorted = brackets
                .filter { it.ratePercent >= 0.0 }
                .sortedWith(compareBy<TaxBracket> { it.upperLimit ?: Double.POSITIVE_INFINITY })
            var threshold = 0.0
            for (b in sorted) {
                if (b.ratePercent == 0.0) {
                    threshold = b.upperLimit ?: Double.POSITIVE_INFINITY
                } else break
            }
            if (threshold.isInfinite()) 0.0 else threshold
        } else 0.0

        val (estimatedTax, slices) = when (mode) {
            TaxRateMode.FLAT -> {
                val safeRate = flatRatePercent.coerceIn(0.0, 100.0)
                val tax = chargeableIncome * (safeRate / 100.0)
                val singleSlice = if (chargeableIncome > 0.0) {
                    listOf(
                        BracketTaxSlice(
                            lowerBound = 0.0,
                            upperBound = null,
                            ratePercent = safeRate,
                            taxableAmount = chargeableIncome,
                            taxAmount = tax
                        )
                    )
                } else emptyList()
                tax to singleSlice
            }
            TaxRateMode.PROGRESSIVE -> calculateProgressiveTax(chargeableIncome, brackets)
        }

        val effectiveRate = if (chargeableIncome > 0.0) (estimatedTax / chargeableIncome) * 100.0 else 0.0
        val marginalRate = slices.lastOrNull()?.ratePercent ?: 0.0
        val remainingBeforeTaxable = if (taxFreeThreshold > 0.0 && chargeableIncome < taxFreeThreshold) {
            (taxFreeThreshold - chargeableIncome).coerceAtLeast(0.0)
        } else 0.0
        val afterTaxProfit = (includedSales + safeOtherIncome - includedExpenses) - estimatedTax

        // Per-product tax attribution proportional to positive contribution
        val byProduct = linkedMapOf<String, Triple<String, Double, Double>>() // lower -> (display, rev, exp)
        for (tx in includedTxs) {
            val key = tx.itemName.trim().lowercase(Locale.ROOT)
            val current = byProduct[key] ?: Triple(tx.itemName.ifBlank { "Unnamed" }, 0.0, 0.0)
            byProduct[key] = if (tx.type == "SALE") {
                current.copy(second = current.second + tx.amount)
            } else {
                current.copy(third = current.third + tx.amount)
            }
        }

        val rawContributions = byProduct.values.map { (name, rev, exp) ->
            val appliedExp = if (deductExpenses) exp else 0.0
            val net = rev - appliedExp
            Triple(name, rev to appliedExp, net)
        }
        val totalPositiveContribution = rawContributions.filter { it.third > 0.0 }.sumOf { it.third }

        val productBreakdown = rawContributions
            .filter { it.second.first > 0.0 || it.second.second > 0.0 }
            .map { (name, revExp, net) ->
                val taxShare = if (net > 0.0 && totalPositiveContribution > 0.0) {
                    estimatedTax * (net / totalPositiveContribution)
                } else 0.0
                ProductTaxAttribution(
                    itemName = name,
                    revenue = revExp.first,
                    deductibleExpense = revExp.second,
                    netContribution = net,
                    estimatedTaxShare = taxShare
                )
            }
            .sortedByDescending { it.estimatedTaxShare }

        return IncomeTaxSummary(
            includedSales = includedSales,
            excludedSales = excludedSales,
            includedExpenses = includedExpenses,
            excludedExpenses = excludedExpenses,
            deductibleExpensesApplied = deductibleExpensesApplied,
            otherIncomeApplied = safeOtherIncome,
            reliefsApplied = safeReliefs,
            chargeableIncome = chargeableIncome,
            estimatedTax = estimatedTax,
            effectiveTaxRate = effectiveRate,
            marginalTaxRate = marginalRate,
            taxFreeThreshold = taxFreeThreshold,
            remainingBeforeTaxable = remainingBeforeTaxable,
            afterTaxProfit = afterTaxProfit,
            includedSaleCount = includedSaleCount,
            totalSaleCount = totalSaleCount,
            includedExpenseCount = includedExpenseCount,
            totalExpenseCount = totalExpenseCount,
            bracketSlices = slices,
            productBreakdown = productBreakdown
        )
    }

    fun buildTaxReportText(
        workspaceName: String,
        periodLabel: String,
        currency: String,
        summary: IncomeTaxSummary,
        modeLabel: String
    ): String = buildString {
        appendLine("STONKS — Income Tax Estimate")
        appendLine("Workspace: $workspaceName")
        appendLine("Period: $periodLabel")
        appendLine("Method: $modeLabel")
        appendLine("----------------------------------------")
        appendLine("Included Sales (${summary.includedSaleCount}/${summary.totalSaleCount}): ${CalculationUtils.formatCurrency(summary.includedSales, currency)}")
        if (summary.otherIncomeApplied > 0.0) {
            appendLine("Other Taxable Income: ${CalculationUtils.formatCurrency(summary.otherIncomeApplied, currency)}")
        }
        if (summary.excludedSales > 0.0) {
            appendLine("Excluded Sales: ${CalculationUtils.formatCurrency(summary.excludedSales, currency)}")
        }
        appendLine("Deductible Expenses (${summary.includedExpenseCount}/${summary.totalExpenseCount}): -${CalculationUtils.formatCurrency(summary.deductibleExpensesApplied, currency)}")
        if (summary.reliefsApplied > 0.0) {
            appendLine("Additional Reliefs: -${CalculationUtils.formatCurrency(summary.reliefsApplied, currency)}")
        }
        appendLine("Chargeable Income: ${CalculationUtils.formatCurrency(summary.chargeableIncome, currency)}")
        appendLine("----------------------------------------")
        appendLine("Estimated Income Tax: ${CalculationUtils.formatCurrency(summary.estimatedTax, currency)}")
        appendLine("Effective Tax Rate: ${String.format(Locale.US, "%.2f", summary.effectiveTaxRate)}%")
        appendLine("Estimated After-Tax Profit: ${CalculationUtils.formatCurrency(summary.afterTaxProfit, currency)}")
        if (summary.bracketSlices.isNotEmpty()) {
            appendLine()
            appendLine("Tax Bracket Breakdown:")
            summary.bracketSlices.forEach { slice ->
                val rangeText = if (slice.upperBound != null) {
                    "${CalculationUtils.formatCurrency(slice.lowerBound, currency)} – ${CalculationUtils.formatCurrency(slice.upperBound, currency)}"
                } else {
                    "Above ${CalculationUtils.formatCurrency(slice.lowerBound, currency)}"
                }
                appendLine("• $rangeText @ ${String.format(Locale.US, "%.1f", slice.ratePercent)}%: ${CalculationUtils.formatCurrency(slice.taxAmount, currency)}")
            }
        }
        if (summary.productBreakdown.isNotEmpty()) {
            appendLine()
            appendLine("Top Product Tax Impact:")
            summary.productBreakdown.take(10).forEach { p ->
                appendLine("• ${p.itemName}: Rev ${CalculationUtils.formatCurrency(p.revenue, currency)} | Est. Tax ${CalculationUtils.formatCurrency(p.estimatedTaxShare, currency)}")
            }
        }
        appendLine()
        appendLine("* Estimate for planning clarity only; verify with your local tax authority.")
    }
}
