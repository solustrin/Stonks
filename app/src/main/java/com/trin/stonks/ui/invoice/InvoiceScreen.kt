package com.trin.stonks.ui.invoice

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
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
    onPrefillConsumed: () -> Unit = {},
    openUnpaidHistoryNonce: Int = 0
) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences.getEncryptedPrefs(context) }
    val focusManager = LocalFocusManager.current
    val semanticColors = StonksThemeTokens.colors
    val currency = StonksThemeTokens.currencySymbol
    val accentHex = StonksThemeTokens.accentTheme.pdfAccentHex

    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Create Invoice", "History & Clients")

    var historySearchQuery by remember { mutableStateOf("") }
    var invoiceStatusFilter by remember { mutableStateOf("ALL") }

    LaunchedEffect(openUnpaidHistoryNonce) {
        if (openUnpaidHistoryNonce > 0) {
            selectedTab = 1
            invoiceStatusFilter = "UNPAID"
        }
    }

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
    var recordInLedgerAsPending by remember { mutableStateOf(true) }
    var deductInventoryOnSync by remember(persistUpdateInventory, defaultUpdateInventory) {
        mutableStateOf(
            if (persistUpdateInventory) defaultUpdateInventory else false
        )
    }

    var showSenderDialog by remember { mutableStateOf(false) }
    var clientDropdownExpanded by remember { mutableStateOf(false) }
    var showClientExtraFields by remember { mutableStateOf(false) }
    var activeExtraPanel by remember { mutableStateOf<String?>(null) } // "ADJUST", "NOTES", "LEDGER"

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
            // Already came from an existing Ledger transaction — skip creating duplicate Pending entries
            recordInLedgerAsPending = false
            deductInventoryOnSync = false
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
                    status = "UNPAID",
                    accentColorHex = accentHex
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

                    if (recordInLedgerAsPending) {
                        val creator = AppPreferences.getLastProfile(prefs) ?: "Owner"
                        val payment = AppPreferences.getLastPaymentType(prefs) ?: "Invoice"
                        viewModel.recordPendingInvoiceSale(
                            invoice = newInvoice,
                            createdBy = creator,
                            paymentType = payment,
                            deductStock = deductInventoryOnSync
                        )
                    }

                    val peekNext = viewModel.peekNextInvoiceNumber()
                    invoiceNumber = "INV-${String.format(Locale.US, "%04d", peekNext)}"

                    snackbarHostState.showSnackbar(
                        if (recordInLedgerAsPending) "Invoice saved • Recorded as Pending in Ledger"
                        else "Invoice saved & PDF ready"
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
                                    text = CalculationUtils.formatCompactCurrency(totals.totalDue, currency),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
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
                                    Text("Preview", maxLines = 1, softWrap = false)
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
                                    Text("Save & Share", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        if (selectedTab == 0) {
            val todayLabel = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date()) }
            val validItemCount = items.count { it.name.isNotBlank() }

            fun addOrIncrementStockItem(stockItem: InventoryItem) {
                val existingIdx = items.indexOfFirst { it.name.equals(stockItem.name, ignoreCase = true) }
                if (existingIdx >= 0) {
                    val cur = items[existingIdx]
                    val nextQty = ((cur.quantity.toIntOrNull() ?: 1) + 1).toString()
                    items[existingIdx] = cur.copy(quantity = nextQty)
                } else {
                    val emptyIdx = items.indexOfFirst { it.name.isBlank() && it.unitPrice.isBlank() }
                    val formattedPrice = CalculationUtils.formatCalculatorNumber(stockItem.defaultPrice)
                    if (emptyIdx >= 0) {
                        items[emptyIdx] = InvoiceItem(stockItem.name, "1", formattedPrice, false)
                    } else {
                        items.add(InvoiceItem(stockItem.name, "1", formattedPrice, false))
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Sleek Invoice Meta Strip (#INV-0043 + Date + From Business Pill)
                item(key = "invoice_meta_strip") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = invoiceNumber,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = todayLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            onClick = { showSenderDialog = true },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.widthIn(max = 175.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = "Business Details",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = senderName.ifBlank { "Set Sender" },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 2. Client Card (1-tap saved client chips + clean name input)
                item(key = "invoice_client_card") {
                    StonksCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "Bill To",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(
                                        onClick = { showClientExtraFields = !showClientExtraFields },
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    ) {
                                        Text(
                                            text = if (showClientExtraFields || clientContact.isNotBlank() || clientAddress.isNotBlank()) "Hide Details" else "+ Details",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                    if (clientName.isNotBlank() && savedClients.none { it.name.equals(clientName.trim(), ignoreCase = true) }) {
                                        Surface(
                                            onClick = {
                                                scope.launch {
                                                    viewModel.saveClient(
                                                        SavedClient(
                                                            UUID.randomUUID().toString(),
                                                            clientName.trim(),
                                                            clientContact.trim(),
                                                            clientAddress.trim()
                                                        )
                                                    )
                                                    snackbarHostState.showSnackbar("Client saved")
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(Icons.Default.Save, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                                                Text(
                                                    text = "Save",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (savedClients.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    savedClients.take(8).forEach { c ->
                                        val isPicked = clientName.equals(c.name, ignoreCase = true)
                                        FilterChip(
                                            selected = isPicked,
                                            onClick = {
                                                clientName = c.name
                                                clientContact = c.contact
                                                clientAddress = c.address
                                            },
                                            label = { Text(c.name, maxLines = 1, softWrap = false) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = clientDropdownExpanded && savedClients.isNotEmpty(),
                                onExpandedChange = { clientDropdownExpanded = it },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = clientName,
                                    onValueChange = {
                                        clientName = it
                                        clientDropdownExpanded = it.isNotBlank()
                                    },
                                    placeholder = { Text("Client or company name *") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryEditable),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    trailingIcon = if (clientName.isNotEmpty()) {
                                        {
                                            IconButton(onClick = {
                                                clientName = ""
                                                clientContact = ""
                                                clientAddress = ""
                                            }) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    } else null
                                )
                                val matchedClients = savedClients.filter { it.name.contains(clientName, ignoreCase = true) }
                                ExposedDropdownMenu(
                                    expanded = clientDropdownExpanded && matchedClients.isNotEmpty(),
                                    onDismissRequest = { clientDropdownExpanded = false }
                                ) {
                                    matchedClients.forEach { c ->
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

                            AnimatedVisibility(visible = showClientExtraFields || clientContact.isNotBlank() || clientAddress.isNotBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = clientContact,
                                        onValueChange = { clientContact = it },
                                        placeholder = { Text("Phone or email (optional)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    OutlinedTextField(
                                        value = clientAddress,
                                        onValueChange = { clientAddress = it },
                                        placeholder = { Text("Billing address (optional)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Items Card (renamed from "Line Items" -> "Items" + Quick-Add Stock Chips + -/+ Qty Stepper)
                item(key = "invoice_items_card") {
                    StonksCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ShoppingBag,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "Items",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = "${items.size} ${if (items.size == 1) "item" else "items"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            // Quick-Add from Stock strip
                            if (inventoryList.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    inventoryList.take(10).forEach { stockItem ->
                                        Surface(
                                            onClick = { addOrIncrementStockItem(stockItem) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Add,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "${stockItem.name} • ${CalculationUtils.formatCompactCurrency(stockItem.defaultPrice, currency)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Individual Item Tiles
                            items.forEachIndexed { index, item ->
                                val qtyInt = (item.quantity.toIntOrNull() ?: 0).coerceAtLeast(0)
                                val priceDouble = item.unitPrice.toDoubleOrNull() ?: 0.0
                                val itemSubtotal = qtyInt * priceDouble

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                                    placeholder = {
                                                        Text(
                                                            "Item name or pick from stock",
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .menuAnchor(MenuAnchorType.PrimaryEditable),
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(10.dp),
                                                    trailingIcon = {
                                                        if (inventoryList.isNotEmpty()) {
                                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                                                        }
                                                    }
                                                )
                                                val stockMatches = inventoryList
                                                    .filter { it.name.contains(item.name, ignoreCase = true) && !it.name.equals(item.name, ignoreCase = true) }
                                                    .take(5)
                                                ExposedDropdownMenu(
                                                    expanded = expanded && stockMatches.isNotEmpty(),
                                                    onDismissRequest = { expanded = false }
                                                ) {
                                                    stockMatches.forEach { stockItem ->
                                                        DropdownMenuItem(
                                                            text = {
                                                                Column {
                                                                    Text(stockItem.name, fontWeight = FontWeight.Medium)
                                                                    Text(
                                                                        "${CalculationUtils.formatCompactCurrency(stockItem.defaultPrice, currency)} • ${stockItem.currentStock} left",
                                                                        fontSize = 12.sp,
                                                                        color = MaterialTheme.colorScheme.primary
                                                                    )
                                                                }
                                                            },
                                                            onClick = {
                                                                items[index] = item.copy(
                                                                    name = stockItem.name,
                                                                    unitPrice = CalculationUtils.formatCalculatorNumber(stockItem.defaultPrice),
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
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Remove Item",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Compact - [Qty] + stepper
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                                                ) {
                                                    IconButton(
                                                        onClick = {
                                                            val next = (qtyInt - 1).coerceAtLeast(1)
                                                            items[index] = item.copy(quantity = next.toString())
                                                        },
                                                        modifier = Modifier.size(34.dp)
                                                    ) {
                                                        Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(16.dp))
                                                    }
                                                    Text(
                                                        text = qtyInt.coerceAtLeast(1).toString(),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.widthIn(min = 24.dp),
                                                        textAlign = TextAlign.Center
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            val next = (qtyInt + 1).coerceAtLeast(1)
                                                            items[index] = item.copy(quantity = next.toString())
                                                        },
                                                        modifier = Modifier.size(34.dp)
                                                    ) {
                                                        Icon(Icons.Default.Add, contentDescription = "Increase quantity", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = item.unitPrice,
                                                onValueChange = { raw ->
                                                    if (raw.all { it.isDigit() || it == '.' }) {
                                                        items[index] = item.copy(unitPrice = raw)
                                                    }
                                                },
                                                label = { Text("Price ($currency)", fontSize = 12.sp, maxLines = 1) },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(1f),
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp)
                                            )

                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "Total",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = CalculationUtils.formatCompactCurrency(itemSubtotal, currency),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            FilledTonalButton(
                                onClick = { items.add(InvoiceItem("", "1", "")) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Item", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // 4. Optional Extras Pill Strip (Discount/Tax, Notes, Ledger) — opens cleanly inline when tapped!
                item(key = "invoice_extras_bar") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val hasAdjust = discountAmount > 0.0 || taxPercentage > 0.0
                            val adjustLabel = when {
                                discountAmount > 0.0 && taxPercentage > 0.0 -> "Disc & ${CalculationUtils.formatCalculatorNumber(taxPercentage)}% Tax"
                                taxPercentage > 0.0 -> "Tax ${CalculationUtils.formatCalculatorNumber(taxPercentage)}%"
                                discountAmount > 0.0 -> "Disc ${CalculationUtils.formatCompactCurrency(discountAmount, currency)}"
                                else -> "Discount / Tax"
                            }
                            FilterChip(
                                selected = activeExtraPanel == "ADJUST" || hasAdjust,
                                onClick = { activeExtraPanel = if (activeExtraPanel == "ADJUST") null else "ADJUST" },
                                label = { Text(adjustLabel, maxLines = 1, softWrap = false) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )

                            val ledgerLabel = when {
                                !recordInLedgerAsPending -> "PDF Only"
                                deductInventoryOnSync -> "Ledger: Pending + Stock"
                                else -> "Ledger: Pending"
                            }
                            FilterChip(
                                selected = activeExtraPanel == "LEDGER" || recordInLedgerAsPending,
                                onClick = { activeExtraPanel = if (activeExtraPanel == "LEDGER") null else "LEDGER" },
                                leadingIcon = {
                                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(ledgerLabel, maxLines = 1, softWrap = false) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )

                            FilterChip(
                                selected = activeExtraPanel == "NOTES" || notes.isNotBlank(),
                                onClick = { activeExtraPanel = if (activeExtraPanel == "NOTES") null else "NOTES" },
                                leadingIcon = if (notes.isNotBlank()) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                } else null,
                                label = { Text("Notes", maxLines = 1, softWrap = false) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }

                        AnimatedVisibility(visible = activeExtraPanel == "ADJUST") {
                            StonksCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Discount & Tax", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf("0", "6", "8", "10").forEach { pct ->
                                                val sel = (taxInput.ifBlank { "0" }) == pct
                                                Surface(
                                                    onClick = { taxInput = if (pct == "0") "" else pct },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                                ) {
                                                    Text(
                                                        text = if (pct == "0") "0%" else "$pct%",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = discountInput,
                                            onValueChange = { raw -> if (raw.all { it.isDigit() || it == '.' }) discountInput = raw },
                                            label = { Text("Discount ($currency)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        OutlinedTextField(
                                            value = taxInput,
                                            onValueChange = { raw -> if (raw.all { it.isDigit() || it == '.' }) taxInput = raw },
                                            label = { Text("Tax (%)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = activeExtraPanel == "LEDGER") {
                            StonksCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Record in Ledger as Pending", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = if (recordInLedgerAsPending) "Profit & tax count once marked Paid" else "PDF only (no Ledger entry)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = recordInLedgerAsPending,
                                            onCheckedChange = { recordInLedgerAsPending = it }
                                        )
                                    }
                                    if (recordInLedgerAsPending) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Reserve Stock Now", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                                                Text(
                                                    text = if (deductInventoryOnSync) "Deducts invoiced quantities now" else "Leave stock unchanged",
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
                            }
                        }

                        AnimatedVisibility(visible = activeExtraPanel == "NOTES") {
                            StonksCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Invoice Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(
                                        value = notes,
                                        onValueChange = { notes = it },
                                        placeholder = { Text("Payment instructions or thank-you note") },
                                        modifier = Modifier.fillMaxWidth(),
                                        minLines = 2,
                                        maxLines = 4,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Clean Sender Details Dialog (opened from "From: Business" pill at top)
            if (showSenderDialog) {
                AlertDialog(
                    onDismissRequest = { showSenderDialog = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    title = { Text("Your Business Details", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Shown on your PDF invoices and saved automatically for next time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = senderName,
                                onValueChange = { senderName = it },
                                label = { Text("Business / Sender Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = senderContact,
                                onValueChange = { senderContact = it },
                                label = { Text("Phone or Email") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                prefs.edit()
                                    .putString("sender_name", senderName.trim())
                                    .putString("sender_contact", senderContact.trim())
                                    .apply()
                                showSenderDialog = false
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Done")
                        }
                    }
                )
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
                        placeholder = {
                            Text(
                                "Search invoices or clients...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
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
                        title = "Saved Invoices",
                        subtitle = if (unpaidTotal > 0.0) {
                            "Unpaid balance: ${CalculationUtils.formatCompactCurrency(unpaidTotal, currency)}"
                        } else {
                            "Tap an invoice for PDF, or tap status to toggle Paid"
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
                                    status = inv.status,
                                    accentColorHex = accentHex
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
                                    text = "${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(inv.timestamp))} • ${CalculationUtils.formatCompactCurrency(inv.totalDue, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                        Text("Items", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
