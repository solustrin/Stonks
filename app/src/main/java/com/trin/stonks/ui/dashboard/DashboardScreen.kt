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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.ChartPeriod
import com.trin.stonks.ui.components.AnimatedCurrencyText
import com.trin.stonks.ui.components.EmptyStateCard
import com.trin.stonks.ui.components.SectionHeader
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.ui.transactions.GroupedTransactionCard
import com.trin.stonks.ui.transactions.TransactionCard
import com.trin.stonks.utils.CalculationUtils
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun CleanDashboard(
    viewModel: AccountingViewModel,
    lowStockThreshold: Int = 5,
    stockWarningsEnabled: Boolean = true,
    onNavigateToHistory: () -> Unit,
    onNavigateToInventory: () -> Unit = {},
    onNavigateToInvoice: () -> Unit = {},
    onNavigateToTax: () -> Unit = {},
    onAddSale: () -> Unit = {},
    onAddExpense: () -> Unit = {},
    onAddTransaction: () -> Unit = {}
) {
    val netProfit by viewModel.netProfit.collectAsState()
    val totalRevenue by viewModel.totalRevenue.collectAsState()
    val totalExpenses by viewModel.totalExpenses.collectAsState()
    val allTransactions by viewModel.allTransactions.collectAsState()
    val inventoryStats by viewModel.inventoryStats.collectAsState()
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol

    var selectedPeriod by remember { mutableStateOf(ChartPeriod.WEEK) }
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
        val now = System.currentTimeMillis()
        val durationMillis = when (selectedPeriod) {
            ChartPeriod.HOUR -> 24 * 60 * 60 * 1000L
            ChartPeriod.DAY -> 7 * 24 * 60 * 60 * 1000L
            ChartPeriod.WEEK -> 28 * 24 * 60 * 60 * 1000L
            ChartPeriod.MONTH -> 365L * 24 * 60 * 60 * 1000L
            ChartPeriod.YEAR -> 5L * 365 * 24 * 60 * 60 * 1000L
        }
        allTransactions.filter { it.timestamp >= (now - durationMillis) }
    }
    val periodRev = remember(periodTransactions) { periodTransactions.filter { it.type == "SALE" }.sumOf { it.amount } }
    val periodExp = remember(periodTransactions) { periodTransactions.filter { it.type == "EXPENSE" }.sumOf { it.amount } }
    val barChartData = remember(allTransactions, selectedPeriod) { viewModel.getChartData(allTransactions, selectedPeriod) }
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
                                    text = "Today: ${CalculationUtils.formatSignedCurrency(todaySummary.netProfit, currency)} (${todaySummary.transactionCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (todayPositive) semanticColors.profit else semanticColors.expense,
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

        // Quick Actions Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    label = "Sale",
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    tint = semanticColors.profit,
                    containerColor = semanticColors.profitContainer,
                    onClick = onAddSale,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "Expense",
                    icon = Icons.AutoMirrored.Filled.TrendingDown,
                    tint = semanticColors.expense,
                    containerColor = semanticColors.expenseContainer,
                    onClick = onAddExpense,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "Invoice",
                    icon = Icons.Default.Receipt,
                    tint = semanticColors.info,
                    containerColor = semanticColors.infoContainer,
                    onClick = onNavigateToInvoice,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "Tax",
                    icon = Icons.Default.AccountBalance,
                    tint = semanticColors.warning,
                    containerColor = semanticColors.warningContainer,
                    onClick = onNavigateToTax,
                    modifier = Modifier.weight(1f)
                )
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
                subtitle = "Performance over selected timeframe",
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
                        label = { Text(period.label) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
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
                        if (mode == "DONUT") {
                            CircularProfitChart(revenue = periodRev, expense = periodExp)
                        } else {
                            ProfitBarChart(barChartData)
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
                                        text = "${CalculationUtils.formatCurrency(entry.totalAmount, currency)} • ${(entry.share * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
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
                                        text = "Rev ${CalculationUtils.formatCurrency(stat.totalRevenue, currency)} • ${stat.item.currentStock} left",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CalculationUtils.formatSignedCurrency(stat.netProfit, currency),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (stat.netProfit >= 0) semanticColors.profit else semanticColors.expense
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
private fun QuickActionTile(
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                Triple("BAR", "Bar", Icons.Default.BarChart)
            ).forEach { (id, label, icon) ->
                val selected = chartType == id
                Surface(
                    onClick = { onSelect(id) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProfitBarChart(data: List<Triple<String, Double, Int>>) {
    var selectedBar by remember { mutableStateOf<Triple<String, Double, Int>?>(null) }
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val zeroLineColor = MaterialTheme.colorScheme.outline
    val textColor = MaterialTheme.colorScheme.onSurface
    val subTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val progress = remember { Animatable(0f) }
    LaunchedEffect(data) {
        selectedBar = null
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
        )
    }

    if (data.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No transactions in this period yet.",
                style = MaterialTheme.typography.bodySmall,
                color = subTextColor
            )
        }
        return
    }

    val displayData = data.takeLast(12)
    val hasNegative = displayData.any { it.second < 0 }
    val hasPositive = displayData.any { it.second > 0 }
    val isSignedChart = hasNegative && hasPositive
    val maxMagnitude = displayData.maxOfOrNull { abs(it.second) }?.takeIf { it > 0 } ?: 1.0
    val barWidth = 30.dp
    val barSpacing = 10.dp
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
                    "${it.first}  •  ${CalculationUtils.formatSignedCurrency(it.second, currency)}  •  ${it.third} tx"
                } ?: "Tap a bar to inspect period profit",
                style = MaterialTheme.typography.labelMedium,
                color = if (selectedBar != null) MaterialTheme.colorScheme.primary else subTextColor,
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
                    Text(text = "+$currency${maxMagnitude.toInt()}", fontSize = 9.sp, color = semanticColors.profit)
                    Text(text = "${currency}0", fontSize = 9.sp, color = subTextColor, fontWeight = FontWeight.Bold)
                    Text(text = "-$currency${maxMagnitude.toInt()}", fontSize = 9.sp, color = semanticColors.expense)
                } else {
                    val prefix = if (hasNegative) "-$currency" else currency
                    for (i in 3 downTo 0) {
                        val value = (maxMagnitude / 3) * i
                        Text(text = "$prefix${value.toInt()}", fontSize = 9.sp, color = subTextColor)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(scrollState)
            ) {
                val totalWidth = (barWidth + barSpacing) * displayData.size + 8.dp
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
                    displayData.forEach { dataPoint ->
                        val (_, profit, _) = dataPoint
                        val isSelected = selectedBar == dataPoint
                        val targetFraction = (abs(profit) / maxMagnitude).toFloat()
                        val animatedFraction = (targetFraction * progress.value).coerceIn(0f, 1f)
                        val baseColor = if (profit >= 0) semanticColors.profit else semanticColors.expense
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
                                                .fillMaxHeight(animatedFraction)
                                                .defaultMinSize(minHeight = 3.dp)
                                                .background(
                                                    barColor,
                                                    RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp)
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
                                                    RoundedCornerShape(bottomStart = 7.dp, bottomEnd = 7.dp)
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
                                        .fillMaxHeight(animatedFraction)
                                        .defaultMinSize(minHeight = 3.dp)
                                        .background(
                                            barColor,
                                            RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp)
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
            displayData.forEach { (label, _, _) ->
                Box(
                    modifier = Modifier.width(barWidth),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(text = label, fontSize = 9.sp, color = textColor, maxLines = 1)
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

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Period Net",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = CalculationUtils.formatCurrency(revenue - expense, currency),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (revenue >= expense) semanticColors.profit else semanticColors.expense
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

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
                            text = "Revenue",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = CalculationUtils.formatCurrency(revenue, currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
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
                            text = "Expenses",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = CalculationUtils.formatCurrency(expense, currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
