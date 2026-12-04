package com.trin.stonks.ui.transactions

import android.app.DatePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.InventoryItem
import com.trin.stonks.data.ReceiptStorageMode
import com.trin.stonks.data.Transaction
import com.trin.stonks.ui.components.CollapsibleSection
import com.trin.stonks.ui.components.EmptyStateCard
import com.trin.stonks.ui.components.ReceiptViewerDialog
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.components.createCameraUri
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.utils.AppPreferences
import com.trin.stonks.utils.CalculationUtils
import com.trin.stonks.utils.CsvExportUtils
import com.trin.stonks.utils.ImageUtils
import com.trin.stonks.utils.TransactionSortOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class TransactionPrefill(
    val isSale: Boolean = true,
    val itemName: String = "",
    val quantity: Int = 1,
    val unitPrice: Double? = null,
    val createdBy: String? = null,
    val paymentType: String? = null,
    val note: String = "",
    val affectsStockOverride: Boolean? = null
)

@Composable
fun TransactionHistoryScreen(
    viewModel: AccountingViewModel,
    profiles: List<String>,
    paymentTypes: List<String>,
    currentWorkspaceName: String,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    onAddTransaction: () -> Unit = {},
    onDuplicateTransaction: (Transaction) -> Unit = {},
    onCreateInvoice: (List<Transaction>) -> Unit
) {
    val context = LocalContext.current
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    val transactions by viewModel.allTransactions.collectAsState()
    var transactionToDelete by remember { mutableStateOf<Transaction?>(null) }
    var batchToDelete by remember { mutableStateOf<List<Transaction>?>(null) }
    var transactionToEdit by remember { mutableStateOf<Transaction?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var filterYear by remember { mutableStateOf<String?>(null) }
    var filterMonth by remember { mutableStateOf<Int?>(null) }
    var filterType by remember { mutableStateOf("All") }
    var filterCreator by remember { mutableStateOf("All") }
    var filterPayment by remember { mutableStateOf("All") }
    var sortOrder by remember { mutableStateOf(TransactionSortOrder.NEWEST) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val availableYears = remember(transactions) {
        val cal = Calendar.getInstance()
        transactions.map { tx ->
            cal.timeInMillis = tx.timestamp
            cal.get(Calendar.YEAR)
        }.distinct().sortedDescending()
    }
    val monthNames = remember { DateFormatSymbols().shortMonths.toList() }

    val filtered = remember(
        transactions, filterYear, filterMonth, filterType, filterCreator, filterPayment, searchQuery
    ) {
        val txCal = Calendar.getInstance()
        transactions.filter { tx ->
            txCal.timeInMillis = tx.timestamp
            (filterYear == null || filterYear == "All" || txCal.get(Calendar.YEAR).toString() == filterYear) &&
                (filterMonth == null || (txCal.get(Calendar.MONTH) + 1) == filterMonth) &&
                (filterType == "All" || tx.type == filterType) &&
                (filterCreator == "All" || tx.createdBy == filterCreator) &&
                (filterPayment == "All" || tx.paymentType == filterPayment) &&
                (searchQuery.isBlank() ||
                    tx.itemName.contains(searchQuery, ignoreCase = true) ||
                    tx.note.contains(searchQuery, ignoreCase = true) ||
                    tx.paymentType.contains(searchQuery, ignoreCase = true) ||
                    tx.createdBy.contains(searchQuery, ignoreCase = true))
        }
    }

    val filteredNet = remember(filtered) {
        filtered.filter { it.isPaid }.sumOf { if (it.type == "SALE") it.amount else -it.amount }
    }
    val hasActiveFilters = filterYear != null || filterMonth != null || filterType != "All" ||
        filterCreator != "All" || filterPayment != "All" || searchQuery.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        // Full-Width Single-Line Search Bar (never wraps!)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = "Search item, note, user...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", modifier = Modifier.size(18.dp)) },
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

        // Quick Type Filter Chips + Compact Sort / Filter / CSV Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("All" to "All", "SALE" to "Sales", "EXPENSE" to "Expenses").forEach { (value, label) ->
                    FilterChip(
                        selected = filterType == value,
                        onClick = { filterType = value },
                        label = { Text(label, maxLines = 1) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
                filterYear?.let { y ->
                    ActiveFilterPill(label = y, onClear = { filterYear = null })
                }
                filterMonth?.let { m ->
                    ActiveFilterPill(label = monthNames.getOrElse(m - 1) { "?" }, onClear = { filterMonth = null })
                }
                if (filterCreator != "All") {
                    ActiveFilterPill(label = filterCreator, onClear = { filterCreator = "All" })
                }
                if (filterPayment != "All") {
                    ActiveFilterPill(label = filterPayment, onClear = { filterPayment = "All" })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Surface(
                        onClick = { sortMenuExpanded = true },
                        shape = RoundedCornerShape(11.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort Transactions", modifier = Modifier.size(18.dp))
                        }
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        TransactionSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = order.label,
                                        fontWeight = if (sortOrder == order) FontWeight.Bold else FontWeight.Normal,
                                        color = if (sortOrder == order) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = { sortOrder = order; sortMenuExpanded = false },
                                trailingIcon = if (sortOrder == order) {
                                    { Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary) }
                                } else null
                            )
                        }
                    }
                }
                Surface(
                    onClick = { showFilterDialog = true },
                    shape = RoundedCornerShape(11.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BadgedBox(badge = {
                            val cnt = listOfNotNull(
                                if (filterYear != null && filterYear != "All") 1 else null,
                                if (filterMonth != null) 1 else null,
                                if (filterType != "All") 1 else null,
                                if (filterCreator != "All") 1 else null,
                                if (filterPayment != "All") 1 else null
                            ).sum()
                            if (cnt > 0) Badge { Text(cnt.toString()) }
                        }) {
                            Icon(Icons.Default.FilterList, contentDescription = "Filters", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Surface(
                    onClick = {
                        if (filtered.isEmpty()) {
                            scope.launch { snackbarHostState.showSnackbar("No transactions to export") }
                        } else {
                            try {
                                CsvExportUtils.exportAndShareTransactionsCsv(
                                    context = context,
                                    workspaceName = currentWorkspaceName,
                                    transactions = filtered
                                )
                            } catch (e: Exception) {
                                scope.launch { snackbarHostState.showSnackbar("Export failed: ${e.message}") }
                            }
                        }
                    },
                    shape = RoundedCornerShape(11.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Download, contentDescription = "Export CSV", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Count & Filtered Net Summary Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Showing ${filtered.size} ${if (filtered.size == 1) "transaction" else "transactions"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (filtered.isNotEmpty()) {
                Text(
                    text = "Net: ${CalculationUtils.formatCompactSignedCurrency(filteredNet, currency)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (filteredNet >= 0) semanticColors.profit else semanticColors.expense,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        val grouped = remember(filtered, sortOrder) {
            CalculationUtils.sortTransactionGroups(CalculationUtils.groupTransactions(filtered), sortOrder)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            if (grouped.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = if (hasActiveFilters) Icons.Default.Search else Icons.AutoMirrored.Filled.ReceiptLong,
                        title = if (hasActiveFilters) "No matching transactions" else "No transactions yet",
                        description = if (hasActiveFilters) {
                            "Try adjusting your search or clearing active filters."
                        } else {
                            "Log your sales and expenses to keep a complete cloud-synced ledger."
                        },
                        actionLabel = if (hasActiveFilters) "Clear Filters" else "Add First Transaction",
                        onAction = {
                            if (hasActiveFilters) {
                                searchQuery = ""
                                filterYear = null
                                filterMonth = null
                                filterType = "All"
                                filterCreator = "All"
                                filterPayment = "All"
                            } else {
                                onAddTransaction()
                            }
                        }
                    )
                }
            } else {
                items(
                    items = grouped,
                    key = { g -> g.firstOrNull()?.batchId?.takeIf { it.isNotBlank() } ?: g.first().id }
                ) { group ->
                    Box(modifier = Modifier.animateItem()) {
                        if (group.size == 1) {
                            val tx = group.first()
                            TransactionCard(
                                tx = tx,
                                onEdit = { transactionToEdit = tx },
                                onDelete = { transactionToDelete = tx },
                                onDuplicate = { onDuplicateTransaction(tx) },
                                onCreateInvoice = { onCreateInvoice(listOf(tx)) },
                                onMarkPaid = if (tx.isPending && tx.invoiceNumber.isNotBlank()) {
                                    {
                                        viewModel.updateCloudInvoiceStatus(tx.invoiceNumber, "PAID")
                                        scope.launch {
                                            snackbarHostState.showSnackbar("${tx.invoiceNumber} marked Paid • Added to profit")
                                        }
                                    }
                                } else null
                            )
                        } else {
                            val invNum = group.firstOrNull { it.isPending && it.invoiceNumber.isNotBlank() }?.invoiceNumber
                            GroupedTransactionCard(
                                group = group,
                                onEditItem = { transactionToEdit = it },
                                onDeleteItem = { transactionToDelete = it },
                                onDeleteBatch = { batchToDelete = group },
                                onCreateInvoice = { onCreateInvoice(group) },
                                onMarkPaid = if (invNum != null) {
                                    {
                                        viewModel.updateCloudInvoiceStatus(invNum, "PAID")
                                        scope.launch {
                                            snackbarHostState.showSnackbar("$invNum marked Paid • Added to profit")
                                        }
                                    }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }

    if (transactionToDelete != null) {
        val target = transactionToDelete!!
        AlertDialog(
            onDismissRequest = { transactionToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete Transaction", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    buildString {
                        append("Are you sure you want to delete '${target.itemName}'?")
                        if (target.affectsStock) {
                            append("\n\nIts stock change (${if (target.type == "SALE") "+${target.quantity}" else "-${target.quantity}"}) will also be reversed.")
                        }
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTransaction(target.id)
                        transactionToDelete = null
                        scope.launch { snackbarHostState.showSnackbar("Transaction deleted") }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { transactionToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (batchToDelete != null) {
        val targetBatch = batchToDelete!!
        val hasStockLinked = targetBatch.any { it.affectsStock }
        AlertDialog(
            onDismissRequest = { batchToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete Entire Batch", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    buildString {
                        append("Delete all ${targetBatch.size} items in this grouped transaction?")
                        if (hasStockLinked) {
                            append("\n\nInventory quantities for stock-synced items will also be reversed.")
                        }
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTransactionBatch(targetBatch)
                        batchToDelete = null
                        scope.launch { snackbarHostState.showSnackbar("Deleted ${targetBatch.size} items") }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { batchToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (transactionToEdit != null) {
        EditTransactionDialog(
            transaction = transactionToEdit!!,
            profiles = profiles,
            paymentTypes = paymentTypes,
            onDismiss = { transactionToEdit = null },
            onSave = { id, type, name, amount, quantity, unitPrice, createdBy, paymentType, batchId, note, affectsStock, receiptBytes, removeReceipt ->
                viewModel.updateTransaction(
                    id = id,
                    type = type,
                    name = name,
                    amt = amount,
                    qty = quantity,
                    up = unitPrice,
                    cb = createdBy,
                    pt = paymentType,
                    bid = batchId,
                    note = note,
                    affectsStock = affectsStock,
                    receiptBytes = receiptBytes,
                    removeReceipt = removeReceipt
                )
                transactionToEdit = null
                scope.launch { snackbarHostState.showSnackbar("Transaction updated") }
            }
        )
    }

    if (showFilterDialog) {
        FilterDialog(
            years = availableYears,
            monthNames = monthNames,
            profiles = profiles,
            paymentTypes = paymentTypes,
            currentYear = filterYear,
            currentMonth = filterMonth,
            currentType = filterType,
            currentCreator = filterCreator,
            currentPayment = filterPayment,
            onDismiss = { showFilterDialog = false },
            onApply = { y, m, t, c, p ->
                filterYear = y
                filterMonth = m
                filterType = t
                filterCreator = c
                filterPayment = p
                showFilterDialog = false
            }
        )
    }
}

@Composable
private fun ActiveFilterPill(label: String, onClear: () -> Unit) {
    FilterChip(
        selected = true,
        onClick = onClear,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove filter", modifier = Modifier.size(16.dp)) },
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
private fun TransactionTypeSegmentedToggle(
    isSale: Boolean,
    onSelect: (Boolean) -> Unit
) {
    val semanticColors = StonksThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = { onSelect(true) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            color = if (isSale) semanticColors.profitContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(
                width = if (isSale) 1.5.dp else 1.dp,
                color = if (isSale) semanticColors.profit else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Row(
                modifier = Modifier.padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = null,
                    tint = if (isSale) semanticColors.profit else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Sale",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSale) semanticColors.profit else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Surface(
            onClick = { onSelect(false) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            color = if (!isSale) semanticColors.expenseContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(
                width = if (!isSale) 1.5.dp else 1.dp,
                color = if (!isSale) semanticColors.expense else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Row(
                modifier = Modifier.padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = null,
                    tint = if (!isSale) semanticColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Expense",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (!isSale) semanticColors.expense else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun TransactionCard(
    tx: Transaction,
    showActions: Boolean = true,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: (() -> Unit)? = null,
    onCreateInvoice: (() -> Unit)? = null,
    onMarkPaid: (() -> Unit)? = null
) {
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    var showReceiptViewer by remember { mutableStateOf(false) }
    var showFullNote by remember { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("dd MMM yy, HH:mm", Locale.getDefault()) }
    val formattedDate = remember(tx.timestamp) { dateFormatter.format(Date(tx.timestamp)) }
    val isSale = tx.type == "SALE"
    val accentColor = when {
        tx.isPending -> semanticColors.warning
        isSale -> semanticColors.profit
        else -> semanticColors.expense
    }
    val accentBg = when {
        tx.isPending -> semanticColors.warningContainer
        isSale -> semanticColors.profitContainer
        else -> semanticColors.expenseContainer
    }

    StonksCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSale) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = tx.itemName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (tx.affectsStock) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = "Stock Synced",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = "${tx.createdBy} • ${tx.paymentType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (tx.quantity > 1) {
                            "$formattedDate • ${tx.quantity} × ${CalculationUtils.formatCompactCurrency(tx.unitPrice, currency)}"
                        } else {
                            formattedDate
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tx.note.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clickable { showFullNote = true }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Notes,
                                contentDescription = "Note",
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = tx.note.take(55) + if (tx.note.length > 55) "…" else "",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = "${if (isSale) "+" else "-"}${CalculationUtils.formatCompactCurrency(tx.amount, currency)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (tx.isPending || tx.receiptUrl != null || showActions) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (tx.isPending) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = semanticColors.warningContainer
                            ) {
                                Text(
                                    text = if (tx.invoiceNumber.isNotBlank()) "PENDING • ${tx.invoiceNumber}" else "PENDING",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.warning,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (onMarkPaid != null) {
                                Surface(
                                    onClick = onMarkPaid,
                                    shape = RoundedCornerShape(50),
                                    color = semanticColors.profitContainer
                                ) {
                                    Text(
                                        text = "Mark Paid",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.profit,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        } else if (tx.invoiceNumber.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = semanticColors.profitContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "PAID • ${tx.invoiceNumber}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.profit,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (tx.receiptUrl != null) {
                            IconButton(
                                onClick = { showReceiptViewer = true },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Default.Receipt,
                                    contentDescription = "View Receipt",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (showActions) {
                            if (onCreateInvoice != null && isSale && tx.invoiceNumber.isBlank()) {
                                IconButton(onClick = onCreateInvoice, modifier = Modifier.size(30.dp)) {
                                    Icon(
                                        Icons.Default.Description,
                                        contentDescription = "Create Invoice",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (onDuplicate != null) {
                                IconButton(onClick = onDuplicate, modifier = Modifier.size(30.dp)) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "Duplicate",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Edit",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReceiptViewer && tx.receiptUrl != null) {
        ReceiptViewerDialog(
            receiptUrl = tx.receiptUrl,
            onDismiss = { showReceiptViewer = false }
        )
    }

    if (showFullNote && tx.note.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showFullNote = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Transaction Note", fontWeight = FontWeight.Bold) },
            text = { Text(tx.note) },
            confirmButton = { TextButton(onClick = { showFullNote = false }) { Text("Close") } }
        )
    }
}

@Composable
fun GroupedTransactionCard(
    group: List<Transaction>,
    showActions: Boolean = true,
    onEditItem: (Transaction) -> Unit,
    onDeleteItem: (Transaction) -> Unit,
    onDeleteBatch: (() -> Unit)? = null,
    onCreateInvoice: (() -> Unit)? = null,
    onMarkPaid: (() -> Unit)? = null
) {
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    val first = group.first()
    val isPendingGroup = group.any { it.isPending }
    val totalAmount = group.sumOf { it.amount }
    val isSale = first.type == "SALE"
    val accentColor = when {
        isPendingGroup -> semanticColors.warning
        isSale -> semanticColors.profit
        else -> semanticColors.expense
    }
    val accentBg = when {
        isPendingGroup -> semanticColors.warningContainer
        isSale -> semanticColors.profitContainer
        else -> semanticColors.expenseContainer
    }
    val creator = first.createdBy
    val paymentType = first.paymentType
    val dateFormatter = remember { SimpleDateFormat("dd MMM yy, HH:mm", Locale.getDefault()) }
    val date = remember(first.timestamp) { dateFormatter.format(Date(first.timestamp)) }

    var showReceiptViewer by remember { mutableStateOf(false) }
    var selectedReceiptUrl by remember { mutableStateOf<String?>(null) }
    var showFullNote by remember { mutableStateOf(false) }
    var selectedNote by remember { mutableStateOf("") }

    StonksCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSale) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${if (isSale) "Sale" else "Expense"} (${group.size} items)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (group.any { it.affectsStock }) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = "Stock Synced",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = "$creator • $paymentType",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = date,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${if (isSale) "+" else "-"}${CalculationUtils.formatCompactCurrency(totalAmount, currency)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                    Row(modifier = Modifier.padding(top = 4.dp)) {
                        if (first.receiptUrl != null) {
                            IconButton(
                                onClick = {
                                    selectedReceiptUrl = first.receiptUrl
                                    showReceiptViewer = true
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Receipt,
                                    contentDescription = "View Receipt",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (onCreateInvoice != null && isSale) {
                            IconButton(
                                onClick = onCreateInvoice,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Description,
                                    contentDescription = "Create Invoice",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (showActions && onDeleteBatch != null) {
                            IconButton(
                                onClick = onDeleteBatch,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteSweep,
                                    contentDescription = "Delete Entire Batch",
                                    modifier = Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            if (isPendingGroup) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = semanticColors.warningContainer
                    ) {
                        Text(
                            text = if (first.invoiceNumber.isNotBlank()) "PENDING • ${first.invoiceNumber}" else "PENDING",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.warning,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (onMarkPaid != null) {
                        Surface(
                            onClick = onMarkPaid,
                            shape = RoundedCornerShape(50),
                            color = semanticColors.profitContainer
                        ) {
                            Text(
                                text = "Mark Paid",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.profit,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(8.dp))

            group.forEach { tx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${tx.quantity} × ${tx.itemName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${CalculationUtils.formatCurrency(tx.unitPrice, currency)} each",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (tx.note.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable {
                                    selectedNote = tx.note
                                    showFullNote = true
                                }
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Notes,
                                    contentDescription = "Note",
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = tx.note.take(40) + if (tx.note.length > 40) "…" else "",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (showActions) {
                        Row {
                            if (tx.receiptUrl != null) {
                                IconButton(
                                    onClick = {
                                        selectedReceiptUrl = tx.receiptUrl
                                        showReceiptViewer = true
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Receipt,
                                        contentDescription = "Receipt",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(onClick = { onEditItem(tx) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(14.dp))
                            }
                            IconButton(onClick = { onDeleteItem(tx) }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReceiptViewer && selectedReceiptUrl != null) {
        ReceiptViewerDialog(
            receiptUrl = selectedReceiptUrl!!,
            onDismiss = { showReceiptViewer = false }
        )
    }

    if (showFullNote && selectedNote.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showFullNote = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Transaction Note", fontWeight = FontWeight.Bold) },
            text = { Text(selectedNote) },
            confirmButton = { TextButton(onClick = { showFullNote = false }) { Text("Close") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiItemTransactionDialog(
    profiles: List<String>,
    paymentTypes: List<String>,
    inventoryList: List<InventoryItem>,
    hasReceiptSupport: Boolean = true,
    receiptStorageMode: ReceiptStorageMode = ReceiptStorageMode.LOCAL,
    persistUpdateInventory: Boolean = false,
    defaultUpdateInventory: Boolean = false,
    onPersistUpdateInventoryChanged: (persist: Boolean, currentValue: Boolean) -> Unit = { _, _ -> },
    onUpdateInventoryChanged: (Boolean) -> Unit = {},
    defaultProfile: String? = null,
    defaultPaymentType: String? = null,
    prefill: TransactionPrefill? = null,
    onDismiss: () -> Unit,
    onSave: (
        type: String,
        createdBy: String,
        paymentType: String,
        items: List<Triple<String, Int, Double>>,
        receiptBytes: ByteArray?,
        note: String,
        affectsStock: Boolean,
        customTimestamp: Long?
    ) -> Unit
) {
    val currency = StonksThemeTokens.currencySymbol
    val initialProfile = prefill?.createdBy?.takeIf { it in profiles }
        ?: defaultProfile?.takeIf { it in profiles }
        ?: profiles.firstOrNull()
        ?: "Owner"
    val initialPayment = prefill?.paymentType?.takeIf { it in paymentTypes }
        ?: defaultPaymentType?.takeIf { it in paymentTypes }
        ?: paymentTypes.firstOrNull()
        ?: "Cash"

    var selectedProfile by remember { mutableStateOf(initialProfile) }
    var selectedPayment by remember { mutableStateOf(initialPayment) }

    LaunchedEffect(profiles) {
        if (profiles.isNotEmpty() && selectedProfile !in profiles) {
            selectedProfile = defaultProfile?.takeIf { it in profiles } ?: profiles.first()
        }
    }
    LaunchedEffect(paymentTypes) {
        if (paymentTypes.isNotEmpty() && selectedPayment !in paymentTypes) {
            selectedPayment = defaultPaymentType?.takeIf { it in paymentTypes } ?: paymentTypes.first()
        }
    }
    var isSale by remember { mutableStateOf(prefill?.isSale ?: true) }
    var affectsStock by remember {
        mutableStateOf(
            AppPreferences.resolveInitialUpdateInventory(
                persistEnabled = persistUpdateInventory,
                savedValue = defaultUpdateInventory,
                explicitOverride = prefill?.affectsStockOverride
            )
        )
    }
    var rememberUpdateInventory by remember { mutableStateOf(persistUpdateInventory) }
    var note by remember { mutableStateOf(prefill?.note ?: "") }
    var customTimestamp by remember { mutableStateOf<Long?>(null) }

    var profileExpanded by remember { mutableStateOf(false) }
    var paymentExpanded by remember { mutableStateOf(false) }

    var receiptBytes by remember { mutableStateOf<ByteArray?>(null) }
    var receiptUri by remember { mutableStateOf<Uri?>(null) }

    data class LineItem(
        var name: String,
        var quantity: String,
        var unitPrice: String = "",
        var expanded: Boolean = false
    )

    val items = remember {
        mutableStateListOf(
            LineItem(
                name = prefill?.itemName ?: "",
                quantity = (prefill?.quantity ?: 1).toString(),
                unitPrice = prefill?.unitPrice?.let { CalculationUtils.formatCalculatorNumber(it) } ?: ""
            )
        )
    }

    var detailsExpanded by remember { mutableStateOf(true) }
    var itemsExpanded by remember { mutableStateOf(true) }
    var noteExpanded by remember { mutableStateOf(!prefill?.note.isNullOrBlank()) }

    val context = LocalContext.current
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            receiptUri = it
            receiptBytes = try {
                ImageUtils.compressImageFromUri(context, it)
            } catch (e: Exception) {
                null
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            receiptUri?.let {
                receiptBytes = try {
                    ImageUtils.compressImageFromUri(context, it)
                } catch (e: Exception) {
                    null
                }
            }
        }
    }

    val grandTotal = items.sumOf {
        (it.quantity.toIntOrNull()?.coerceAtLeast(0) ?: 0) * (it.unitPrice.toDoubleOrNull() ?: 0.0)
    }
    val hasValidItems = items.any {
        it.name.isNotBlank() && (it.quantity.toIntOrNull() ?: 0) >= 1
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(0.95f),
        title = {
            Column {
                Text(
                    text = if (prefill?.itemName?.isNotBlank() == true) "Duplicate Transaction" else "New Transaction",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                TransactionTypeSegmentedToggle(
                    isSale = isSale,
                    onSelect = { isSale = it }
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CollapsibleSection("Items", itemsExpanded, { itemsExpanded = !itemsExpanded }) {
                    items.forEachIndexed { index, item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExposedDropdownMenuBox(
                                    expanded = item.expanded && inventoryList.isNotEmpty(),
                                    onExpandedChange = { items[index] = item.copy(expanded = it) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = item.name,
                                        onValueChange = { input ->
                                            items[index] = item.copy(
                                                name = input,
                                                expanded = input.isNotBlank()
                                            )
                                        },
                                        label = { Text("Item Name", fontSize = 13.sp) },
                                        placeholder = { Text("Type or pick from stock") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryEditable),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        textStyle = MaterialTheme.typography.bodyMedium,
                                        trailingIcon = {
                                            if (inventoryList.isNotEmpty()) {
                                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = item.expanded)
                                            }
                                        }
                                    )
                                    ExposedDropdownMenu(
                                        expanded = item.expanded && inventoryList.isNotEmpty(),
                                        onDismissRequest = { items[index] = item.copy(expanded = false) }
                                    ) {
                                        inventoryList
                                            .filter { it.name.contains(item.name, ignoreCase = true) && it.name != item.name }
                                            .take(5)
                                            .forEach { stockItem ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Column {
                                                            Text(
                                                                stockItem.name,
                                                                fontWeight = FontWeight.Medium,
                                                                fontSize = 14.sp
                                                            )
                                                            Text(
                                                                "${CalculationUtils.formatCurrency(stockItem.defaultPrice, currency)} • ${stockItem.currentStock} left",
                                                                fontSize = 12.sp,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    },
                                                    onClick = {
                                                        items[index] = item.copy(
                                                            name = stockItem.name,
                                                            unitPrice = stockItem.defaultPrice.toString(),
                                                            expanded = false
                                                        )
                                                    }
                                                )
                                            }
                                    }
                                }
                                if (items.size > 1) {
                                    IconButton(
                                        onClick = { items.removeAt(index) },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.RemoveCircleOutline,
                                            contentDescription = "Remove Item",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = item.quantity,
                                    onValueChange = { items[index] = item.copy(quantity = it.filter { ch -> ch.isDigit() }) },
                                    label = { Text("Qty", fontSize = 13.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(0.38f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    textStyle = MaterialTheme.typography.bodyMedium
                                )

                                OutlinedTextField(
                                    value = item.unitPrice,
                                    onValueChange = { items[index] = item.copy(unitPrice = it) },
                                    label = { Text("Unit Price ($currency)", fontSize = 13.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(0.62f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    textStyle = MaterialTheme.typography.bodyMedium
                                )
                            }

                            val qty = item.quantity.toIntOrNull() ?: 0
                            val price = item.unitPrice.toDoubleOrNull() ?: 0.0
                            Text(
                                text = "Subtotal: ${CalculationUtils.formatCurrency(qty * price, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = { items.add(LineItem("", "1", "")) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Another Item")
                    }
                }

                CollapsibleSection(
                    title = "Details & Stock",
                    expanded = detailsExpanded,
                    onToggle = { detailsExpanded = !detailsExpanded },
                    subtitle = "$selectedProfile • $selectedPayment"
                ) {
                    ExposedDropdownMenuBox(
                        expanded = profileExpanded,
                        onExpandedChange = { profileExpanded = it },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedProfile,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Recorded By", fontSize = 13.sp) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = profileExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                        ExposedDropdownMenu(
                            expanded = profileExpanded,
                            onDismissRequest = { profileExpanded = false }
                        ) {
                            profiles.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p) },
                                    onClick = { selectedProfile = p; profileExpanded = false }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    ExposedDropdownMenuBox(
                        expanded = paymentExpanded,
                        onExpandedChange = { paymentExpanded = it },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedPayment,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Payment Method", fontSize = 13.sp) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                        ExposedDropdownMenu(
                            expanded = paymentExpanded,
                            onDismissRequest = { paymentExpanded = false }
                        ) {
                            paymentTypes.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p) },
                                    onClick = { selectedPayment = p; paymentExpanded = false }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Date Picker Row (Today or Custom Backdated Entry)
                    val dateDisplay = customTimestamp?.let {
                        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(it))
                    } ?: "Today (Now)"
                    Surface(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                timeInMillis = customTimestamp ?: System.currentTimeMillis()
                            }
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    val picked = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, year)
                                        set(Calendar.MONTH, month)
                                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                    }
                                    customTimestamp = picked.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = "Transaction Date",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Transaction Date",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = dateDisplay,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (customTimestamp != null) {
                                TextButton(onClick = { customTimestamp = null }) {
                                    Text("Today", fontSize = 12.sp)
                                }
                            } else {
                                Text(
                                    text = "Change",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Update Inventory Toggle + Persistent Option
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (affectsStock) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (affectsStock) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Update Inventory",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isSale) "Deducts sold quantity from stock" else "Adds purchased quantity to stock",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = affectsStock,
                                    onCheckedChange = { checked ->
                                        affectsStock = checked
                                        if (rememberUpdateInventory) {
                                            onUpdateInventoryChanged(checked)
                                        }
                                    }
                                )
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 6.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val next = !rememberUpdateInventory
                                        rememberUpdateInventory = next
                                        onPersistUpdateInventoryChanged(next, affectsStock)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = rememberUpdateInventory,
                                    onCheckedChange = { next ->
                                        rememberUpdateInventory = next
                                        onPersistUpdateInventoryChanged(next, affectsStock)
                                    },
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Remember this setting",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (rememberUpdateInventory) {
                                            "Future transactions will start with Update Inventory ${if (affectsStock) "ON" else "OFF"}"
                                        } else {
                                            "Keep ON/OFF choice saved for next transactions"
                                        },
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                CollapsibleSection(
                    title = "Note & Receipt",
                    expanded = noteExpanded,
                    onToggle = { noteExpanded = !noteExpanded },
                    subtitle = if (receiptUri != null) "Receipt attached" else "Optional"
                ) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note / Description", fontSize = 13.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                val uri = createCameraUri(context)
                                receiptUri = uri
                                cameraLauncher.launch(uri)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Camera", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (!hasReceiptSupport) {
                        Text(
                            text = "Add your ImgBB API key in Settings, or switch receipt handling to Local Device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    } else if (receiptUri != null) {
                        Text(
                            text = if (receiptStorageMode == ReceiptStorageMode.LOCAL) {
                                "Receipt photo attached • will be saved on this device"
                            } else {
                                "Receipt photo attached • will upload to ImgBB"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    } else {
                        Text(
                            text = if (receiptStorageMode == ReceiptStorageMode.LOCAL) {
                                "Receipt photos are saved privately on this device."
                            } else {
                                "Receipt photos will upload to ImgBB Cloud."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }

                // Live Grand Total Banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Amount",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = CalculationUtils.formatCurrency(grandTotal, currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = hasValidItems,
                onClick = {
                    val validItems = items.mapNotNull {
                        val name = it.name.trim()
                        val qty = it.quantity.toIntOrNull() ?: 0
                        val price = it.unitPrice.toDoubleOrNull() ?: 0.0
                        if (name.isBlank() || qty < 1) null else Triple(name, qty, price)
                    }
                    if (validItems.isNotEmpty()) {
                        if (rememberUpdateInventory) {
                            onUpdateInventoryChanged(affectsStock)
                        }
                        onSave(
                            if (isSale) "SALE" else "EXPENSE",
                            selectedProfile,
                            selectedPayment,
                            validItems,
                            receiptBytes,
                            note,
                            affectsStock,
                            customTimestamp
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Transaction")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionDialog(
    transaction: Transaction,
    profiles: List<String>,
    paymentTypes: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        id: String,
        type: String,
        name: String,
        amount: Double,
        quantity: Int,
        unitPrice: Double,
        createdBy: String,
        paymentType: String,
        batchId: String,
        note: String,
        affectsStock: Boolean,
        receiptBytes: ByteArray?,
        removeReceipt: Boolean
    ) -> Unit
) {
    val currency = StonksThemeTokens.currencySymbol
    var editName by remember { mutableStateOf(transaction.itemName) }
    var editQty by remember { mutableStateOf(transaction.quantity.toString()) }
    var editPrice by remember { mutableStateOf(transaction.unitPrice.toString()) }
    var editIsSale by remember { mutableStateOf(transaction.type == "SALE") }
    var editCreatedBy by remember { mutableStateOf(transaction.createdBy) }
    var editPaymentType by remember { mutableStateOf(transaction.paymentType) }
    var editNote by remember { mutableStateOf(transaction.note) }
    var editAffectsStock by remember { mutableStateOf(transaction.affectsStock) }

    var profileExpanded by remember { mutableStateOf(false) }
    var paymentExpanded by remember { mutableStateOf(false) }

    val parsedQty = editQty.toIntOrNull() ?: 0
    val calculatedAmount = parsedQty * (editPrice.toDoubleOrNull() ?: 0.0)

    val context = LocalContext.current
    var receiptBytes by remember { mutableStateOf<ByteArray?>(null) }
    var receiptUri by remember { mutableStateOf<Uri?>(null) }
    var removeReceipt by remember { mutableStateOf(false) }
    val hasExistingReceipt = transaction.receiptUrl != null && !removeReceipt

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            receiptUri = it
            removeReceipt = false
            receiptBytes = try {
                ImageUtils.compressImageFromUri(context, it)
            } catch (e: Exception) {
                null
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            receiptUri?.let {
                removeReceipt = false
                receiptBytes = try {
                    ImageUtils.compressImageFromUri(context, it)
                } catch (e: Exception) {
                    null
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(0.95f),
        title = {
            Column {
                Text(
                    "Edit Transaction",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                TransactionTypeSegmentedToggle(
                    isSale = editIsSale,
                    onSelect = { editIsSale = it }
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text("Item Name", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyMedium
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = editQty,
                        onValueChange = { editQty = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Qty", fontSize = 13.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.38f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium
                    )

                    OutlinedTextField(
                        value = editPrice,
                        onValueChange = { editPrice = it },
                        label = { Text("Price ($currency)", fontSize = 13.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.62f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium
                    )
                }

                Text(
                    text = "Total: ${CalculationUtils.formatCurrency(calculatedAmount, currency)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = profileExpanded,
                        onExpandedChange = { profileExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = editCreatedBy,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Profile", fontSize = 13.sp) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = profileExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                        ExposedDropdownMenu(
                            expanded = profileExpanded,
                            onDismissRequest = { profileExpanded = false }
                        ) {
                            profiles.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p) },
                                    onClick = { editCreatedBy = p; profileExpanded = false }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = paymentExpanded,
                        onExpandedChange = { paymentExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = editPaymentType,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Payment", fontSize = 13.sp) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                        ExposedDropdownMenu(
                            expanded = paymentExpanded,
                            onDismissRequest = { paymentExpanded = false }
                        ) {
                            paymentTypes.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p) },
                                    onClick = { editPaymentType = p; paymentExpanded = false }
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sync with Inventory",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    editAffectsStock && !transaction.affectsStock -> "Will adjust inventory stock on save"
                                    !editAffectsStock && transaction.affectsStock -> "Will reverse previous stock change"
                                    editAffectsStock -> "Stock differences reconciled automatically"
                                    else -> "Does not modify inventory stock"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = editAffectsStock, onCheckedChange = { editAffectsStock = it })
                    }
                }

                OutlinedTextField(
                    value = editNote,
                    onValueChange = { editNote = it },
                    label = { Text("Note / Description", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyMedium
                )

                Text("Receipt", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Gallery", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val uri = createCameraUri(context)
                            receiptUri = uri
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Camera", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                    }
                }

                if (receiptUri != null) {
                    Text(
                        "New receipt selected",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                } else if (hasExistingReceipt) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Receipt,
                                contentDescription = "Existing receipt",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Existing receipt attached",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { removeReceipt = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Remove", fontSize = 12.sp)
                        }
                    }
                } else {
                    Text(
                        if (removeReceipt) "Receipt will be removed" else "No receipt attached",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (removeReceipt) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = editName.isNotBlank() && parsedQty >= 1 && calculatedAmount >= 0.0,
                onClick = {
                    val qty = editQty.toIntOrNull() ?: 1
                    val price = editPrice.toDoubleOrNull() ?: 0.0
                    val total = qty * price
                    if (editName.isNotBlank() && qty >= 1) {
                        onSave(
                            transaction.id,
                            if (editIsSale) "SALE" else "EXPENSE",
                            editName.trim(),
                            total,
                            qty,
                            price,
                            editCreatedBy,
                            editPaymentType,
                            transaction.batchId,
                            editNote,
                            editAffectsStock,
                            receiptBytes,
                            removeReceipt
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterDialog(
    years: List<Int>,
    monthNames: List<String>,
    profiles: List<String>,
    paymentTypes: List<String>,
    currentYear: String?,
    currentMonth: Int?,
    currentType: String,
    currentCreator: String,
    currentPayment: String,
    onDismiss: () -> Unit,
    onApply: (year: String?, month: Int?, type: String, creator: String, payment: String) -> Unit
) {
    var year by remember { mutableStateOf(currentYear ?: "All") }
    var month by remember { mutableStateOf(currentMonth?.toString() ?: "All") }
    var type by remember { mutableStateOf(currentType) }
    var creator by remember { mutableStateOf(currentCreator) }
    var payment by remember { mutableStateOf(currentPayment) }

    var yearExpanded by remember { mutableStateOf(false) }
    var monthExpanded by remember { mutableStateOf(false) }
    var typeExpanded by remember { mutableStateOf(false) }
    var creatorExpanded by remember { mutableStateOf(false) }
    var paymentExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                "Filter Transactions",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = yearExpanded,
                    onExpandedChange = { yearExpanded = it }
                ) {
                    OutlinedTextField(
                        value = if (year == "All") "All years" else year,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Year") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = yearExpanded,
                        onDismissRequest = { yearExpanded = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("All years") },
                            onClick = { year = "All"; yearExpanded = false }
                        )
                        years.forEach { y ->
                            DropdownMenuItem(
                                text = { Text(y.toString()) },
                                onClick = { year = y.toString(); yearExpanded = false }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = monthExpanded,
                    onExpandedChange = { monthExpanded = it }
                ) {
                    OutlinedTextField(
                        value = if (month == "All") "All months" else monthNames.getOrElse(
                            month.toIntOrNull()?.minus(1) ?: -1
                        ) { "?" },
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Month") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = monthExpanded,
                        onDismissRequest = { monthExpanded = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("All months") },
                            onClick = { month = "All"; monthExpanded = false }
                        )
                        for (i in 1..12) {
                            DropdownMenuItem(
                                text = { Text(monthNames[i - 1]) },
                                onClick = { month = i.toString(); monthExpanded = false }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = it }
                ) {
                    OutlinedTextField(
                        value = type,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = typeExpanded,
                        onDismissRequest = { typeExpanded = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        listOf("All", "SALE", "EXPENSE").forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t) },
                                onClick = { type = t; typeExpanded = false }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = creatorExpanded,
                    onExpandedChange = { creatorExpanded = it }
                ) {
                    OutlinedTextField(
                        value = creator,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Recorded By") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = creatorExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = creatorExpanded,
                        onDismissRequest = { creatorExpanded = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("All") },
                            onClick = { creator = "All"; creatorExpanded = false }
                        )
                        profiles.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p) },
                                onClick = { creator = p; creatorExpanded = false }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = paymentExpanded,
                    onExpandedChange = { paymentExpanded = it }
                ) {
                    OutlinedTextField(
                        value = payment,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Payment Method") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = paymentExpanded,
                        onDismissRequest = { paymentExpanded = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("All") },
                            onClick = { payment = "All"; paymentExpanded = false }
                        )
                        paymentTypes.forEach { pt ->
                            DropdownMenuItem(
                                text = { Text(pt) },
                                onClick = { payment = pt; paymentExpanded = false }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(
                        if (year == "All") null else year,
                        if (month == "All") null else month.toIntOrNull(),
                        type,
                        creator,
                        payment
                    )
                },
                shape = RoundedCornerShape(12.dp)
            ) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = { onApply(null, null, "All", "All", "All") }) { Text("Clear All") }
        }
    )
}
