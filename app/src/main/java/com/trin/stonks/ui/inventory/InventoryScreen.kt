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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.InventoryItem
import com.trin.stonks.data.InventoryStats
import com.trin.stonks.data.Transaction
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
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
    val allTransactions by viewModel.allTransactions.collectAsState()
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol

    var showAddItemDialog by remember { mutableStateOf(false) }
    var inspectingStats by remember { mutableStateOf<InventoryStats?>(null) }

    var editingItem by remember { mutableStateOf<InventoryItem?>(null) }
    var editName by remember { mutableStateOf("") }
    var editPrice by remember { mutableStateOf("") }
    var editStockValue by remember { mutableStateOf("") }

    var adjustingItem by remember { mutableStateOf<InventoryItem?>(null) }
    var adjustDeltaInput by remember { mutableStateOf("10") }
    var adjustIsRestock by remember { mutableStateOf(true) }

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
            FloatingActionButton(
                onClick = { showAddItemDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Stock Item")
            }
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
                            compact = abs(totalInventoryValue) >= 1_000_000.0,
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
                                        text = CalculationUtils.formatCompactSignedCurrency(overallItemProfit, currency),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (overallItemProfit >= 0) semanticColors.profit else semanticColors.expense,
                                        maxLines = 1,
                                        softWrap = false,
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
                        title = "Stock Overview",
                        subtitle = "Tap any item below for detailed graphs"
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
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search stock items...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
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
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                    label = { Text("${filter.label} ($cnt)", maxLines = 1, softWrap = false) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                        Box {
                            Surface(
                                onClick = { sortMenuExpanded = true },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = "Sort Inventory",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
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
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = "Export Inventory CSV",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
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

                StonksCard(
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    onClick = { inspectingStats = stats }
                ) {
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
                                    text = "${CalculationUtils.formatCompactCurrency(item.defaultPrice, currency)} • Val ${CalculationUtils.formatCompactCurrency(item.currentStock * item.defaultPrice, currency)}",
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
                                        color = stockBadgeFg,
                                        maxLines = 1,
                                        softWrap = false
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

                        // Quick Stock Adjust Bar (-1 / +1 / Insights / Quick Adjust)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Remove,
                                        contentDescription = "Decrease stock by 1",
                                        modifier = Modifier.size(14.dp),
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
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = "Increase stock by 1",
                                        modifier = Modifier.size(14.dp),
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
                                onClick = { inspectingStats = stats },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ShowChart,
                                        contentDescription = "Item Performance Graph",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "Insights",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    adjustingItem = item
                                    adjustIsRestock = true
                                    adjustDeltaInput = "10"
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Tune,
                                        contentDescription = "Quick Adjust Stock",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "Adjust",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        "Cost",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = CalculationUtils.formatCompactCurrency(stats.totalCost, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        "Revenue",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = CalculationUtils.formatCompactCurrency(stats.totalRevenue, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        "Net Profit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = CalculationUtils.formatCompactSignedCurrency(stats.netProfit, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (stats.netProfit >= 0) semanticColors.profit else semanticColors.expense,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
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
        val magnitude = adjustDeltaInput.trim().removePrefix("-").removePrefix("+").toIntOrNull()
        val delta = magnitude?.let { if (adjustIsRestock) it else -it }
        val resultingStock = delta?.let { (target.currentStock + it).coerceAtLeast(0) }
        AlertDialog(
            onDismissRequest = { adjustingItem = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Adjust Stock: ${target.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Current stock: ${target.currentStock} units. Choose Restock or Deduct and enter a quantity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(true to "+ Restock", false to "− Deduct").forEach { (isAddMode, modeLabel) ->
                            val selected = adjustIsRestock == isAddMode
                            val activeBg = if (isAddMode) semanticColors.profitContainer else semanticColors.expenseContainer
                            val activeFg = if (isAddMode) semanticColors.profit else semanticColors.expense
                            Surface(
                                onClick = { adjustIsRestock = isAddMode },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) activeBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) activeFg else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = modeLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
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
                                onClick = {
                                    adjustIsRestock = preset > 0
                                    adjustDeltaInput = kotlin.math.abs(preset).toString()
                                },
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
                        onValueChange = { raw ->
                            val trimmed = raw.trim()
                            if (trimmed.startsWith("-")) adjustIsRestock = false
                            else if (trimmed.startsWith("+")) adjustIsRestock = true
                            adjustDeltaInput = trimmed.filter { it.isDigit() }
                        },
                        label = { Text(if (adjustIsRestock) "Restock Quantity" else "Deduct Quantity") },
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

    if (inspectingStats != null) {
        val currentStat = statsList.find { it.item.id == inspectingStats!!.item.id } ?: inspectingStats!!
        val itemTransactions = remember(allTransactions, currentStat.item.name) {
            allTransactions
                .filter { it.itemName.equals(currentStat.item.name, ignoreCase = true) }
                .sortedBy { it.timestamp }
        }
        ItemPerformanceDialog(
            stats = currentStat,
            itemTransactions = itemTransactions,
            lowStockThreshold = lowStockThreshold,
            stockWarningsEnabled = stockWarningsEnabled,
            onDismiss = { inspectingStats = null }
        )
    }
}

@Composable
private fun ItemPerformanceDialog(
    stats: InventoryStats,
    itemTransactions: List<Transaction>,
    lowStockThreshold: Int,
    stockWarningsEnabled: Boolean,
    onDismiss: () -> Unit
) {
    val item = stats.item
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    val paidTxs = remember(itemTransactions) { itemTransactions.filter { it.isPaid } }
    val pendingTxs = remember(itemTransactions) { itemTransactions.filter { it.isPending } }
    val unitsSold = remember(paidTxs) { paidTxs.filter { it.type == "SALE" }.sumOf { it.quantity } }
    val unitsBought = remember(paidTxs) { paidTxs.filter { it.type == "EXPENSE" }.sumOf { it.quantity } }
    val stockValue = item.currentStock * item.defaultPrice
    val roiPercent = remember(stats) {
        if (stats.totalCost > 0.0) ((stats.netProfit / stats.totalCost) * 100.0) else null
    }
    val marginPercent = remember(stats) {
        if (stats.totalRevenue > 0.0) ((stats.netProfit / stats.totalRevenue) * 100.0) else null
    }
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

    var chartMode by remember { mutableStateOf("TREND") }
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = stockBadgeBg
                            ) {
                                Text(
                                    text = "${item.currentStock} in stock",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = stockBadgeFg,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                            if (marginPercent != null) {
                                val pos = stats.netProfit >= 0
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (pos) semanticColors.profitContainer else semanticColors.expenseContainer
                                ) {
                                    Text(
                                        text = "${if (pos) "+" else ""}${"%.1f".format(marginPercent)}% margin",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (pos) semanticColors.profit else semanticColors.expense,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // KPI Grid (Price, Stock Value, Spent, Revenue, Net Profit, Units)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ItemKpiTile(
                            label = "UNIT PRICE",
                            value = CalculationUtils.formatCompactCurrency(item.defaultPrice, currency),
                            subtext = "Exact: ${CalculationUtils.formatCurrency(item.defaultPrice, currency)}",
                            valueColor = semanticColors.info,
                            modifier = Modifier.weight(1f)
                        )
                        ItemKpiTile(
                            label = "STOCK VALUE",
                            value = CalculationUtils.formatCompactCurrency(stockValue, currency),
                            subtext = "${item.currentStock} units on hand",
                            valueColor = semanticColors.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ItemKpiTile(
                            label = "TOTAL SPENT",
                            value = CalculationUtils.formatCompactCurrency(stats.totalCost, currency),
                            subtext = "$unitsBought units bought",
                            valueColor = semanticColors.expense,
                            modifier = Modifier.weight(1f)
                        )
                        ItemKpiTile(
                            label = "REVENUE",
                            value = CalculationUtils.formatCompactCurrency(stats.totalRevenue, currency),
                            subtext = "$unitsSold units sold",
                            valueColor = semanticColors.profit,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (stats.netProfit >= 0) semanticColors.profitContainer.copy(alpha = 0.5f) else semanticColors.expenseContainer.copy(alpha = 0.5f),
                        border = BorderStroke(
                            1.dp,
                            (if (stats.netProfit >= 0) semanticColors.profit else semanticColors.expense).copy(alpha = 0.35f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "NET PROFIT",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CalculationUtils.formatSignedCurrency(stats.netProfit, currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (stats.netProfit >= 0) semanticColors.profit else semanticColors.expense,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (roiPercent != null) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "ROI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${if (roiPercent >= 0) "+" else ""}${"%.0f".format(roiPercent)}%",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (roiPercent >= 0) semanticColors.profit else semanticColors.expense
                                    )
                                }
                            }
                        }
                    }
                }

                // Chart Mode Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Performance Graph",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            listOf("TREND" to "Trend", "BREAKDOWN" to "Compare").forEach { (id, lbl) ->
                                val selected = chartMode == id
                                Surface(
                                    onClick = { chartMode = id },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Graph Surface
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    if (chartMode == "TREND") {
                        ItemProfitTrendPointGraph(
                            paidTransactions = paidTxs,
                            currency = currency
                        )
                    } else {
                        ItemMetricComparisonBars(
                            spent = stats.totalCost,
                            revenue = stats.totalRevenue,
                            stockValue = stockValue,
                            netProfit = stats.netProfit,
                            currency = currency
                        )
                    }
                }

                // Recent Item Activity
                if (itemTransactions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Recent Activity (${itemTransactions.size}${if (pendingTxs.isNotEmpty()) " • ${pendingTxs.size} pending" else ""})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        itemTransactions.asReversed().take(5).forEach { tx ->
                            val isSale = tx.type == "SALE"
                            val amountColor = when {
                                tx.isPending -> semanticColors.warning
                                isSale -> semanticColors.profit
                                else -> semanticColors.expense
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${if (isSale) "Sale" else "Expense"} • ${tx.quantity} × ${CalculationUtils.formatCompactCurrency(tx.unitPrice, currency)}${if (tx.isPending) " (Pending)" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${dateFmt.format(Date(tx.timestamp))} • ${tx.paymentType}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${if (isSale) "+" else "-"}${CalculationUtils.formatCompactCurrency(tx.amount, currency)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = amountColor,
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
    }
}

@Composable
private fun ItemKpiTile(
    label: String,
    value: String,
    subtext: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ItemProfitTrendPointGraph(
    paidTransactions: List<Transaction>,
    currency: String
) {
    val semanticColors = StonksThemeTokens.colors
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }

    if (paidTransactions.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Record a paid sale or restock expense for this item to see its profit timeline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val cumulativePoints = remember(paidTransactions) {
        var running = 0.0
        paidTransactions.map { tx ->
            running += if (tx.type == "SALE") tx.amount else -tx.amount
            tx to running
        }
    }
    var selectedIdx by remember(cumulativePoints) { mutableStateOf(cumulativePoints.lastIndex) }
    val clampedIdx = selectedIdx.coerceIn(0, cumulativePoints.lastIndex)
    val selectedPair = cumulativePoints[clampedIdx]

    val values = cumulativePoints.map { it.second }
    val minVal = minOf(0.0, values.minOrNull() ?: 0.0)
    val maxVal = maxOf(0.0, values.maxOrNull() ?: 1.0)
    val range = max(1.0, maxVal - minVal)
    val lineColor = if ((values.lastOrNull() ?: 0.0) >= 0.0) semanticColors.profit else semanticColors.expense

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Selected point readout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (tx, cumProfit) = selectedPair
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${dateFmt.format(Date(tx.timestamp))} • ${if (tx.type == "SALE") "Sold" else "Bought"} ${tx.quantity} @ ${CalculationUtils.formatCompactCurrency(tx.unitPrice, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Cumulative: ${CalculationUtils.formatCompactSignedCurrency(cumProfit, currency)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (cumProfit >= 0) semanticColors.profit else semanticColors.expense
                )
            }
            Text(
                text = "${clampedIdx + 1}/${cumulativePoints.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = CalculationUtils.formatCompactSignedCurrency(maxVal, currency),
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = CalculationUtils.formatCompactSignedCurrency(minVal, currency),
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(cumulativePoints) {
                        detectTapGestures { offset ->
                            val count = cumulativePoints.size
                            val idx = if (count <= 1) 0 else ((offset.x / size.width) * (count - 1)).roundToInt().coerceIn(0, count - 1)
                            selectedIdx = idx
                        }
                    }
                    .pointerInput(cumulativePoints) {
                        detectDragGestures { change, _ ->
                            val count = cumulativePoints.size
                            val idx = if (count <= 1) 0 else ((change.position.x / size.width) * (count - 1)).roundToInt().coerceIn(0, count - 1)
                            selectedIdx = idx
                        }
                    }
            ) {
                val padY = 10.dp.toPx()
                val usableH = (size.height - padY * 2).coerceAtLeast(1f)
                val zeroY = padY + ((maxVal - 0.0) / range).toFloat() * usableH

                // Grid lines
                for (i in 0..3) {
                    val y = padY + usableH * (i / 3f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.5f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                }
                // Zero baseline
                drawLine(
                    color = gridColor,
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )

                val count = cumulativePoints.size
                val pts = cumulativePoints.mapIndexed { idx, (_, value) ->
                    val x = if (count == 1) size.width / 2f else (idx.toFloat() / (count - 1)) * size.width
                    val y = padY + ((maxVal - value) / range).toFloat() * usableH
                    Offset(x, y)
                }

                if (pts.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        pts.drop(1).forEach { lineTo(it.x, it.y) }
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
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Vertical cursor line
                val selPt = pts[clampedIdx]
                drawLine(
                    color = primaryColor.copy(alpha = 0.45f),
                    start = Offset(selPt.x, 0f),
                    end = Offset(selPt.x, size.height),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )

                // Point nodes
                pts.forEachIndexed { idx, pt ->
                    val isSale = cumulativePoints[idx].first.type == "SALE"
                    val nodeColor = if (isSale) semanticColors.profit else semanticColors.expense
                    val isSel = idx == clampedIdx
                    if (isSel) {
                        drawCircle(color = nodeColor.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = pt)
                    }
                    drawCircle(color = nodeColor, radius = if (isSel) 6.dp.toPx() else 4.dp.toPx(), center = pt)
                    drawCircle(color = Color.White, radius = if (isSel) 2.8.dp.toPx() else 1.8.dp.toPx(), center = pt)
                }
            }
        }
    }
}

@Composable
private fun ItemMetricComparisonBars(
    spent: Double,
    revenue: Double,
    stockValue: Double,
    netProfit: Double,
    currency: String
) {
    val semanticColors = StonksThemeTokens.colors
    val maxVal = maxOf(spent, revenue, stockValue, abs(netProfit), 1.0)
    val rows = listOf(
        Triple("Revenue", revenue, semanticColors.profit),
        Triple("Spent (Cost)", spent, semanticColors.expense),
        Triple("Stock Value", stockValue, semanticColors.warning),
        Triple("Net Profit", netProfit, if (netProfit >= 0) semanticColors.profit else semanticColors.expense)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { (label, amount, color) ->
            val fraction = (abs(amount) / maxVal).toFloat().coerceIn(0f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (label == "Net Profit") CalculationUtils.formatCompactSignedCurrency(amount, currency) else CalculationUtils.formatCompactCurrency(amount, currency),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction.coerceAtLeast(if (amount != 0.0) 0.04f else 0f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(5.dp))
                            .background(color)
                    )
                }
            }
        }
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
                                    CalculationUtils.formatCompactCurrency(stat.item.defaultPrice, currency),
                                    color = priceColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("Profit", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    CalculationUtils.formatCompactSignedCurrency(stat.netProfit, currency),
                                    color = if (stat.netProfit >= 0) profitColor else semanticColors.expense,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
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
