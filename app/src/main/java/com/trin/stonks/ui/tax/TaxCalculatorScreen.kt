package com.trin.stonks.ui.tax

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.ui.components.AnimatedCurrencyText
import com.trin.stonks.ui.components.CollapsibleSection
import com.trin.stonks.ui.components.EmptyStateCard
import com.trin.stonks.ui.components.SectionHeader
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.utils.CalculationUtils
import com.trin.stonks.utils.TaxBracket
import com.trin.stonks.utils.TaxBracketPreset
import com.trin.stonks.utils.TaxCalculatorUtils
import com.trin.stonks.utils.TaxRateMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SelectionViewMode(val label: String) {
    BY_PRODUCT("By Product"),
    BY_TRANSACTION("By Transaction")
}

@Composable
fun TaxCalculatorScreen(
    viewModel: AccountingViewModel,
    currentWorkspaceName: String,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope
) {
    val context = LocalContext.current
    val transactions by viewModel.allTransactions.collectAsState()
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol

    val availableYears = remember(transactions) { TaxCalculatorUtils.availableYears(transactions) }
    var selectedYear by remember { mutableStateOf<Int?>(null) }
    var selectedQuarter by remember { mutableStateOf<Int?>(null) }

    var rateMode by remember { mutableStateOf(TaxRateMode.PROGRESSIVE) }
    var bracketPreset by remember { mutableStateOf(TaxBracketPreset.MALAYSIA_RESIDENT) }
    var flatRateInput by remember { mutableStateOf("10") }
    var deductExpenses by remember { mutableStateOf(true) }
    var otherIncomeInput by remember { mutableStateOf("") }
    var reliefsInput by remember { mutableStateOf("") }

    val customBrackets = remember {
        mutableStateListOf(
            TaxBracket(10_000.0, 0.0),
            TaxBracket(50_000.0, 10.0),
            TaxBracket(null, 20.0)
        )
    }

    var excludedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectionViewMode by remember { mutableStateOf(SelectionViewMode.BY_PRODUCT) }
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") } // ALL, SALE, EXPENSE
    var configExpanded by remember { mutableStateOf(false) }
    var bracketsBreakdownExpanded by remember { mutableStateOf(false) }
    var productImpactExpanded by remember { mutableStateOf(false) }
    var selectionExpanded by remember { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yy", Locale.getDefault()) }

    val periodTransactions = remember(transactions, selectedYear, selectedQuarter) {
        TaxCalculatorUtils.filterTransactionsByPeriod(transactions, selectedYear, selectedQuarter)
    }

    val activeBrackets = remember(bracketPreset, customBrackets.toList()) {
        if (bracketPreset == TaxBracketPreset.CUSTOM) customBrackets.toList()
        else TaxCalculatorUtils.getPresetBrackets(bracketPreset)
    }

    val parsedFlatRate = flatRateInput.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
    val parsedOtherIncome = otherIncomeInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedReliefs = reliefsInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val summary = remember(
        periodTransactions,
        excludedIds,
        deductExpenses,
        parsedOtherIncome,
        parsedReliefs,
        rateMode,
        parsedFlatRate,
        activeBrackets
    ) {
        TaxCalculatorUtils.calculateIncomeTax(
            transactions = periodTransactions,
            excludedTransactionIds = excludedIds,
            deductExpenses = deductExpenses,
            otherTaxableIncome = parsedOtherIncome,
            additionalReliefs = parsedReliefs,
            mode = rateMode,
            flatRatePercent = parsedFlatRate,
            brackets = activeBrackets
        )
    }

    val productGroups = remember(periodTransactions, searchQuery, typeFilter) {
        TaxCalculatorUtils.groupProductsForSelection(periodTransactions).filter { g ->
            (typeFilter == "ALL" || g.type == typeFilter) &&
                (searchQuery.isBlank() || g.itemName.contains(searchQuery, ignoreCase = true))
        }
    }

    val filteredTransactions = remember(periodTransactions, searchQuery, typeFilter) {
        periodTransactions.filter { tx ->
            (typeFilter == "ALL" || tx.type == typeFilter) &&
                (searchQuery.isBlank() ||
                    tx.itemName.contains(searchQuery, ignoreCase = true) ||
                    tx.paymentType.contains(searchQuery, ignoreCase = true) ||
                    tx.note.contains(searchQuery, ignoreCase = true))
        }
    }

    val periodLabel = remember(selectedYear, selectedQuarter) {
        when {
            selectedYear == null -> "All Time"
            selectedQuarter == null -> "Year $selectedYear"
            else -> "Q$selectedQuarter $selectedYear"
        }
    }

    val modeLabel = remember(rateMode, parsedFlatRate, bracketPreset) {
        if (rateMode == TaxRateMode.FLAT) "Flat Rate (${String.format(Locale.US, "%.1f", parsedFlatRate)}%)"
        else "Progressive — ${bracketPreset.label}"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Period Filter Chips
        item(key = "tax_period") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedYear == null,
                        onClick = {
                            selectedYear = null
                            selectedQuarter = null
                        },
                        label = { Text("All Time") },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                    availableYears.forEach { yr ->
                        FilterChip(
                            selected = selectedYear == yr,
                            onClick = {
                                selectedYear = yr
                                selectedQuarter = null
                            },
                            label = { Text(yr.toString()) },
                            shape = RoundedCornerShape(10.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                AnimatedVisibility(
                    visible = selectedYear != null,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(null to "Full Year", 1 to "Q1", 2 to "Q2", 3 to "Q3", 4 to "Q4").forEach { (q, lbl) ->
                            FilterChip(
                                selected = selectedQuarter == q,
                                onClick = { selectedQuarter = q },
                                label = { Text(lbl) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }

        // 2. Hero Estimated Tax Card
        item(key = "tax_hero") {
            StonksCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(tween(250)),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "ESTIMATED INCOME TAX",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = periodLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = semanticColors.infoContainer
                        ) {
                            Text(
                                text = "${String.format(Locale.US, "%.1f", summary.effectiveTaxRate)}% eff.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.info,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    AnimatedCurrencyText(
                        amount = summary.estimatedTax,
                        currencySymbol = currency,
                        compact = kotlin.math.abs(summary.estimatedTax) >= 1_000_000.0,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (summary.estimatedTax > 0.0) semanticColors.warning else semanticColors.profit
                    )

                    val statusHint = when {
                        summary.includedSales == 0.0 && summary.otherIncomeApplied == 0.0 ->
                            "Record paid sales or enter other income in Tax Rules to estimate tax."
                        summary.chargeableIncome <= 0.0 ->
                            "No chargeable income — deductions cover your sales."
                        summary.estimatedTax == 0.0 && summary.taxFreeThreshold > 0.0 ->
                            "0% tax-free tier (${CalculationUtils.formatCompactCurrency(summary.remainingBeforeTaxable, currency)} left before next tier)."
                        summary.estimatedTax > 0.0 ->
                            "Top bracket: ${String.format(Locale.US, "%.1f", summary.marginalTaxRate)}% marginal rate • $modeLabel"
                        else -> null
                    }
                    if (statusHint != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (summary.estimatedTax == 0.0 && summary.chargeableIncome > 0.0) {
                                semanticColors.profitContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusHint,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (summary.estimatedTax == 0.0 && summary.chargeableIncome > 0.0) {
                                    semanticColors.profit
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(12.dp))

                    TaxLineRow(
                        label = "Included Sales (${summary.includedSaleCount}/${summary.totalSaleCount})",
                        value = CalculationUtils.formatCompactCurrency(summary.includedSales, currency),
                        valueColor = semanticColors.profit
                    )
                    if (summary.otherIncomeApplied > 0.0) {
                        TaxLineRow(
                            label = "Other Annual Income",
                            value = "+${CalculationUtils.formatCompactCurrency(summary.otherIncomeApplied, currency)}",
                            valueColor = semanticColors.profit
                        )
                    }
                    if (summary.excludedSales > 0.0) {
                        TaxLineRow(
                            label = "Excluded Sales (not counted)",
                            value = CalculationUtils.formatCompactCurrency(summary.excludedSales, currency),
                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TaxLineRow(
                        label = if (deductExpenses) {
                            "Deductible Expenses (${summary.includedExpenseCount}/${summary.totalExpenseCount})"
                        } else {
                            "Expenses (not deducted)"
                        },
                        value = if (deductExpenses) {
                            "-${CalculationUtils.formatCompactCurrency(summary.deductibleExpensesApplied, currency)}"
                        } else {
                            CalculationUtils.formatCompactCurrency(0.0, currency)
                        },
                        valueColor = if (deductExpenses) semanticColors.expense else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (summary.reliefsApplied > 0.0) {
                        TaxLineRow(
                            label = "Additional Reliefs",
                            value = "-${CalculationUtils.formatCompactCurrency(summary.reliefsApplied, currency)}",
                            valueColor = semanticColors.info
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TaxLineRow(
                                label = "Chargeable Income",
                                value = CalculationUtils.formatCompactCurrency(summary.chargeableIncome, currency),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                bold = true
                            )
                            TaxLineRow(
                                label = "After-Tax Net Profit",
                                value = CalculationUtils.formatCompactSignedCurrency(summary.afterTaxProfit, currency),
                                valueColor = if (summary.afterTaxProfit >= 0.0) semanticColors.profit else semanticColors.expense,
                                bold = true
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val report = TaxCalculatorUtils.buildTaxReportText(
                                    workspaceName = currentWorkspaceName,
                                    periodLabel = periodLabel,
                                    currency = currency,
                                    summary = summary,
                                    modeLabel = modeLabel
                                )
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Income Tax Summary", report))
                                scope.launch { snackbarHostState.showSnackbar("Tax summary copied to clipboard") }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Summary", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val report = TaxCalculatorUtils.buildTaxReportText(
                                    workspaceName = currentWorkspaceName,
                                    periodLabel = periodLabel,
                                    currency = currency,
                                    summary = summary,
                                    modeLabel = modeLabel
                                )
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "STONKS Income Tax Summary — $currentWorkspaceName")
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Tax Summary"))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Report", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // 3. Tax Rules & Rate Configuration
        item(key = "tax_rules") {
            CollapsibleSection(
                title = "Tax Rules & Reliefs",
                subtitle = modeLabel,
                expanded = configExpanded,
                onToggle = { configExpanded = !configExpanded }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Flat vs Progressive Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaxRateMode.entries.forEach { mode ->
                            val selected = rateMode == mode
                            Surface(
                                onClick = { rateMode = mode },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = rateMode,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        label = "tax_mode_switch"
                    ) { mode ->
                        if (mode == TaxRateMode.FLAT) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("5", "6", "10", "15", "17", "20", "24").forEach { pct ->
                                        FilterChip(
                                            selected = flatRateInput == pct,
                                            onClick = { flatRateInput = pct },
                                            label = { Text("$pct%") },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = flatRateInput,
                                    onValueChange = { raw ->
                                        if (raw.all { it.isDigit() || it == '.' }) flatRateInput = raw
                                    },
                                    label = { Text("Flat Tax Rate (%)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TaxBracketPreset.entries.forEach { preset ->
                                        FilterChip(
                                            selected = bracketPreset == preset,
                                            onClick = { bracketPreset = preset },
                                            label = { Text(preset.label) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        )
                                    }
                                }
                                Text(
                                    text = bracketPreset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (bracketPreset == TaxBracketPreset.CUSTOM) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        customBrackets.forEachIndexed { idx, bracket ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = bracket.upperLimit?.toLong()?.toString() ?: "",
                                                    onValueChange = { v ->
                                                        val clean = v.filter { it.isDigit() }
                                                        customBrackets[idx] = bracket.copy(
                                                            upperLimit = clean.toDoubleOrNull()
                                                        )
                                                    },
                                                    label = { Text(if (idx == customBrackets.lastIndex) "Up to (blank = ∞)" else "Up to ($currency)") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1.2f)
                                                )
                                                OutlinedTextField(
                                                    value = CalculationUtils.formatCalculatorNumber(bracket.ratePercent),
                                                    onValueChange = { v ->
                                                        if (v.all { it.isDigit() || it == '.' }) {
                                                            customBrackets[idx] = bracket.copy(
                                                                ratePercent = v.toDoubleOrNull() ?: 0.0
                                                            )
                                                        }
                                                    },
                                                    label = { Text("Rate %") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(0.7f)
                                                )
                                                if (customBrackets.size > 1) {
                                                    IconButton(
                                                        onClick = { customBrackets.removeAt(idx) },
                                                        modifier = Modifier.size(34.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "Remove Tier",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                val lastLimit = customBrackets.mapNotNull { it.upperLimit }.maxOrNull() ?: 10_000.0
                                                customBrackets.add(
                                                    (customBrackets.size - 1).coerceAtLeast(0),
                                                    TaxBracket(lastLimit + 25_000.0, 15.0)
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Add Bracket Tier")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Deduct expenses toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Deduct Selected Expenses",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (deductExpenses) "Tax calculated on Net Profit (Sales − Expenses)" else "Tax calculated on Gross Sales only",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = deductExpenses,
                            onCheckedChange = { deductExpenses = it }
                        )
                    }

                    // Other Annual Taxable Income (e.g., Salary / Other Business)
                    OutlinedTextField(
                        value = otherIncomeInput,
                        onValueChange = { raw ->
                            if (raw.all { it.isDigit() || it == '.' }) otherIncomeInput = raw
                        },
                        label = { Text("Other Taxable Income / Salary ($currency)") },
                        placeholder = { Text("Optional — adds to your LHDN bracket") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = if (otherIncomeInput.isNotEmpty()) {
                            {
                                IconButton(onClick = { otherIncomeInput = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Additional Reliefs / Exemptions
                    OutlinedTextField(
                        value = reliefsInput,
                        onValueChange = { raw ->
                            if (raw.all { it.isDigit() || it == '.' }) reliefsInput = raw
                        },
                        label = { Text("Personal Reliefs / Extra Deductions ($currency)") },
                        placeholder = { Text("e.g., 9000 (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = if (reliefsInput.isNotEmpty()) {
                            {
                                IconButton(onClick = { reliefsInput = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 4. Bracket Breakdown (when applicable)
        if (summary.bracketSlices.isNotEmpty()) {
            item(key = "bracket_breakdown") {
                CollapsibleSection(
                    title = "Bracket Breakdown",
                    subtitle = "${summary.bracketSlices.size} active ${if (summary.bracketSlices.size == 1) "tier" else "tiers"}",
                    expanded = bracketsBreakdownExpanded,
                    onToggle = { bracketsBreakdownExpanded = !bracketsBreakdownExpanded }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.bracketSlices.forEach { slice ->
                            val rangeText = if (slice.upperBound != null) {
                                "${CalculationUtils.formatCurrency(slice.lowerBound, currency)} – ${CalculationUtils.formatCurrency(slice.upperBound, currency)}"
                            } else {
                                "Above ${CalculationUtils.formatCurrency(slice.lowerBound, currency)}"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$rangeText @ ${String.format(Locale.US, "%.1f", slice.ratePercent)}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Taxable slice: ${CalculationUtils.formatCurrency(slice.taxableAmount, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CalculationUtils.formatCurrency(slice.taxAmount, currency),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.warning
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }

        // 5. Per-Product Tax Attribution
        if (summary.productBreakdown.isNotEmpty()) {
            item(key = "product_tax_impact") {
                CollapsibleSection(
                    title = "Product Tax Attribution",
                    subtitle = "Estimated tax contribution per included product",
                    expanded = productImpactExpanded,
                    onToggle = { productImpactExpanded = !productImpactExpanded }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.productBreakdown.take(10).forEachIndexed { idx, prod ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prod.itemName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Sales ${CalculationUtils.formatCurrency(prod.revenue, currency)} • Net ${CalculationUtils.formatSignedCurrency(prod.netContribution, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = CalculationUtils.formatCurrency(prod.estimatedTaxShare, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.warning
                                    )
                                    Text(
                                        text = "est. tax",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < minOf(summary.productBreakdown.size, 10) - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
        }

        // 6. Granular Selection Controls ("Select Which Things Count") — collapsed by default for simplicity
        item(key = "selection_controls") {
            val totalCount = summary.totalSaleCount + summary.totalExpenseCount
            val includedCount = summary.includedSaleCount + summary.includedExpenseCount
            val excludedCount = (totalCount - includedCount).coerceAtLeast(0)
            val selectionSubtitle = when {
                totalCount == 0 -> "No paid records in $periodLabel"
                excludedCount == 0 -> "All $totalCount records included • Tap to customize"
                else -> "$includedCount of $totalCount included ($excludedCount excluded)"
            }
            CollapsibleSection(
                title = "Customize Included Records",
                subtitle = selectionSubtitle,
                expanded = selectionExpanded,
                onToggle = { selectionExpanded = !selectionExpanded }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // View Mode Toggle: By Product vs By Transaction
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectionViewMode.entries.forEach { vm ->
                            val selected = selectionViewMode == vm
                            Surface(
                                onClick = { selectionViewMode = vm },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = vm.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Search
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Search items or transactions...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Quick Filter & Bulk Selection Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("ALL" to "All", "SALE" to "Sales", "EXPENSE" to "Expenses").forEach { (key, label) ->
                            FilterChip(
                                selected = typeFilter == key,
                                onClick = { typeFilter = key },
                                label = { Text(label) },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                excludedIds = excludedIds - periodTransactions.map { it.id }.toSet()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = semanticColors.profitContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckBox, contentDescription = null, tint = semanticColors.profit, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("All", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = semanticColors.profit)
                            }
                        }
                        Surface(
                            onClick = {
                                val expenseIds = periodTransactions.filter { it.type != "SALE" }.map { it.id }.toSet()
                                val saleIds = periodTransactions.filter { it.type == "SALE" }.map { it.id }.toSet()
                                excludedIds = (excludedIds - saleIds) + expenseIds
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Sales Only",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                excludedIds = excludedIds + periodTransactions.map { it.id }.toSet()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = semanticColors.expenseContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "Clear All",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.expense,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // 7. Selectable List (only rendered when "Customize Included Records" is expanded)
        if (selectionExpanded && periodTransactions.isEmpty()) {
            item(key = "tax_empty") {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "No transactions in $periodLabel",
                    description = "Record sales and expenses first, or switch the period above to calculate your estimated income tax."
                )
            }
        } else if (selectionExpanded && selectionViewMode == SelectionViewMode.BY_PRODUCT) {
            items(productGroups, key = { "prod_${it.key}" }) { group ->
                val allIncluded = group.transactionIds.all { it !in excludedIds }
                val anyIncluded = group.transactionIds.any { it !in excludedIds }
                val isSale = group.type == "SALE"
                val accent = if (isSale) semanticColors.profit else semanticColors.expense
                val accentBg = if (isSale) semanticColors.profitContainer else semanticColors.expenseContainer

                fun toggleGroup() {
                    excludedIds = if (allIncluded) {
                        excludedIds + group.transactionIds
                    } else {
                        excludedIds - group.transactionIds.toSet()
                    }
                }

                StonksCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                    borderColor = if (anyIncluded) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    containerColor = if (anyIncluded) MaterialTheme.colorScheme.surface
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    onClick = { toggleGroup() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = allIncluded,
                            onCheckedChange = { toggleGroup() }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accentBg
                                ) {
                                    Text(
                                        text = if (isSale) "SALE" else "EXP",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = group.itemName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${group.totalUnits} units • ${group.transactionCount} ${if (group.transactionCount == 1) "entry" else "entries"}" +
                                    if (!allIncluded && anyIncluded) " • Partially selected" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = CalculationUtils.formatCompactCurrency(group.totalAmount, currency),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (anyIncluded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        } else if (selectionExpanded) {
            items(filteredTransactions, key = { "tx_${it.id}" }) { tx ->
                val isIncluded = tx.id !in excludedIds
                val isSale = tx.type == "SALE"
                val accent = if (isSale) semanticColors.profit else semanticColors.expense
                val accentBg = if (isSale) semanticColors.profitContainer else semanticColors.expenseContainer

                fun toggleTx() {
                    excludedIds = if (isIncluded) excludedIds + tx.id else excludedIds - tx.id
                }

                StonksCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                    borderColor = if (isIncluded) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    containerColor = if (isIncluded) MaterialTheme.colorScheme.surface
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    onClick = { toggleTx() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isIncluded,
                            onCheckedChange = { toggleTx() }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accentBg
                                ) {
                                    Text(
                                        text = if (isSale) "SALE" else "EXP",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = tx.itemName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${dateFormatter.format(Date(tx.timestamp))} • ${tx.paymentType} • Qty ${tx.quantity}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${if (isSale) "+" else "-"}${CalculationUtils.formatCompactCurrency(tx.amount, currency)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isIncluded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Disclaimer footer
        item(key = "tax_disclaimer") {
            Text(
                text = "Note: Calculations provide a planning estimate based on your selected records. Consult a certified accountant or local tax authority for official filing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun TaxLineRow(
    label: String,
    value: String,
    valueColor: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
