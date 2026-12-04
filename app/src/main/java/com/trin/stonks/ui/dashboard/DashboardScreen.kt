package com.trin.stonks.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.AllTimeGrouping
import com.trin.stonks.data.ChartPeriod
import com.trin.stonks.ui.components.AnimatedCurrencyText
import com.trin.stonks.ui.components.EmptyStateCard
import com.trin.stonks.ui.components.SectionHeader
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.ui.transactions.GroupedTransactionCard
import com.trin.stonks.ui.transactions.TransactionCard
import com.trin.stonks.utils.CalculationUtils
import com.trin.stonks.utils.ChartBucket
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun CleanDashboard(
    viewModel: AccountingViewModel,
    lowStockThreshold: Int = 5,
    stockWarningsEnabled: Boolean = true,
    onNavigateToHistory: () -> Unit,
    onNavigateToInventory: () -> Unit = {},
    onNavigateToInvoice: () -> Unit = {},
    onNavigateToPendingInvoices: () -> Unit = onNavigateToInvoice,
    onNavigateToTax: () -> Unit = {},
    onAddSale: () -> Unit = {},
    onAddExpense: () -> Unit = {},
    onAddTransaction: () -> Unit = {}
) {
    val netProfit by viewModel.netProfit.collectAsState()
    val totalRevenue by viewModel.totalRevenue.collectAsState()
    val totalExpenses by viewModel.totalExpenses.collectAsState()
    val pendingReceivables by viewModel.pendingReceivables.collectAsState()
    val pendingInvoiceCount by viewModel.pendingInvoiceCount.collectAsState()
    val allTransactions by viewModel.allTransactions.collectAsState()
    val inventoryStats by viewModel.inventoryStats.collectAsState()
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol

    var selectedPeriod by remember { mutableStateOf(ChartPeriod.WEEK) }
    var allTimeGrouping by remember { mutableStateOf(AllTimeGrouping.MONTH) }
    var chartType by remember { mutableStateOf("DONUT") }

    val groupedRecent = remember(allTransactions) {
        val recent = allTransactions.sortedByDescending { it.timestamp }.take(4)
        CalculationUtils.groupTransactions(recent)
    }
    val todaySummary = remember(allTransactions) { CalculationUtils.calculateTodaySummary(allTransactions) }
    val paymentBreakdown = remember(allTransactions) { CalculationUtils.calculatePaymentBreakdown(allTransactions, "SALE") }
    val topItems = remember(inventoryStats) {
        inventoryStats.filter { it.totalRevenue > 0.0 || it.netProfit != 0.0 }.take(3)
    }
    val lowStockItems = remember(inventoryStats, lowStockThreshold, stockWarningsEnabled) {
        if (!stockWarningsEnabled) emptyList()
        else inventoryStats.filter { it.item.currentStock <= lowStockThreshold }
            .sortedBy { it.item.currentStock }
    }

    val periodTransactions = remember(allTransactions, selectedPeriod) {
        CalculationUtils.filterTransactionsForPeriod(allTransactions, selectedPeriod)
    }
    val periodRev = remember(periodTransactions) { periodTransactions.filter { it.type == "SALE" }.sumOf { it.amount } }
    val periodExp = remember(periodTransactions) { periodTransactions.filter { it.type == "EXPENSE" }.sumOf { it.amount } }
    val chartBuckets = remember(allTransactions, selectedPeriod, allTimeGrouping) {
        viewModel.getChartBuckets(allTransactions, selectedPeriod, allTimeGrouping)
    }
    val periodRangeLabel = remember(selectedPeriod, allTimeGrouping) {
        CalculationUtils.getPeriodRangeLabel(selectedPeriod, allTimeGrouping)
    }
    val marginPercent = remember(totalRevenue, netProfit) {
        if (totalRevenue > 0.0) ((netProfit / totalRevenue) * 100.0) else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Net Profit Card
        item {
            StonksCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "NET PROFIT",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (marginPercent != null) {
                            val positive = netProfit >= 0
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (positive) semanticColors.profitContainer else semanticColors.expenseContainer
                            ) {
                                Text(
                                    text = "${if (positive) "+" else ""}${"%.1f".format(marginPercent)}% margin",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (positive) semanticColors.profit else semanticColors.expense,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    AnimatedCurrencyText(
                        amount = netProfit,
                        currencySymbol = currency,
                        compact = abs(netProfit) >= 1_000_000.0,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (netProfit >= 0) MaterialTheme.colorScheme.onSurface else semanticColors.expense
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${allTransactions.size} total ${if (allTransactions.size == 1) "record" else "records"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (todaySummary.transactionCount > 0) {
                            val todayPositive = todaySummary.netProfit >= 0
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "Today: ${CalculationUtils.formatCompactSignedCurrency(todaySummary.netProfit, currency)} (${todaySummary.transactionCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (todayPositive) semanticColors.profit else semanticColors.expense,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Revenue & Expense Summary Tiles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricSummaryCard(
                    label = "REVENUE",
                    amount = totalRevenue,
                    currency = currency,
                    accentColor = semanticColors.profit,
                    containerTint = semanticColors.profitContainer,
                    isPositive = true,
                    modifier = Modifier.weight(1f)
                )
                MetricSummaryCard(
                    label = "EXPENSES",
                    amount = totalExpenses,
                    currency = currency,
                    accentColor = semanticColors.expense,
                    containerTint = semanticColors.expenseContainer,
                    isPositive = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Compact Quick Links (Invoice & Tax — Sale/Expense handled by compact + button)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionPill(
                    label = "New Invoice",
                    icon = Icons.Default.Receipt,
                    tint = semanticColors.info,
                    containerColor = semanticColors.infoContainer,
                    onClick = onNavigateToInvoice,
                    modifier = Modifier.weight(1f)
                )
                QuickActionPill(
                    label = "Tax Summary",
                    icon = Icons.Default.AccountBalance,
                    tint = semanticColors.warning,
                    containerColor = semanticColors.warningContainer,
                    onClick = onNavigateToTax,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Pending Invoices / Receivables Banner (when unpaid invoice sales exist)
        if (pendingReceivables > 0.0) {
            item(key = "pending_invoices_banner") {
                StonksCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = semanticColors.warningContainer.copy(alpha = 0.45f),
                    borderColor = semanticColors.warning.copy(alpha = 0.4f),
                    onClick = onNavigateToPendingInvoices
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(semanticColors.warningContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Receipt,
                                contentDescription = "Pending Invoices",
                                tint = semanticColors.warning,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${CalculationUtils.formatCompactCurrency(pendingReceivables, currency)} pending payment",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.warning,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$pendingInvoiceCount unpaid ${if (pendingInvoiceCount == 1) "invoice" else "invoices"} • Counts toward profit once marked Paid",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Invoices",
                            tint = semanticColors.warning
                        )
                    }
                }
            }
        }

        // Low-Stock Alert Banner (when enabled and applicable)
        if (stockWarningsEnabled && lowStockItems.isNotEmpty()) {
            item(key = "low_stock_banner") {
                val outCount = lowStockItems.count { it.item.currentStock <= 0 }
                val isCritical = outCount > 0
                val bannerFg = if (isCritical) semanticColors.expense else semanticColors.warning
                val bannerBg = if (isCritical) semanticColors.expenseContainer else semanticColors.warningContainer
                val previewNames = lowStockItems.take(3).joinToString(", ") {
                    "${it.item.name} (${it.item.currentStock})"
                } + if (lowStockItems.size > 3) " +${lowStockItems.size - 3} more" else ""

                StonksCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = bannerBg.copy(alpha = 0.55f),
                    borderColor = bannerFg.copy(alpha = 0.4f),
                    onClick = onNavigateToInventory
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bannerBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Low Stock Alert",
                                tint = bannerFg,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (outCount > 0) {
                                    "$outCount out of stock • ${lowStockItems.size} need attention"
                                } else {
                                    "${lowStockItems.size} ${if (lowStockItems.size == 1) "item" else "items"} running low"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = bannerFg
                            )
                            Text(
                                text = previewNames,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Inventory",
                            tint = bannerFg
                        )
                    }
                }
            }
        }

        // Analytics Breakdown Section
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "Breakdown",
                subtitle = periodRangeLabel,
                action = {
                    ChartTypeToggle(
                        chartType = chartType,
                        onSelect = { chartType = it }
                    )
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChartPeriod.entries.forEach { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text(period.label, maxLines = 1, softWrap = false) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            AnimatedVisibility(
                visible = selectedPeriod == ChartPeriod.ALL_TIME && chartType != "DONUT",
                enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Group:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    AllTimeGrouping.entries.forEach { grp ->
                        val selected = allTimeGrouping == grp
                        Surface(
                            onClick = { allTimeGrouping = grp },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = grp.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            StonksCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(250)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    AnimatedContent(
                        targetState = chartType,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                        label = "dashboard_chart_toggle"
                    ) { mode ->
                        when (mode) {
                            "DONUT" -> CircularProfitChart(revenue = periodRev, expense = periodExp)
                            "POINT" -> ProfitTrendPointChart(data = chartBuckets, rangeLabel = periodRangeLabel)
                            else -> ProfitBarChart(data = chartBuckets, rangeLabel = periodRangeLabel)
                        }
                    }
                }
            }
        }

        // Payment Method Breakdown (Sales)
        if (paymentBreakdown.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Sales by Payment Method",
                    subtitle = "Revenue distribution across payment channels"
                )
                Spacer(modifier = Modifier.height(10.dp))
                StonksCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        paymentBreakdown.take(5).forEach { entry ->
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${entry.paymentType} (${entry.transactionCount})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${CalculationUtils.formatCompactCurrency(entry.totalAmount, currency)} • ${(entry.share * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                val animatedShare by animateFloatAsState(
                                    targetValue = entry.share,
                                    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                                    label = "payment_share_${entry.paymentType}"
                                )
                                LinearProgressIndicator(
                                    progress = { animatedShare },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Performing Stock Items
        if (topItems.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Top Items",
                    subtitle = "Highest net profit from tracked stock",
                    action = {
                        TextButton(onClick = onNavigateToInventory) {
                            Text("All Stock", fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                StonksCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        topItems.forEachIndexed { idx, stat ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stat.item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Rev ${CalculationUtils.formatCompactCurrency(stat.totalRevenue, currency)} • ${stat.item.currentStock} left",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = CalculationUtils.formatCompactSignedCurrency(stat.netProfit, currency),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (stat.netProfit >= 0) semanticColors.profit else semanticColors.expense,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (idx < topItems.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions Header
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "Recent Transactions",
                action = if (allTransactions.isNotEmpty()) {
                    {
                        TextButton(onClick = onNavigateToHistory) {
                            Text("View All", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else null
            )
        }

        if (groupedRecent.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "No transactions yet",
                    description = "Record your first sale or expense to start seeing profit metrics and charts here.",
                    actionLabel = "Add First Transaction",
                    onAction = onAddTransaction
                )
            }
        } else {
            items(
                items = groupedRecent,
                key = { group -> group.firstOrNull()?.batchId?.takeIf { it.isNotBlank() } ?: group.first().id }
            ) { group ->
                Box(modifier = Modifier.animateItem()) {
                    if (group.size == 1) {
                        TransactionCard(
                            tx = group.first(),
                            showActions = false,
                            onEdit = {},
                            onDelete = {}
                        )
                    } else {
                        GroupedTransactionCard(
                            group = group,
                            showActions = false,
                            onEditItem = {},
                            onDeleteItem = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StonksCard(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun MetricSummaryCard(
    label: String,
    amount: Double,
    currency: String,
    accentColor: Color,
    containerTint: Color,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    StonksCard(modifier = modifier, shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(containerTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            AnimatedCurrencyText(
                amount = amount,
                currencySymbol = currency,
                compact = true,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

@Composable
private fun ChartTypeToggle(
    chartType: String,
    onSelect: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf(
                Triple("DONUT", "Donut", Icons.Default.PieChart),
                Triple("BAR", "Bar", Icons.Default.BarChart),
                Triple("POINT", "Trend", Icons.AutoMirrored.Filled.ShowChart)
            ).forEach { (id, label, icon) ->
                val selected = chartType == id
                Surface(
                    onClick = { onSelect(id) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        if (selected) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfitTrendPointChart(
    data: List<ChartBucket>,
    rangeLabel: String = "this period"
) {
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val zeroLineColor = MaterialTheme.colorScheme.outline
    val primaryColor = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    val subTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val hasAnyActivity = remember(data) { data.any { it.transactionCount > 0 } }
    if (data.isEmpty() || !hasAnyActivity) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No paid transactions in $rangeLabel yet.",
                style = MaterialTheme.typography.bodySmall,
                color = subTextColor
            )
        }
        return
    }

    val defaultIdx = remember(data) {
        data.indexOfLast { it.transactionCount > 0 }.takeIf { it >= 0 } ?: data.lastIndex
    }
    var selectedIdx by remember(data) { mutableStateOf(defaultIdx) }
    val clampedIdx = selectedIdx.coerceIn(0, data.lastIndex)
    val selectedPoint = data[clampedIdx]

    val values = data.map { it.netProfit }
    val minVal = minOf(0.0, values.minOrNull() ?: 0.0)
    val maxVal = maxOf(0.0, values.maxOrNull() ?: 1.0)
    val range = max(1.0, maxVal - minVal)
    val periodSum = values.sum()
    val lineColor = if (periodSum >= 0.0) semanticColors.profit else semanticColors.expense

    val progress = remember { Animatable(0f) }
    LaunchedEffect(data) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedPoint.detailLabel}  •  ${CalculationUtils.formatCompactSignedCurrency(selectedPoint.netProfit, currency)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        selectedPoint.transactionCount == 0 -> subTextColor
                        selectedPoint.netProfit >= 0 -> semanticColors.profit
                        else -> semanticColors.expense
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${selectedPoint.transactionCount} tx",
                    style = MaterialTheme.typography.labelSmall,
                    color = subTextColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = CalculationUtils.formatCompactSignedCurrency(maxVal, currency),
                    fontSize = 9.sp,
                    color = if (maxVal > 0) semanticColors.profit else subTextColor,
                    maxLines = 1,
                    softWrap = false
                )
                if (minVal < 0.0 && maxVal > 0.0) {
                    Text(
                        text = "${currency}0",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = subTextColor,
                        maxLines = 1
                    )
                }
                Text(
                    text = CalculationUtils.formatCompactSignedCurrency(minVal, currency),
                    fontSize = 9.sp,
                    color = if (minVal < 0) semanticColors.expense else subTextColor,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(data) {
                        detectTapGestures { offset ->
                            val count = data.size
                            val idx = if (count <= 1) 0 else ((offset.x / size.width) * (count - 1)).roundToInt().coerceIn(0, count - 1)
                            selectedIdx = idx
                        }
                    }
                    .pointerInput(data) {
                        detectDragGestures { change, _ ->
                            val count = data.size
                            val idx = if (count <= 1) 0 else ((change.position.x / size.width) * (count - 1)).roundToInt().coerceIn(0, count - 1)
                            selectedIdx = idx
                        }
                    }
            ) {
                val padX = 10.dp.toPx()
                val padY = 12.dp.toPx()
                val usableW = (size.width - padX * 2).coerceAtLeast(1f)
                val usableH = (size.height - padY * 2).coerceAtLeast(1f)
                val zeroY = padY + ((maxVal - 0.0) / range).toFloat() * usableH

                for (i in 0..3) {
                    val y = padY + usableH * (i / 3f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.2f
                    )
                }
                drawLine(
                    color = zeroLineColor.copy(alpha = 0.75f),
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 6f), 0f)
                )

                val count = data.size
                val pts = data.mapIndexed { idx, bucket ->
                    val x = if (count == 1) size.width / 2f else padX + (idx.toFloat() / (count - 1)) * usableW
                    val animVal = bucket.netProfit * progress.value
                    val y = padY + ((maxVal - animVal) / range).toFloat() * usableH
                    Offset(x, y)
                }

                if (pts.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until pts.size) {
                            val prev = pts[i - 1]
                            val curr = pts[i]
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }
                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(pts.last().x, zeroY)
                        lineTo(pts.first().x, zeroY)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                            startY = padY,
                            endY = size.height
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(
                            width = if (count > 16) 2.3.dp.toPx() else 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                val selPt = pts[clampedIdx]
                drawLine(
                    color = primaryColor.copy(alpha = 0.5f),
                    start = Offset(selPt.x, padY),
                    end = Offset(selPt.x, size.height - padY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f), 0f)
                )

                val dense = count > 14
                pts.forEachIndexed { idx, pt ->
                    val bucket = data[idx]
                    val isSelected = idx == clampedIdx
                    val isActive = bucket.transactionCount > 0
                    val nodeColor = when {
                        !isActive -> subTextColor.copy(alpha = 0.45f)
                        bucket.netProfit >= 0.0 -> semanticColors.profit
                        else -> semanticColors.expense
                    }
                    if (isSelected) {
                        drawCircle(color = nodeColor.copy(alpha = 0.25f), radius = 10.5.dp.toPx(), center = pt)
                        drawCircle(color = nodeColor, radius = 6.dp.toPx(), center = pt)
                        drawCircle(color = Color.White, radius = 2.8.dp.toPx(), center = pt)
                    } else if (!dense || isActive) {
                        val r = if (dense) 3.4.dp.toPx() else 4.2.dp.toPx()
                        drawCircle(color = nodeColor, radius = r, center = pt)
                        drawCircle(color = Color.White, radius = r * 0.45f, center = pt)
                    }
                }
            }
        }

        // X-axis labels (cleanly spaced for Hour / Today / Week / Month / Year / All Time)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 56.dp, top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val labelIndices = when {
                data.size <= 7 -> data.indices.toList()
                data.size == 12 -> listOf(0, 2, 4, 6, 8, 10, 11)
                data.size == 24 -> listOf(0, 6, 12, 18, 23)
                else -> listOf(
                    0,
                    data.size / 4,
                    data.size / 2,
                    (data.size * 3) / 4,
                    data.lastIndex
                ).distinct()
            }
            labelIndices.forEach { idx ->
                Text(
                    text = data[idx].label,
                    fontSize = 9.sp,
                    fontWeight = if (idx == clampedIdx) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == clampedIdx) primaryColor else textColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ProfitBarChart(
    data: List<ChartBucket>,
    rangeLabel: String = "this period"
) {
    val defaultSelected = remember(data) { data.lastOrNull { it.transactionCount > 0 } }
    var selectedBar by remember(data) { mutableStateOf(defaultSelected) }
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val zeroLineColor = MaterialTheme.colorScheme.outline
    val textColor = MaterialTheme.colorScheme.onSurface
    val subTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val progress = remember { Animatable(0f) }
    LaunchedEffect(data) {
        selectedBar = data.lastOrNull { it.transactionCount > 0 }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
        )
    }

    val hasAnyActivity = remember(data) { data.any { it.transactionCount > 0 } }
    if (data.isEmpty() || !hasAnyActivity) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No paid transactions in $rangeLabel yet.",
                style = MaterialTheme.typography.bodySmall,
                color = subTextColor
            )
        }
        return
    }

    val hasNegative = data.any { it.netProfit < 0 }
    val hasPositive = data.any { it.netProfit > 0 }
    val isSignedChart = hasNegative && hasPositive
    val maxMagnitude = data.maxOfOrNull { abs(it.netProfit) }?.takeIf { it > 0 } ?: 1.0
    val barWidth = when {
        data.size <= 7 -> 34.dp
        data.size <= 12 -> 28.dp
        else -> 22.dp
    }
    val barSpacing = when {
        data.size <= 7 -> 10.dp
        data.size <= 12 -> 8.dp
        else -> 6.dp
    }
    val chartHeight = 200.dp

    val scrollState = rememberScrollState()

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Text(
                text = selectedBar?.let {
                    "${it.detailLabel}  •  ${CalculationUtils.formatCompactSignedCurrency(it.netProfit, currency)}  •  ${it.transactionCount} tx"
                } ?: "Tap a bar to inspect period profit",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selectedBar != null) FontWeight.Bold else FontWeight.Medium,
                color = if (selectedBar != null) MaterialTheme.colorScheme.primary else subTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                if (isSignedChart) {
                    Text(
                        text = CalculationUtils.formatCompactSignedCurrency(maxMagnitude, currency),
                        fontSize = 9.sp,
                        color = semanticColors.profit,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${currency}0",
                        fontSize = 9.sp,
                        color = subTextColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = CalculationUtils.formatCompactSignedCurrency(-maxMagnitude, currency),
                        fontSize = 9.sp,
                        color = semanticColors.expense,
                        maxLines = 1,
                        softWrap = false
                    )
                } else {
                    for (i in 3 downTo 0) {
                        val rawVal = (maxMagnitude / 3) * i
                        val signedVal = if (hasNegative) -rawVal else rawVal
                        Text(
                            text = CalculationUtils.formatCompactCurrency(signedVal, currency),
                            fontSize = 9.sp,
                            color = subTextColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(scrollState)
            ) {
                val totalWidth = (barWidth + barSpacing) * data.size + 8.dp
                Canvas(modifier = Modifier.width(totalWidth).fillMaxHeight()) {
                    val steps = if (isSignedChart) 2 else 3
                    for (i in 0..steps) {
                        val y = size.height * (i.toFloat() / steps)
                        val isZero = isSignedChart && i == 1
                        drawLine(
                            color = if (isZero) zeroLineColor else gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = if (isZero) 3f else 1.5f
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .width(totalWidth)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(barSpacing),
                    verticalAlignment = Alignment.Bottom
                ) {
                    data.forEach { dataPoint ->
                        val profit = dataPoint.netProfit
                        val isActive = dataPoint.transactionCount > 0
                        val isSelected = selectedBar == dataPoint
                        val targetFraction = (abs(profit) / maxMagnitude).toFloat()
                        val animatedFraction = (targetFraction * progress.value).coerceIn(0f, 1f)
                        val baseColor = when {
                            !isActive -> gridColor.copy(alpha = 0.55f)
                            profit >= 0 -> semanticColors.profit
                            else -> semanticColors.expense
                        }
                        val barColor = if (selectedBar == null || isSelected) baseColor else baseColor.copy(alpha = 0.45f)

                        if (isSignedChart) {
                            Column(
                                modifier = Modifier
                                    .width(barWidth)
                                    .fillMaxHeight()
                                    .clickable { selectedBar = dataPoint },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (profit >= 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(if (isActive) animatedFraction else 0f)
                                                .defaultMinSize(minHeight = if (isActive) 3.dp else 2.dp)
                                                .background(
                                                    barColor,
                                                    RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                                )
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    if (profit < 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(animatedFraction)
                                                .defaultMinSize(minHeight = 3.dp)
                                                .background(
                                                    barColor,
                                                    RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)
                                                )
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .width(barWidth)
                                    .fillMaxHeight()
                                    .clickable { selectedBar = dataPoint },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Spacer(modifier = Modifier.weight(1f))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(if (isActive) animatedFraction else 0f)
                                        .defaultMinSize(minHeight = if (isActive) 3.dp else 2.dp)
                                        .background(
                                            barColor,
                                            RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 56.dp, top = 6.dp)
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(barSpacing)
        ) {
            data.forEach { bucket ->
                val isSelected = selectedBar == bucket
                Box(
                    modifier = Modifier.width(barWidth),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(
                        text = bucket.label,
                        fontSize = 9.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else textColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun CircularProfitChart(revenue: Double, expense: Double) {
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    val emptyTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val total = revenue + expense
    val revAngle = if (total > 0) (revenue / total).toFloat() * 360f else 0f
    val expAngle = if (total > 0) (expense / total).toFloat() * 360f else 0f

    var animationPlayed by remember { mutableStateOf(false) }
    LaunchedEffect(revenue, expense) {
        animationPlayed = false
        delay(50)
        animationPlayed = true
    }

    val animateRev by animateFloatAsState(
        targetValue = if (animationPlayed) revAngle else 0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "rev"
    )
    val animateExp by animateFloatAsState(
        targetValue = if (animationPlayed) expAngle else 0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "exp"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .height(206.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(168.dp)) {
                val strokeWidth = 26.dp.toPx()

                if (total == 0.0) {
                    drawArc(
                        color = emptyTrackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                } else {
                    if (animateRev > 0f) {
                        drawArc(
                            color = semanticColors.profit,
                            startAngle = -90f,
                            sweepAngle = animateRev,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                    if (animateExp > 0f) {
                        drawArc(
                            color = semanticColors.expense,
                            startAngle = -90f + animateRev,
                            sweepAngle = animateExp,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = "Period Net",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = CalculationUtils.formatCompactSignedCurrency(revenue - expense, currency),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (revenue >= expense) semanticColors.profit else semanticColors.expense,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (total > 0.0) {
                    val revShare = ((revenue / total) * 100.0).roundToInt()
                    Text(
                        text = "$revShare% rev",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val revPct = if (total > 0.0) ((revenue / total) * 100.0).roundToInt() else 0
        val expPct = if (total > 0.0) (100 - revPct) else 0

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(semanticColors.profit, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (total > 0.0) "Revenue ($revPct%)" else "Revenue",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = CalculationUtils.formatCompactCurrency(revenue, currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(semanticColors.expense, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (total > 0.0) "Expenses ($expPct%)" else "Expenses",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = CalculationUtils.formatCompactCurrency(expense, currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
