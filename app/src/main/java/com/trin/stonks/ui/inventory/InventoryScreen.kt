package com.trin.stonks.ui.inventory

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.InventoryItem
import com.trin.stonks.data.InventoryStats
import com.trin.stonks.ui.components.AnimatedCurrencyText
import com.trin.stonks.ui.components.EmptyStateCard
import com.trin.stonks.ui.components.LegendItem
import com.trin.stonks.ui.components.SectionHeader
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.utils.CalculationUtils
import com.trin.stonks.utils.CsvExportUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class InventorySortType(val label: String) {
    PROFIT_DESC("Profit (High to Low)"),
    PROFIT_ASC("Profit (Low to High)"),
    STOCK_DESC("Stock (High to Low)"),
    STOCK_ASC("Stock (Low to High)"),
    REVENUE_DESC("Revenue (High to Low)"),
    REVENUE_ASC("Revenue (Low to High)"),
    NAME_ASC("Name (A to Z)"),
    NAME_DESC("Name (Z to A)")
}

private enum class StockFilter(val label: String) {
    ALL("All"),
    IN_STOCK("In Stock"),
    LOW_STOCK("Low Stock"),
    OUT_OF_STOCK("Out of Stock")
}

@Composable
fun InventoryScreen(
    viewModel: AccountingViewModel,
    currentWorkspaceName: String = "Workspace",
    lowStockThreshold: Int = 5,
    stockWarningsEnabled: Boolean = true,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val statsList by viewModel.inventoryStats.collectAsState()
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol

    var showAddItemDialog by remember { mutableStateOf(false) }

    var editingItem by remember { mutableStateOf<InventoryItem?>(null) }
    var editName by remember { mutableStateOf("") }
    var editPrice by remember { mutableStateOf("") }
    var editStockValue by remember { mutableStateOf("") }

    var adjustingItem by remember { mutableStateOf<InventoryItem?>(null) }
    var adjustDeltaInput by remember { mutableStateOf("10") }

    var itemToDelete by remember { mutableStateOf<InventoryItem?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf(StockFilter.ALL) }
    var sortType by remember { mutableStateOf(InventorySortType.PROFIT_DESC) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val totalInventoryValue = remember(statsList) { statsList.sumOf { it.item.currentStock * it.item.defaultPrice } }
    val overallItemProfit = remember(statsList) { statsList.sumOf { it.netProfit } }
    val outOfStockCount = remember(statsList) { statsList.count { it.item.currentStock <= 0 } }
    val lowStockCount = remember(statsList, lowStockThreshold) { statsList.count { it.item.currentStock in 1..lowStockThreshold } }
    val alertCount = outOfStockCount + lowStockCount

    val filteredAndSortedList = remember(statsList, searchQuery, stockFilter, sortType, lowStockThreshold) {
        val byQuery = if (searchQuery.isBlank()) {
            statsList
        } else {
            statsList.filter { it.item.name.contains(searchQuery, ignoreCase = true) }
        }
        val filtered = when (stockFilter) {
            StockFilter.ALL -> byQuery
            StockFilter.IN_STOCK -> byQuery.filter { it.item.currentStock > lowStockThreshold }
            StockFilter.LOW_STOCK -> byQuery.filter { it.item.currentStock in 1..lowStockThreshold }
            StockFilter.OUT_OF_STOCK -> byQuery.filter { it.item.currentStock <= 0 }
        }
        when (sortType) {
            InventorySortType.PROFIT_DESC -> filtered.sortedByDescending { it.netProfit }
            InventorySortType.PROFIT_ASC -> filtered.sortedBy { it.netProfit }
            InventorySortType.STOCK_DESC -> filtered.sortedByDescending { it.item.currentStock }
            InventorySortType.STOCK_ASC -> filtered.sortedBy { it.item.currentStock }
            InventorySortType.REVENUE_DESC -> filtered.sortedByDescending { it.totalRevenue }
            InventorySortType.REVENUE_ASC -> filtered.sortedBy { it.totalRevenue }
            InventorySortType.NAME_ASC -> filtered.sortedBy { it.item.name.lowercase() }
            InventorySortType.NAME_DESC -> filtered.sortedByDescending { it.item.name.lowercase() }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddItemDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = "Add Item") },
                text = { Text("New Stock Item", fontWeight = FontWeight.SemiBold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Inventory Overview Card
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
                                text = "TOTAL INVENTORY VALUE",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (stockWarningsEnabled && alertCount > 0) {
                                Surface(
                                    onClick = {
                                        stockFilter = if (outOfStockCount > 0) StockFilter.OUT_OF_STOCK else StockFilter.LOW_STOCK
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (outOfStockCount > 0) semanticColors.expenseContainer else semanticColors.warningContainer
                                ) {
                                    Text(
                                        text = if (outOfStockCount > 0) "$outOfStockCount out • $lowStockCount low" else "$lowStockCount low stock",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (outOfStockCount > 0) semanticColors.expense else semanticColors.warning,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        AnimatedCurrencyText(
                            amount = totalInventoryValue,
                            currencySymbol = currency,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "OVERALL PROFIT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = CalculationUtils.formatSignedCurrency(overallItemProfit, currency),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (overallItemProfit >= 0) semanticColors.profit else semanticColors.expense,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(0.75f),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "TRACKED ITEMS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${statsList.size}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Performance Chart (shown when there are items)
            if (statsList.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Stock Performance",
                        subtitle = "Tap or drag on the chart to inspect items"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    StonksCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        ConnectedDotsInventoryChart(statsList = statsList)
                    }
                }
            }

            // Search, Sort & Export Controls + Status Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search stock items...") },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = "Search",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else null,
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Box {
                            Surface(
                                onClick = { sortMenuExpanded = true },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = "Sort Inventory",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                InventorySortType.entries.forEach { type ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = type.label,
                                                fontWeight = if (sortType == type) FontWeight.Bold else FontWeight.Normal,
                                                color = if (sortType == type) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = { sortType = type; sortMenuExpanded = false },
                                        trailingIcon = if (sortType == type) {
                                            {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        } else null
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = {
                                if (filteredAndSortedList.isEmpty()) {
                                    scope.launch { snackbarHostState.showSnackbar("No stock items to export") }
                                } else {
                                    try {
                                        CsvExportUtils.exportAndShareInventoryCsv(
                                            context = context,
                                            workspaceName = currentWorkspaceName,
                                            statsList = filteredAndSortedList
                                        )
                                    } catch (e: Exception) {
                                        scope.launch { snackbarHostState.showSnackbar("Export failed: ${e.message}") }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = "Export Inventory CSV",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val counts = mapOf(
                            StockFilter.ALL to statsList.size,
                            StockFilter.IN_STOCK to statsList.count { it.item.currentStock > lowStockThreshold },
                            StockFilter.LOW_STOCK to lowStockCount,
                            StockFilter.OUT_OF_STOCK to outOfStockCount
                        )
                        StockFilter.entries.forEach { filter ->
                            val cnt = counts[filter] ?: 0
                            FilterChip(
                                selected = stockFilter == filter,
                                onClick = { stockFilter = filter },
                                label = { Text("${filter.label} ($cnt)") },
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

            // Inventory Items List
            items(filteredAndSortedList, key = { it.item.id }) { stats ->
                val item = stats.item
                val stockBadgeBg = when {
                    !stockWarningsEnabled -> MaterialTheme.colorScheme.surfaceVariant
                    item.currentStock <= 0 -> semanticColors.expenseContainer
                    item.currentStock <= lowStockThreshold -> semanticColors.warningContainer
                    else -> semanticColors.profitContainer
                }
                val stockBadgeFg = when {
                    !stockWarningsEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    item.currentStock <= 0 -> semanticColors.expense
                    item.currentStock <= lowStockThreshold -> semanticColors.warning
                    else -> semanticColors.profit
                }
                val stockLabel = when {
                    !stockWarningsEnabled -> "${item.currentStock} in stock"
                    item.currentStock <= 0 -> "Out of stock"
                    item.currentStock <= lowStockThreshold -> "Low: ${item.currentStock} left"
                    else -> "${item.currentStock} in stock"
                }

                StonksCard(modifier = Modifier.fillMaxWidth().animateItem()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${CalculationUtils.formatCurrency(item.defaultPrice, currency)} • Value ${CalculationUtils.formatCurrency(item.currentStock * item.defaultPrice, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = stockBadgeBg
                                ) {
                                    Text(
                                        text = stockLabel,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = stockBadgeFg
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingItem = item
                                        editName = item.name
                                        editPrice = item.defaultPrice.toString()
                                        editStockValue = item.currentStock.toString()
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Edit Stock",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { itemToDelete = item },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete Item",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Quick Stock Adjust Bar (-1 / +1 / Restock or Adjust)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    if (item.currentStock > 0) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.adjustStock(item.id, -1)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (item.currentStock > 0) 0.7f else 0.3f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Remove,
                                        contentDescription = "Decrease stock by 1",
                                        modifier = Modifier.size(15.dp),
                                        tint = if (item.currentStock > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        "1",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (item.currentStock > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.adjustStock(item.id, 1)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = "Increase stock by 1",
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        "1",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Surface(
                                onClick = {
                                    adjustingItem = item
                                    adjustDeltaInput = "10"
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Tune,
                                        contentDescription = "Quick Adjust Stock",
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        "Quick Adjust",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text("Cost", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        CalculationUtils.formatCurrency(stats.totalCost, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Revenue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        CalculationUtils.formatCurrency(stats.totalRevenue, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Net Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = CalculationUtils.formatCurrency(stats.netProfit, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (stats.netProfit >= 0) semanticColors.profit else semanticColors.expense
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredAndSortedList.isEmpty()) {
                item {
                    val hasFilter = searchQuery.isNotBlank() || stockFilter != StockFilter.ALL
                    EmptyStateCard(
                        icon = if (hasFilter) Icons.Default.Search else Icons.Default.Inventory2,
                        title = if (hasFilter) "No matching stock items" else "No inventory items yet",
                        description = if (hasFilter) {
                            "Try clearing your search or switching the stock status filter."
                        } else {
                            "Add your products here to track stock levels, unit pricing, and per-item profitability."
                        },
                        actionLabel = if (hasFilter) "Reset Filters" else "Add Stock Item",
                        onAction = {
                            if (hasFilter) {
                                searchQuery = ""
                                stockFilter = StockFilter.ALL
                            } else {
                                showAddItemDialog = true
                            }
                        }
                    )
                }
            }
        }
    }

    if (adjustingItem != null) {
        val target = adjustingItem!!
        val delta = adjustDeltaInput.toIntOrNull()
        val resultingStock = delta?.let { (target.currentStock + it).coerceAtLeast(0) }
        AlertDialog(
            onDismissRequest = { adjustingItem = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Adjust Stock: ${target.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Current stock: ${target.currentStock} units. Enter a positive number to restock or a negative number to deduct.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(-10, -5, 5, 10, 25, 50).forEach { preset ->
                            val label = if (preset > 0) "+$preset" else "$preset"
                            FilterChip(
                                selected = delta == preset,
                                onClick = { adjustDeltaInput = preset.toString() },
                                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = adjustDeltaInput,
                        onValueChange = { adjustDeltaInput = it },
                        label = { Text("Adjustment (e.g., 10 or -5)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (resultingStock != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "New stock level: ${target.currentStock} → $resultingStock units",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = delta != null && delta != 0 && resultingStock != null,
                    onClick = {
                        if (resultingStock != null) {
                            val effectiveDelta = resultingStock - target.currentStock
                            if (effectiveDelta != 0) {
                                viewModel.adjustStock(target.id, effectiveDelta)
                                val sign = if (effectiveDelta > 0) "+" else ""
                                scope.launch { snackbarHostState.showSnackbar("${target.name}: $sign$effectiveDelta (now $resultingStock)") }
                            }
                            adjustingItem = null
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { adjustingItem = null }) { Text("Cancel") }
            }
        )
    }

    if (editingItem != null) {
        val validEdit = editName.isNotBlank() && editPrice.toDoubleOrNull() != null && (editStockValue.toIntOrNull() ?: -1) >= 0
        AlertDialog(
            onDismissRequest = { editingItem = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Edit Stock Item", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Item Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editPrice,
                            onValueChange = { editPrice = it },
                            label = { Text("Price ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = editStockValue,
                            onValueChange = { editStockValue = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Stock Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    Text(
                        text = "Current: ${editingItem?.name} • ${CalculationUtils.formatCurrency(editingItem?.defaultPrice ?: 0.0, currency)} • ${editingItem?.currentStock} in stock",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = validEdit,
                    onClick = {
                        val newName = editName.trim()
                        val newPrice = editPrice.toDoubleOrNull()
                        val newQty = editStockValue.toIntOrNull()
                        if (newName.isNotBlank() && newPrice != null && newQty != null && newQty >= 0 && editingItem != null) {
                            viewModel.updateInventoryItem(editingItem!!.id, newName, newPrice, newQty)
                            scope.launch { snackbarHostState.showSnackbar("Item updated successfully") }
                            editingItem = null
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) { Text("Cancel") }
            }
        )
    }

    if (itemToDelete != null) {
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete Inventory Item", fontWeight = FontWeight.Bold) },
            text = { Text("Delete '${itemToDelete?.name}'? This removes its stock record, while existing transaction history remains intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteInventoryItem(itemToDelete!!.id)
                        scope.launch { snackbarHostState.showSnackbar("Item deleted") }
                        itemToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showAddItemDialog) {
        var newName by remember { mutableStateOf("") }
        var newPrice by remember { mutableStateOf("") }
        var newQty by remember { mutableStateOf("0") }
        val validAdd = newName.isNotBlank() && newPrice.toDoubleOrNull() != null && (newQty.toIntOrNull() ?: -1) >= 0

        AlertDialog(
            onDismissRequest = { showAddItemDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Add New Stock Item", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Item Name") },
                        placeholder = { Text("e.g., Iced Latte") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newPrice,
                            onValueChange = { newPrice = it },
                            label = { Text("Price ($currency)") },
                            placeholder = { Text("0.00") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = newQty,
                            onValueChange = { newQty = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Initial Stock") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = validAdd,
                    onClick = {
                        val price = newPrice.toDoubleOrNull()
                        val qty = newQty.toIntOrNull()
                        if (newName.isNotBlank() && price != null && qty != null && qty >= 0) {
                            viewModel.addInventoryItem(newName.trim(), price, qty)
                            showAddItemDialog = false
                            scope.launch { snackbarHostState.showSnackbar("Stock item added") }
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Item")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddItemDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ConnectedDotsInventoryChart(statsList: List<InventoryStats>) {
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    if (statsList.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Not enough data for chart",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val profitColor = semanticColors.profit
    val priceColor = semanticColors.info
    val stockColor = semanticColors.warning
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val maxProfit = statsList.maxOfOrNull { abs(it.netProfit.toFloat()) }?.coerceAtLeast(1f) ?: 1f
    val maxPrice = statsList.maxOfOrNull { it.item.defaultPrice.toFloat() }?.coerceAtLeast(1f) ?: 1f
    val maxStock = statsList.maxOfOrNull { it.item.currentStock.toFloat() }?.coerceAtLeast(1f) ?: 1f

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val currentIndex = selectedIndex?.takeIf { it in statsList.indices }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 10.dp)
    ) {
        AnimatedVisibility(visible = currentIndex != null) {
            if (currentIndex != null) {
                val stat = statsList[currentIndex]
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = stat.item.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text("Stock", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${stat.item.currentStock}",
                                    color = stockColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Price", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    CalculationUtils.formatCurrency(stat.item.defaultPrice, currency),
                                    color = priceColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("Profit", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    CalculationUtils.formatCurrency(stat.netProfit, currency),
                                    color = if (stat.netProfit >= 0) profitColor else semanticColors.expense,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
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
                .height(210.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(30.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Max", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("0", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(statsList) {
                            detectTapGestures { offset ->
                                val spacing = if (statsList.size > 1) size.width / (statsList.size - 1) else size.width / 2
                                val index = (offset.x / spacing).roundToInt().coerceIn(0, statsList.lastIndex)
                                selectedIndex = index
                            }
                        }
                        .pointerInput(statsList) {
                            detectDragGestures { change, _ ->
                                val spacing = if (statsList.size > 1) size.width / (statsList.size - 1) else size.width / 2
                                val index = (change.position.x / spacing).roundToInt().coerceIn(0, statsList.lastIndex)
                                selectedIndex = index
                            }
                        }
                ) {
                    val width = size.width
                    val height = size.height

                    val gridLines = 4
                    for (i in 0..gridLines) {
                        val y = height * (i.toFloat() / gridLines)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.5f
                        )
                    }

                    val spacing = if (statsList.size > 1) width / (statsList.size - 1) else width / 2

                    currentIndex?.let { index ->
                        val x = if (statsList.size > 1) index * spacing else spacing
                        drawLine(
                            color = gridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, height),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        )
                    }

                    fun drawMetricLine(
                        metricExtractor: (InventoryStats) -> Float,
                        maxVal: Float,
                        lineColor: Color
                    ) {
                        val path = Path()
                        val points = mutableListOf<Offset>()

                        statsList.forEachIndexed { index, stat ->
                            val x = if (statsList.size > 1) index * spacing else spacing
                            val rawValue = metricExtractor(stat)
                            val normalized = (abs(rawValue) / maxVal).coerceIn(0f, 1f)
                            val y = height - (normalized * height)

                            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            points.add(Offset(x, y))
                        }

                        drawPath(
                            path = path,
                            color = lineColor,
                            style = Stroke(
                                width = 2.8.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        points.forEachIndexed { index, point ->
                            val isSelected = index == currentIndex
                            val radiusOuter = if (isSelected) 7.5.dp.toPx() else 4.5.dp.toPx()
                            val radiusInner = if (isSelected) 3.5.dp.toPx() else 2.2.dp.toPx()

                            drawCircle(color = lineColor, radius = radiusOuter, center = point)
                            drawCircle(color = Color.White, radius = radiusInner, center = point)
                        }
                    }

                    drawMetricLine({ it.item.currentStock.toFloat() }, maxStock, stockColor)
                    drawMetricLine({ it.item.defaultPrice.toFloat() }, maxPrice, priceColor)
                    drawMetricLine({ it.netProfit.toFloat() }, maxProfit, profitColor)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            LegendItem(color = profitColor, label = "Profit")
            LegendItem(color = priceColor, label = "Price")
            LegendItem(color = stockColor, label = "Stock")
        }
    }
}
