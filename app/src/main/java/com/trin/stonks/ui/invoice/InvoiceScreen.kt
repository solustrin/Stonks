package com.trin.stonks.ui.invoice

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.CloudInvoice
import com.trin.stonks.data.CloudInvoiceItem
import com.trin.stonks.data.InventoryItem
import com.trin.stonks.data.SavedClient
import com.trin.stonks.data.Transaction
import com.trin.stonks.ui.components.CollapsibleSection
import com.trin.stonks.ui.components.EmptyStateCard
import com.trin.stonks.ui.components.SectionHeader
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.utils.AppPreferences
import com.trin.stonks.utils.CalculationUtils
import com.trin.stonks.utils.PdfUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceMakerScreen(
    inventoryList: List<InventoryItem>,
    viewModel: AccountingViewModel,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    persistUpdateInventory: Boolean = false,
    defaultUpdateInventory: Boolean = false,
    onEditInvoice: (CloudInvoice) -> Unit,
    prefillTransactions: List<Transaction>? = null,
    onPrefillConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences(AppPreferences.PREFS_NAME, Context.MODE_PRIVATE)
    val focusManager = LocalFocusManager.current
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol

    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Create Invoice", "History & Clients")

    var historySearchQuery by remember { mutableStateOf("") }
    var invoiceStatusFilter by remember { mutableStateOf("ALL") }

    var editingClient by remember { mutableStateOf<SavedClient?>(null) }
    var editClientName by remember { mutableStateOf("") }
    var editClientContact by remember { mutableStateOf("") }
    var editClientAddress by remember { mutableStateOf("") }

    var invoiceToDelete by remember { mutableStateOf<CloudInvoice?>(null) }
    var clientToDelete by remember { mutableStateOf<SavedClient?>(null) }

    var senderName by remember { mutableStateOf(prefs.getString("sender_name", "") ?: "") }
    var senderContact by remember { mutableStateOf(prefs.getString("sender_contact", "") ?: "") }
    var clientName by remember { mutableStateOf("") }
    var clientAddress by remember { mutableStateOf("") }
    var clientContact by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var discountInput by remember { mutableStateOf("") }
    var taxInput by remember { mutableStateOf("") }
    var deductInventoryOnSync by remember(persistUpdateInventory, defaultUpdateInventory) {
        mutableStateOf(
            if (persistUpdateInventory) defaultUpdateInventory else true
        )
    }

    var senderExpanded by remember { mutableStateOf(senderName.isBlank()) }
    var clientExpanded by remember { mutableStateOf(true) }
    var clientDropdownExpanded by remember { mutableStateOf(false) }
    var itemsExpanded by remember { mutableStateOf(true) }
    var adjustmentsExpanded by remember { mutableStateOf(false) }
    var notesExpanded by remember { mutableStateOf(false) }

    val cloudInvoices by viewModel.cloudInvoices.collectAsState()
    val savedClients by viewModel.clients.collectAsState()
    val currentWorkspaceId by viewModel.currentWorkspaceId.collectAsState()

    var invoiceNumber by remember { mutableStateOf("INV-0000") }

    LaunchedEffect(currentWorkspaceId) {
        val next = viewModel.peekNextInvoiceNumber()
        invoiceNumber = "INV-${String.format(Locale.US, "%04d", next)}"
    }

    data class InvoiceItem(var name: String, var quantity: String, var unitPrice: String, var expanded: Boolean = false)
    val items = remember { mutableStateListOf(InvoiceItem("", "1", "")) }

    LaunchedEffect(prefillTransactions) {
        if (prefillTransactions != null) {
            selectedTab = 0
            items.clear()
            prefillTransactions.forEach { tx ->
                items.add(InvoiceItem(tx.itemName, tx.quantity.toString(), tx.unitPrice.toString(), false))
            }
            // Avoid double-deducting inventory if the originating transaction already adjusted stock
            if (prefillTransactions.any { it.affectsStock }) {
                deductInventoryOnSync = false
            }
            onPrefillConsumed()
        }
    }

    val parsedItems = items.map {
        Triple(it.name, it.quantity.toIntOrNull() ?: 0, it.unitPrice.toDoubleOrNull() ?: 0.0)
    }
    val discountAmount = discountInput.toDoubleOrNull() ?: 0.0
    val taxPercentage = taxInput.toDoubleOrNull() ?: 0.0
    val totals = CalculationUtils.calculateInvoiceTotals(parsedItems, discountAmount, taxPercentage)

    fun processInvoice(shareMode: Boolean) {
        focusManager.clearFocus()
        val validItems = items.mapNotNull {
            val name = it.name.trim()
            val qty = it.quantity.toIntOrNull()
            val price = it.unitPrice.toDoubleOrNull()
            if (name.isNotBlank() && qty != null && price != null) Triple(name, qty, price) else null
        }
        if (clientName.isBlank() || validItems.isEmpty()) {
            scope.launch { snackbarHostState.showSnackbar("Client name and at least one item are required") }
            return
        }

        scope.launch {
            try {
                prefs.edit().putString("sender_name", senderName).putString("sender_contact", senderContact).apply()
                val now = System.currentTimeMillis()
                val finalInvoiceNumber = if (shareMode) {
                    val next = viewModel.getAndIncrementInvoiceNumber()
                    "INV-${String.format(Locale.US, "%04d", next)}"
                } else {
                    invoiceNumber
                }

                PdfUtils.generateAndShareInvoice(
                    context = context,
                    invoiceNumber = finalInvoiceNumber,
                    senderName = senderName.trim(),
                    senderContact = senderContact.trim(),
                    clientName = clientName.trim(),
                    clientAddress = clientAddress.trim(),
                    clientContact = clientContact.trim(),
                    notes = notes.trim(),
                    items = validItems,
                    discount = discountAmount,
                    taxPercent = taxPercentage,
                    shareMode = shareMode,
                    timestamp = now,
                    currencySymbol = currency,
                    status = "UNPAID"
                )

                if (shareMode) {
                    val cloudItems = validItems.map { CloudInvoiceItem(it.first, it.second, it.third) }
                    val newInvoice = CloudInvoice(
                        invoiceNumber = finalInvoiceNumber,
                        timestamp = now,
                        senderName = senderName.trim(),
                        senderContact = senderContact.trim(),
                        clientName = clientName.trim(),
                        clientAddress = clientAddress.trim(),
                        clientContact = clientContact.trim(),
                        notes = notes.trim(),
                        discount = discountAmount,
                        taxPercent = taxPercentage,
                        totalDue = totals.totalDue,
                        items = cloudItems,
                        status = "UNPAID"
                    )
                    viewModel.saveCloudInvoice(newInvoice)

                    if (deductInventoryOnSync) {
                        validItems.forEach { (soldName, soldQty, _) ->
                            inventoryList.find { it.name.equals(soldName, ignoreCase = true) }
                                ?.let { viewModel.deductStock(it.id, soldQty) }
                        }
                    }

                    val peekNext = viewModel.peekNextInvoiceNumber()
                    invoiceNumber = "INV-${String.format(Locale.US, "%04d", peekNext)}"

                    snackbarHostState.showSnackbar(
                        if (deductInventoryOnSync) "Invoice synced to cloud & stock updated"
                        else "Invoice synced to cloud"
                    )

                    delay(500)
                    clientName = ""
                    clientAddress = ""
                    clientContact = ""
                    notes = ""
                    discountInput = ""
                    taxInput = ""
                    items.clear()
                    items.add(InvoiceItem("", "1", ""))
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar("Error: ${e.localizedMessage}")
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    title,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        },
        bottomBar = {
            if (selectedTab == 0) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Total Due",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (totals.discount > 0.0 || totals.taxAmount > 0.0) {
                                        Text(
                                            text = "Subtotal ${CalculationUtils.formatCurrency(totals.subtotal, currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = CalculationUtils.formatCurrency(totals.totalDue, currency),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { processInvoice(shareMode = false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Visibility, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Preview")
                                }
                                Button(
                                    onClick = { processInvoice(shareMode = true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync & Share")
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    CollapsibleSection(
                        title = "Your Details (Sender)",
                        expanded = senderExpanded,
                        onToggle = { senderExpanded = !senderExpanded },
                        subtitle = senderName.ifBlank { "Saved automatically for future invoices" }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = senderName,
                                onValueChange = { senderName = it },
                                label = { Text("Business / Sender Name") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = senderContact,
                                onValueChange = { senderContact = it },
                                label = { Text("Phone or Email") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                item {
                    CollapsibleSection(
                        title = "Bill To (Client)",
                        expanded = clientExpanded,
                        onToggle = { clientExpanded = !clientExpanded },
                        subtitle = "Invoice #$invoiceNumber"
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = clientDropdownExpanded && savedClients.isNotEmpty(),
                            onExpandedChange = { clientDropdownExpanded = it },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = clientName,
                                onValueChange = {
                                    clientName = it
                                    clientDropdownExpanded = true
                                },
                                label = { Text("Client / Company Name *") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryEditable),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                trailingIcon = {
                                    if (savedClients.isNotEmpty()) {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = clientDropdownExpanded)
                                    }
                                }
                            )
                            ExposedDropdownMenu(
                                expanded = clientDropdownExpanded && savedClients.isNotEmpty(),
                                onDismissRequest = { clientDropdownExpanded = false }
                            ) {
                                savedClients
                                    .filter { it.name.contains(clientName, ignoreCase = true) }
                                    .forEach { c ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(c.name, fontWeight = FontWeight.SemiBold)
                                                    if (c.contact.isNotBlank()) {
                                                        Text(
                                                            c.contact,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                clientName = c.name
                                                clientContact = c.contact
                                                clientAddress = c.address
                                                clientDropdownExpanded = false
                                            }
                                        )
                                    }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = clientContact,
                            onValueChange = { clientContact = it },
                            label = { Text("Contact Info") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = clientAddress,
                            onValueChange = { clientAddress = it },
                            label = { Text("Address (Optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            TextButton(
                                onClick = {
                                    if (clientName.isNotBlank()) {
                                        scope.launch {
                                            viewModel.saveClient(
                                                SavedClient(
                                                    UUID.randomUUID().toString(),
                                                    clientName.trim(),
                                                    clientContact.trim(),
                                                    clientAddress.trim()
                                                )
                                            )
                                            snackbarHostState.showSnackbar("Client saved to cloud")
                                        }
                                    }
                                },
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save to Clients")
                            }
                        }
                    }
                }

                item {
                    CollapsibleSection(
                        title = "Line Items",
                        expanded = itemsExpanded,
                        onToggle = { itemsExpanded = !itemsExpanded },
                        subtitle = "${items.size} ${if (items.size == 1) "item" else "items"}"
                    ) {
                        items.forEachIndexed { index, item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Item Name FIRST (consistent with Transactions)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    var expanded by remember(item.expanded) { mutableStateOf(item.expanded) }
                                    ExposedDropdownMenuBox(
                                        expanded = expanded && inventoryList.isNotEmpty(),
                                        onExpandedChange = { expanded = it },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        OutlinedTextField(
                                            value = item.name,
                                            onValueChange = { input ->
                                                items[index] = item.copy(name = input, expanded = input.isNotBlank())
                                                expanded = input.isNotBlank()
                                            },
                                            label = { Text("Item Name", fontSize = 13.sp) },
                                            placeholder = { Text("Type or pick from stock") },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .menuAnchor(MenuAnchorType.PrimaryEditable),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            trailingIcon = {
                                                if (inventoryList.isNotEmpty()) {
                                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                                                }
                                            }
                                        )
                                        ExposedDropdownMenu(
                                            expanded = expanded && inventoryList.isNotEmpty(),
                                            onDismissRequest = { expanded = false }
                                        ) {
                                            inventoryList
                                                .filter { it.name.contains(item.name, ignoreCase = true) && it.name != item.name }
                                                .take(5)
                                                .forEach { stockItem ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Column {
                                                                Text(stockItem.name, fontWeight = FontWeight.Medium)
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
                                                            expanded = false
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
                                            Icon(Icons.Default.RemoveCircleOutline, null, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = item.quantity,
                                        onValueChange = { items[index] = item.copy(quantity = it) },
                                        label = { Text("Qty", fontSize = 13.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(0.38f),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    OutlinedTextField(
                                        value = item.unitPrice,
                                        onValueChange = { items[index] = item.copy(unitPrice = it) },
                                        label = { Text("Unit Price ($currency)", fontSize = 13.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(0.62f),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }

                                Text(
                                    text = "Line Total: ${CalculationUtils.formatCurrency((item.quantity.toIntOrNull() ?: 0) * (item.unitPrice.toDoubleOrNull() ?: 0.0), currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { items.add(InvoiceItem("", "1", "")) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Another Item")
                        }
                    }
                }

                item {
                    CollapsibleSection(
                        title = "Discount & Tax",
                        expanded = adjustmentsExpanded,
                        onToggle = { adjustmentsExpanded = !adjustmentsExpanded },
                        subtitle = "Optional"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = discountInput,
                                onValueChange = { discountInput = it },
                                label = { Text("Discount ($currency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = taxInput,
                                onValueChange = { taxInput = it },
                                label = { Text("Tax (%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                item {
                    StonksCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Deduct Stock on Sync",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (deductInventoryOnSync) {
                                        "Deducts invoiced items from inventory when synced"
                                    } else {
                                        "Leaves inventory stock levels unchanged"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = deductInventoryOnSync,
                                onCheckedChange = { deductInventoryOnSync = it }
                            )
                        }
                    }
                }

                item {
                    CollapsibleSection(
                        title = "Notes",
                        expanded = notesExpanded,
                        onToggle = { notesExpanded = !notesExpanded },
                        subtitle = "Payment instructions or thank-you message"
                    ) {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Optional Notes") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        } else {
            val filteredInvoices = remember(cloudInvoices, historySearchQuery, invoiceStatusFilter) {
                cloudInvoices.filter { inv ->
                    val statusMatches = when (invoiceStatusFilter) {
                        "PAID" -> inv.status.equals("PAID", ignoreCase = true)
                        "UNPAID" -> !inv.status.equals("PAID", ignoreCase = true)
                        else -> true
                    }
                    val queryMatches = historySearchQuery.isBlank() ||
                        inv.invoiceNumber.contains(historySearchQuery, ignoreCase = true) ||
                        inv.clientName.contains(historySearchQuery, ignoreCase = true)
                    statusMatches && queryMatches
                }
            }
            val filteredClients = remember(savedClients, historySearchQuery) {
                if (historySearchQuery.isBlank()) savedClients
                else savedClients.filter {
                    it.name.contains(historySearchQuery, ignoreCase = true) ||
                        it.contact.contains(historySearchQuery, ignoreCase = true)
                }
            }
            val unpaidTotal = remember(cloudInvoices) {
                cloudInvoices.filter { !it.status.equals("PAID", ignoreCase = true) }.sumOf { it.totalDue }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = historySearchQuery,
                        onValueChange = { historySearchQuery = it },
                        placeholder = { Text("Search invoices or clients...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (historySearchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { historySearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                item {
                    SectionHeader(
                        title = "Cloud Invoices",
                        subtitle = if (unpaidTotal > 0.0) {
                            "Unpaid balance: ${CalculationUtils.formatCurrency(unpaidTotal, currency)}"
                        } else {
                            "Tap an invoice to open PDF, or tap status to mark Paid"
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val paidCount = cloudInvoices.count { it.status.equals("PAID", ignoreCase = true) }
                        val unpaidCount = cloudInvoices.size - paidCount
                        listOf(
                            "ALL" to "All (${cloudInvoices.size})",
                            "UNPAID" to "Unpaid ($unpaidCount)",
                            "PAID" to "Paid ($paidCount)"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = invoiceStatusFilter == key,
                                onClick = { invoiceStatusFilter = key },
                                label = { Text(label) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }

                if (filteredInvoices.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Description,
                            title = if (cloudInvoices.isEmpty()) "No synced invoices yet" else "No matching invoices",
                            description = if (cloudInvoices.isEmpty()) {
                                "Create an invoice and tap Sync & Share to save it in the cloud and generate a PDF."
                            } else {
                                "Try adjusting your search or status filter."
                            }
                        )
                    }
                }

                items(filteredInvoices.size, key = { "inv_${filteredInvoices[it].invoiceNumber}" }) { index ->
                    val inv = filteredInvoices[index]
                    val isPaid = inv.status.equals("PAID", ignoreCase = true)
                    StonksCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            try {
                                PdfUtils.generateAndShareInvoice(
                                    context = context,
                                    invoiceNumber = inv.invoiceNumber,
                                    senderName = inv.senderName,
                                    senderContact = inv.senderContact,
                                    clientName = inv.clientName,
                                    clientAddress = inv.clientAddress,
                                    clientContact = inv.clientContact,
                                    notes = inv.notes,
                                    items = inv.items.map { Triple(it.name, it.quantity, it.price) },
                                    discount = inv.discount,
                                    taxPercent = inv.taxPercent,
                                    shareMode = false,
                                    timestamp = inv.timestamp,
                                    currencySymbol = currency,
                                    status = inv.status
                                )
                            } catch (e: Exception) {
                                scope.launch { snackbarHostState.showSnackbar("Could not generate PDF.") }
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(14.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isPaid) semanticColors.profitContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (isPaid) Icons.Default.CheckCircle else Icons.Default.Description,
                                    contentDescription = null,
                                    tint = if (isPaid) semanticColors.profit else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = inv.invoiceNumber,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Surface(
                                        onClick = {
                                            val nextStatus = if (isPaid) "UNPAID" else "PAID"
                                            viewModel.updateCloudInvoiceStatus(inv.invoiceNumber, nextStatus)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "${inv.invoiceNumber} marked as ${nextStatus.lowercase().replaceFirstChar { it.uppercase() }}"
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = if (isPaid) semanticColors.profitContainer else semanticColors.warningContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isPaid) semanticColors.profit.copy(alpha = 0.35f) else semanticColors.warning.copy(alpha = 0.35f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isPaid) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                                contentDescription = null,
                                                tint = if (isPaid) semanticColors.profit else semanticColors.warning,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = if (isPaid) "Paid" else "Unpaid",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isPaid) semanticColors.profit else semanticColors.warning
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = inv.clientName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(inv.timestamp))} • ${CalculationUtils.formatCurrency(inv.totalDue, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        clientName = inv.clientName
                                        clientContact = inv.clientContact
                                        clientAddress = inv.clientAddress
                                        notes = inv.notes
                                        discountInput = if (inv.discount > 0.0) CalculationUtils.formatCalculatorNumber(inv.discount) else ""
                                        taxInput = if (inv.taxPercent > 0.0) CalculationUtils.formatCalculatorNumber(inv.taxPercent) else ""
                                        items.clear()
                                        inv.items.forEach { ci ->
                                            items.add(InvoiceItem(ci.name, ci.quantity.toString(), CalculationUtils.formatCalculatorNumber(ci.price), false))
                                        }
                                        if (items.isEmpty()) items.add(InvoiceItem("", "1", ""))
                                        selectedTab = 0
                                        scope.launch { snackbarHostState.showSnackbar("Copied ${inv.invoiceNumber} into new draft") }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "Duplicate Invoice",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onEditInvoice(inv) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Edit Invoice",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { invoiceToDelete = inv },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete Invoice",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionHeader(
                        title = "Saved Clients",
                        subtitle = "Quick-fill client details when creating invoices"
                    )
                }

                if (filteredClients.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.People,
                            title = if (savedClients.isEmpty()) "No saved clients yet" else "No matching clients",
                            description = if (savedClients.isEmpty()) {
                                "Tap Save to Clients while creating an invoice to reuse client details later."
                            } else {
                                "Try a different search query."
                            }
                        )
                    }
                }

                items(filteredClients.size, key = { "client_${filteredClients[it].id}" }) { index ->
                    val client = filteredClients[index]
                    StonksCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .padding(14.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = client.name.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = client.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (client.contact.isNotBlank()) {
                                    Text(
                                        text = client.contact,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = {
                                editingClient = client
                                editClientName = client.name
                                editClientContact = client.contact
                                editClientAddress = client.address
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Client", modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { clientToDelete = client }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete Client",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (invoiceToDelete != null) {
        AlertDialog(
            onDismissRequest = { invoiceToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete Invoice", fontWeight = FontWeight.Bold) },
            text = { Text("Delete invoice '${invoiceToDelete?.invoiceNumber}' for ${invoiceToDelete?.clientName}? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCloudInvoice(invoiceToDelete!!.invoiceNumber)
                        invoiceToDelete = null
                        scope.launch { snackbarHostState.showSnackbar("Invoice deleted") }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { invoiceToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (clientToDelete != null) {
        AlertDialog(
            onDismissRequest = { clientToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete Client", fontWeight = FontWeight.Bold) },
            text = { Text("Delete client '${clientToDelete?.name}'? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        val id = clientToDelete!!.id
                        clientToDelete = null
                        scope.launch {
                            viewModel.deleteClient(id)
                            snackbarHostState.showSnackbar("Client deleted")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { clientToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (editingClient != null) {
        AlertDialog(
            onDismissRequest = { editingClient = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Edit Client", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editClientName,
                        onValueChange = { editClientName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editClientContact,
                        onValueChange = { editClientContact = it },
                        label = { Text("Contact") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editClientAddress,
                        onValueChange = { editClientAddress = it },
                        label = { Text("Address") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = editClientName.isNotBlank(),
                    onClick = {
                        if (editClientName.isNotBlank() && editingClient != null) {
                            val updatedClient = editingClient!!.copy(
                                name = editClientName.trim(),
                                contact = editClientContact.trim(),
                                address = editClientAddress.trim()
                            )
                            scope.launch {
                                viewModel.saveClient(updatedClient)
                                editingClient = null
                                snackbarHostState.showSnackbar("Client updated")
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingClient = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditInvoiceScreen(
    invoice: CloudInvoice,
    inventoryList: List<InventoryItem>,
    onSave: (CloudInvoice) -> Unit,
    onCancel: () -> Unit
) {
    val currency = StonksThemeTokens.currencySymbol
    var senderName by remember { mutableStateOf(invoice.senderName) }
    var senderContact by remember { mutableStateOf(invoice.senderContact) }
    var clientName by remember { mutableStateOf(invoice.clientName) }
    var clientContact by remember { mutableStateOf(invoice.clientContact) }
    var clientAddress by remember { mutableStateOf(invoice.clientAddress) }
    var notes by remember { mutableStateOf(invoice.notes) }
    var discount by remember { mutableStateOf(if (invoice.discount > 0.0) CalculationUtils.formatCalculatorNumber(invoice.discount) else "") }
    var taxPercent by remember { mutableStateOf(if (invoice.taxPercent > 0.0) CalculationUtils.formatCalculatorNumber(invoice.taxPercent) else "") }

    data class EditItem(val name: String, val quantity: String, val price: String)

    val editItems = remember {
        mutableStateListOf<EditItem>().apply {
            addAll(invoice.items.map { EditItem(it.name, it.quantity.toString(), CalculationUtils.formatCalculatorNumber(it.price)) })
        }
    }

    val totals = CalculationUtils.calculateInvoiceTotals(
        items = editItems.map { Triple(it.name, it.quantity.toIntOrNull() ?: 0, it.price.toDoubleOrNull() ?: 0.0) },
        discount = discount.toDoubleOrNull() ?: 0.0,
        taxPercent = taxPercent.toDoubleOrNull() ?: 0.0
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            "Edit ${invoice.invoiceNumber}",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Total Due", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                CalculationUtils.formatCurrency(totals.totalDue, currency),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = {
                                val updatedItems = editItems.mapNotNull {
                                    val trimmed = it.name.trim()
                                    val qty = it.quantity.toIntOrNull() ?: 0
                                    val price = it.price.toDoubleOrNull() ?: 0.0
                                    if (trimmed.isBlank() || qty < 1) null else CloudInvoiceItem(trimmed, qty, price)
                                }
                                val updatedInvoice = invoice.copy(
                                    senderName = senderName.trim(),
                                    senderContact = senderContact.trim(),
                                    clientName = clientName.trim(),
                                    clientContact = clientContact.trim(),
                                    clientAddress = clientAddress.trim(),
                                    notes = notes.trim(),
                                    discount = totals.discount,
                                    taxPercent = taxPercent.toDoubleOrNull() ?: 0.0,
                                    items = updatedItems,
                                    totalDue = totals.totalDue
                                )
                                onSave(updatedInvoice)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Changes")
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StonksCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Sender Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = senderName,
                            onValueChange = { senderName = it },
                            label = { Text("Business Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = senderContact,
                            onValueChange = { senderContact = it },
                            label = { Text("Phone / Email") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                StonksCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Client Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = clientName,
                            onValueChange = { clientName = it },
                            label = { Text("Client Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = clientContact,
                            onValueChange = { clientContact = it },
                            label = { Text("Contact") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = clientAddress,
                            onValueChange = { clientAddress = it },
                            label = { Text("Address") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                StonksCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Line Items", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val itemCount = editItems.size
                        for (index in 0 until itemCount) {
                            val editItem = editItems[index]
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = editItem.name,
                                        onValueChange = { newName -> editItems[index] = editItem.copy(name = newName) },
                                        label = { Text("Item") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (editItems.size > 1) {
                                        IconButton(onClick = { editItems.removeAt(index) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = editItem.quantity,
                                        onValueChange = { newQty ->
                                            editItems[index] = editItem.copy(quantity = newQty.filter { ch -> ch.isDigit() })
                                        },
                                        label = { Text("Qty") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(0.4f)
                                    )
                                    OutlinedTextField(
                                        value = editItem.price,
                                        onValueChange = { newPrice ->
                                            editItems[index] = editItem.copy(price = newPrice)
                                        },
                                        label = { Text("Price ($currency)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(0.6f)
                                    )
                                }
                            }
                            if (index < itemCount - 1) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { editItems.add(EditItem("", "1", "")) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Item")
                        }
                    }
                }
            }

            item {
                StonksCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Adjustments & Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = discount,
                                onValueChange = { discount = it },
                                label = { Text("Discount ($currency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = taxPercent,
                                onValueChange = { taxPercent = it },
                                label = { Text("Tax (%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
