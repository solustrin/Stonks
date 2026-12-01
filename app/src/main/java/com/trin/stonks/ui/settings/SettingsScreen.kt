package com.trin.stonks.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.Workspace
import com.trin.stonks.ui.components.SectionHeader
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.utils.AppPreferences
import com.trin.stonks.utils.ConfigManager
import com.trin.stonks.utils.CsvExportUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: AccountingViewModel,
    profiles: List<String>,
    paymentTypes: List<String>,
    workspaces: List<Workspace>,
    currentWorkspaceName: String,
    projectId: String = "",
    isDarkTheme: Boolean,
    onThemeToggle: (Boolean) -> Unit,
    rememberWorkspace: Boolean,
    onRememberWorkspaceToggle: (Boolean) -> Unit,
    currencySymbol: String,
    onCurrencySymbolChange: (String) -> Unit,
    lowStockThreshold: Int,
    onLowStockThresholdChange: (Int) -> Unit,
    persistUpdateInventory: Boolean,
    onPersistUpdateInventoryToggle: (Boolean) -> Unit,
    defaultUpdateInventory: Boolean,
    onDefaultUpdateInventoryToggle: (Boolean) -> Unit,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope
) {
    val context = LocalContext.current
    val semanticColors = StonksThemeTokens.colors
    val transactions by viewModel.allTransactions.collectAsState()
    val inventoryStats by viewModel.inventoryStats.collectAsState()

    var newProfileName by remember { mutableStateOf("") }
    var newPaymentTypeName by remember { mutableStateOf("") }

    var profileToDelete by remember { mutableStateOf<String?>(null) }
    var paymentTypeToDelete by remember { mutableStateOf<String?>(null) }
    var showDisconnectDialog by remember { mutableStateOf(false) }

    var imgbbConfigured by remember { mutableStateOf(viewModel.hasImgbbKey()) }
    var showImgbbDialog by remember { mutableStateOf(false) }
    var imgbbInput by remember { mutableStateOf(ConfigManager.getImgbbKey(context) ?: "") }

    var showCurrencyDialog by remember { mutableStateOf(false) }
    var currencyInput by remember { mutableStateOf(currencySymbol) }

    var showThresholdDialog by remember { mutableStateOf(false) }
    var thresholdInput by remember { mutableStateOf(lowStockThreshold.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Appearance & Workspace Preferences
        item {
            SectionHeader(
                title = "Appearance & Workspace",
                subtitle = "Customize theme, currency, and startup behavior"
            )
            Spacer(modifier = Modifier.height(10.dp))
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Default.DarkMode,
                    title = "Dark Mode",
                    subtitle = if (isDarkTheme) "Using dark appearance" else "Using light appearance",
                    trailing = {
                        Switch(checked = isDarkTheme, onCheckedChange = onThemeToggle)
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                SettingsRow(
                    icon = Icons.Default.AttachMoney,
                    title = "Currency Symbol",
                    subtitle = "Displayed across charts, transactions, and PDF invoices",
                    trailing = {
                        FilledTonalButton(
                            onClick = {
                                currencyInput = currencySymbol
                                showCurrencyDialog = true
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(currencySymbol, fontWeight = FontWeight.Bold)
                        }
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                SettingsRow(
                    icon = Icons.Default.History,
                    title = "Remember last workspace",
                    subtitle = "Automatically open $currentWorkspaceName on launch",
                    trailing = {
                        Switch(
                            checked = rememberWorkspace,
                            onCheckedChange = onRememberWorkspaceToggle
                        )
                    }
                )
            }
        }

        // Transaction & Stock Defaults
        item {
            SectionHeader(
                title = "Transaction & Stock Defaults",
                subtitle = "Control stock sync persistence and alert thresholds"
            )
            Spacer(modifier = Modifier.height(10.dp))
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Default.Bookmark,
                    title = "Persist 'Update Inventory'",
                    subtitle = if (persistUpdateInventory) {
                        "Remembered across transactions (currently ${if (defaultUpdateInventory) "ON" else "OFF"})"
                    } else {
                        "Resets to OFF for every new transaction"
                    },
                    trailing = {
                        Switch(
                            checked = persistUpdateInventory,
                            onCheckedChange = onPersistUpdateInventoryToggle
                        )
                    }
                )
                AnimatedVisibility(visible = persistUpdateInventory) {
                    Column {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                        SettingsRow(
                            icon = Icons.Default.Sync,
                            title = "Default 'Update Inventory' ON",
                            subtitle = if (defaultUpdateInventory) {
                                "New transactions automatically sync stock levels"
                            } else {
                                "New transactions start with stock sync OFF"
                            },
                            trailing = {
                                Switch(
                                    checked = defaultUpdateInventory,
                                    onCheckedChange = onDefaultUpdateInventoryToggle
                                )
                            }
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                SettingsRow(
                    icon = Icons.Default.NotificationsActive,
                    iconTint = semanticColors.warning,
                    iconBg = semanticColors.warningContainer,
                    title = "Low Stock Alert Threshold",
                    subtitle = "Warn on dashboard and stock tracker when qty ≤ $lowStockThreshold",
                    trailing = {
                        FilledTonalButton(
                            onClick = {
                                thresholdInput = lowStockThreshold.toString()
                                showThresholdDialog = true
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("≤ $lowStockThreshold", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        }

        // Exports Section
        item {
            SectionHeader(
                title = "Data Exports",
                subtitle = "Download CSV spreadsheets for accounting and backups"
            )
            Spacer(modifier = Modifier.height(10.dp))
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Default.Download,
                    title = "Export Transactions",
                    subtitle = "${transactions.size} records in $currentWorkspaceName",
                    trailing = {
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            onClick = {
                                if (transactions.isEmpty()) {
                                    scope.launch { snackbarHostState.showSnackbar("No transactions to export") }
                                } else {
                                    try {
                                        CsvExportUtils.exportAndShareTransactionsCsv(
                                            context = context,
                                            workspaceName = currentWorkspaceName,
                                            transactions = transactions
                                        )
                                    } catch (e: Exception) {
                                        scope.launch { snackbarHostState.showSnackbar("Export failed: ${e.message}") }
                                    }
                                }
                            }
                        ) {
                            Text("CSV")
                        }
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                SettingsRow(
                    icon = Icons.Default.Inventory2,
                    title = "Export Inventory",
                    subtitle = "${inventoryStats.size} stock items in $currentWorkspaceName",
                    trailing = {
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            onClick = {
                                if (inventoryStats.isEmpty()) {
                                    scope.launch { snackbarHostState.showSnackbar("No inventory items to export") }
                                } else {
                                    try {
                                        CsvExportUtils.exportAndShareInventoryCsv(
                                            context = context,
                                            workspaceName = currentWorkspaceName,
                                            statsList = inventoryStats
                                        )
                                    } catch (e: Exception) {
                                        scope.launch { snackbarHostState.showSnackbar("Export failed: ${e.message}") }
                                    }
                                }
                            }
                        ) {
                            Text("CSV")
                        }
                    }
                )
            }
        }

        // Cloud & Integrations
        item {
            SectionHeader(
                title = "Cloud & Integrations",
                subtitle = "Database connection and receipt photo storage"
            )
            Spacer(modifier = Modifier.height(10.dp))
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                if (projectId.isNotBlank()) {
                    SettingsRow(
                        icon = Icons.Default.CloudDone,
                        iconTint = semanticColors.profit,
                        iconBg = semanticColors.profitContainer,
                        title = "Firebase Project",
                        subtitle = projectId,
                        trailing = {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = semanticColors.profitContainer
                            ) {
                                Text(
                                    text = "Connected",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.profit,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                }

                SettingsRow(
                    icon = Icons.Default.Image,
                    title = "ImgBB Receipt Uploads",
                    subtitle = if (imgbbConfigured) "API key configured" else "Not set • optional for receipt photos",
                    trailing = {
                        FilledTonalButton(
                            onClick = {
                                imgbbInput = ConfigManager.getImgbbKey(context) ?: ""
                                showImgbbDialog = true
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (imgbbConfigured) "Edit" else "Add Key")
                        }
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                SettingsRow(
                    icon = Icons.Default.CloudOff,
                    iconTint = semanticColors.expense,
                    iconBg = semanticColors.expenseContainer,
                    title = "Disconnect Database",
                    subtitle = "Clear credentials and switch Firebase project",
                    titleColor = semanticColors.expense,
                    trailing = {
                        OutlinedButton(
                            onClick = { showDisconnectDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semanticColors.expense),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Disconnect")
                        }
                    }
                )
            }
        }

        // Users section
        item {
            SectionHeader(
                title = "Team & Users",
                subtitle = "Assign who recorded each sale or expense"
            )
            Spacer(modifier = Modifier.height(10.dp))
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newProfileName,
                        onValueChange = { newProfileName = it },
                        placeholder = { Text("Add user name...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = newProfileName.isNotBlank(),
                        onClick = {
                            if (newProfileName.isNotBlank()) {
                                viewModel.addProfile(newProfileName.trim())
                                newProfileName = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(54.dp)
                    ) { Text("Add") }
                }
            }
        }
        items(profiles, key = { "profile_$it" }) { profile ->
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = profile,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = { profileToDelete = profile }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Payment types section
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "Payment Methods",
                subtitle = "Available payment options when recording transactions"
            )
            Spacer(modifier = Modifier.height(10.dp))
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newPaymentTypeName,
                        onValueChange = { newPaymentTypeName = it },
                        placeholder = { Text("e.g., DuitNow QR, Card...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = newPaymentTypeName.isNotBlank(),
                        onClick = {
                            if (newPaymentTypeName.isNotBlank()) {
                                viewModel.addPaymentType(newPaymentTypeName.trim())
                                newPaymentTypeName = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(54.dp)
                    ) { Text("Add") }
                }
            }
        }
        items(paymentTypes, key = { "payment_$it" }) { pType ->
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.CreditCard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = pType,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = { paymentTypeToDelete = pType }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showCurrencyDialog) {
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Currency Symbol", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Pick a preset or enter a custom symbol (up to 5 characters).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppPreferences.CURRENCY_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = currencyInput.trim() == preset,
                                onClick = { currencyInput = preset },
                                label = { Text(preset, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = currencyInput,
                        onValueChange = { if (it.length <= 5) currencyInput = it },
                        label = { Text("Symbol") },
                        placeholder = { Text("e.g., RM, $, €") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = currencyInput.isNotBlank(),
                    onClick = {
                        onCurrencySymbolChange(currencyInput)
                        showCurrencyDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar("Currency updated to ${AppPreferences.sanitizeCurrencySymbol(currencyInput)}")
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCurrencyDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showThresholdDialog) {
        val parsed = thresholdInput.toIntOrNull()
        AlertDialog(
            onDismissRequest = { showThresholdDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Low Stock Threshold", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Items at or below this quantity will show a low-stock warning.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(3, 5, 10, 20).forEach { preset ->
                            FilterChip(
                                selected = parsed == preset,
                                onClick = { thresholdInput = preset.toString() },
                                label = { Text("$preset") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = thresholdInput,
                        onValueChange = { thresholdInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Quantity Threshold") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = parsed != null && parsed >= 1,
                    onClick = {
                        if (parsed != null && parsed >= 1) {
                            onLowStockThresholdChange(parsed)
                            showThresholdDialog = false
                            scope.launch { snackbarHostState.showSnackbar("Low stock alert set to ≤ $parsed") }
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showThresholdDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showImgbbDialog) {
        AlertDialog(
            onDismissRequest = { showImgbbDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("ImgBB API Key", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Used to upload receipt photos attached to your transactions. Leave blank to disable photo uploads.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = imgbbInput,
                        onValueChange = { imgbbInput = it },
                        label = { Text("API Key") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://api.imgbb.com/")))
                            } catch (_: Exception) {}
                        }
                    ) {
                        Text("Get free key at api.imgbb.com", fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ConfigManager.updateImgbbKey(context, imgbbInput)
                        viewModel.updateImgbbKey(imgbbInput)
                        imgbbConfigured = viewModel.hasImgbbKey()
                        showImgbbDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (imgbbConfigured) "ImgBB API key saved" else "ImgBB API key cleared"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImgbbDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDisconnectDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Disconnect from Database", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to clear your saved Firebase and ImgBB credentials? You will need to re-upload google-services.json to reconnect.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDisconnectDialog = false
                        ConfigManager.clearConfig(context)
                        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                        intent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                        (context as? Activity)?.finish()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Disconnect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (profileToDelete != null) {
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete User", fontWeight = FontWeight.Bold) },
            text = { Text("Delete '$profileToDelete'? Existing transactions will keep their recorded name.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProfile(profileToDelete!!)
                        scope.launch { snackbarHostState.showSnackbar("User deleted") }
                        profileToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (paymentTypeToDelete != null) {
        AlertDialog(
            onDismissRequest = { paymentTypeToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete Payment Method", fontWeight = FontWeight.Bold) },
            text = { Text("Delete '$paymentTypeToDelete'? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePaymentType(paymentTypeToDelete!!)
                        scope.launch { snackbarHostState.showSnackbar("Payment method deleted") }
                        paymentTypeToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentTypeToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconBg: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = titleColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        trailing()
    }
}
