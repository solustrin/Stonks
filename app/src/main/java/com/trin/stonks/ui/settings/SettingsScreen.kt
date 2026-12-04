package com.trin.stonks.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.ReceiptStorageMode
import com.trin.stonks.data.StorageMode
import com.trin.stonks.data.Workspace
import com.trin.stonks.ui.components.SectionHeader
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.theme.StonksAccentTheme
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.utils.AppPreferences
import com.trin.stonks.utils.BackupEncryptionUtils
import com.trin.stonks.utils.ConfigManager
import com.trin.stonks.utils.CsvExportUtils
import com.trin.stonks.utils.LocalReceiptStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: AccountingViewModel,
    profiles: List<String>,
    paymentTypes: List<String>,
    workspaces: List<Workspace>,
    currentWorkspaceName: String,
    storageMode: StorageMode = StorageMode.CLOUD,
    projectId: String = "",
    isDarkTheme: Boolean,
    onThemeToggle: (Boolean) -> Unit,
    accentTheme: StonksAccentTheme = StonksAccentTheme.EMERALD,
    onAccentThemeChange: (StonksAccentTheme) -> Unit = {},
    rememberWorkspace: Boolean,
    onRememberWorkspaceToggle: (Boolean) -> Unit,
    currencySymbol: String,
    onCurrencySymbolChange: (String) -> Unit,
    stockWarningsEnabled: Boolean,
    onStockWarningsToggle: (Boolean) -> Unit,
    lowStockThreshold: Int,
    onLowStockThresholdChange: (Int) -> Unit,
    persistUpdateInventory: Boolean,
    onPersistUpdateInventoryToggle: (Boolean) -> Unit,
    defaultUpdateInventory: Boolean,
    onDefaultUpdateInventoryToggle: (Boolean) -> Unit,
    onSwitchDatabase: () -> Unit,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope
) {
    val context = LocalContext.current
    val semanticColors = StonksThemeTokens.colors
    val transactions by viewModel.allTransactions.collectAsState()
    val inventoryStats by viewModel.inventoryStats.collectAsState()
    val receiptStorageMode by viewModel.receiptStorageMode.collectAsState()

    val receiptDir = remember(context) { LocalReceiptStorage.getReceiptDir(context) }
    val localReceiptCount = remember(transactions, receiptStorageMode) {
        LocalReceiptStorage.getStoredReceiptsCount(receiptDir)
    }
    val localReceiptSizeKb = remember(transactions, receiptStorageMode) {
        LocalReceiptStorage.getStoredReceiptsSizeBytes(receiptDir) / 1024L
    }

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

    var showExportPassphraseDialog by remember { mutableStateOf(false) }
    var exportPassphraseInput by remember { mutableStateOf("") }
    var pendingExportPassphrase by remember { mutableStateOf("") }

    var pendingEncryptedImportPayload by remember { mutableStateOf<String?>(null) }
    var importPassphraseInput by remember { mutableStateOf("") }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { targetUri ->
            val json = viewModel.exportLocalBackupJson()
            if (json != null) {
                try {
                    val passphrase = pendingExportPassphrase
                    val payload = if (passphrase.isNotEmpty()) {
                        BackupEncryptionUtils.encryptBackup(json, passphrase)
                    } else {
                        json
                    }
                    pendingExportPassphrase = ""
                    context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { it.write(payload) }
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (passphrase.isNotEmpty()) "Encrypted AES-256 backup exported"
                            else "Local database backup exported"
                        )
                    }
                } catch (e: Exception) {
                    pendingExportPassphrase = ""
                    scope.launch { snackbarHostState.showSnackbar("Backup failed: ${e.message}") }
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { sourceUri ->
            try {
                val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                if (raw != null) {
                    if (BackupEncryptionUtils.isEncryptedBackup(raw)) {
                        pendingEncryptedImportPayload = raw
                        importPassphraseInput = ""
                    } else {
                        val result = viewModel.importLocalBackupJson(raw)
                        result.onSuccess { count ->
                            scope.launch { snackbarHostState.showSnackbar("Restored $count workspace(s) from backup") }
                        }.onFailure { err ->
                            scope.launch { snackbarHostState.showSnackbar("Restore failed: ${err.message}") }
                        }
                    }
                }
            } catch (e: Exception) {
                scope.launch { snackbarHostState.showSnackbar("Could not read backup file: ${e.message}") }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Appearance & Workspace Preferences
        item(key = "section_appearance") {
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App Color & Icon",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${accentTheme.label} • Also updates your home-screen app icon",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StonksAccentTheme.entries.forEach { themeOption ->
                            val selected = accentTheme == themeOption
                            Surface(
                                onClick = {
                                    if (!selected) onAccentThemeChange(themeOption)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(themeOption.swatchColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = themeOption.label.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                SettingsRow(
                    icon = Icons.Default.AttachMoney,
                    title = "Currency Symbol",
                    subtitle = "Displayed across charts, tax reports, transactions, and PDFs",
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
        item(key = "section_stock_defaults") {
            SectionHeader(
                title = "Transaction & Stock Defaults",
                subtitle = "Control stock sync persistence and out-of-stock alerts"
            )
            Spacer(modifier = Modifier.height(10.dp))
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = if (stockWarningsEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                    iconTint = if (stockWarningsEnabled) semanticColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    iconBg = if (stockWarningsEnabled) semanticColors.warningContainer else MaterialTheme.colorScheme.surfaceVariant,
                    title = "Out-of-Stock & Low-Stock Warnings",
                    subtitle = if (stockWarningsEnabled) {
                        "Showing stock alert banners and warning badges"
                    } else {
                        "Warnings hidden across dashboard and stock tracker"
                    },
                    trailing = {
                        Switch(
                            checked = stockWarningsEnabled,
                            onCheckedChange = onStockWarningsToggle
                        )
                    }
                )
                AnimatedVisibility(
                    visible = stockWarningsEnabled,
                    enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                ) {
                    Column {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                        SettingsRow(
                            icon = Icons.Default.Inventory2,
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
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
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
                AnimatedVisibility(
                    visible = persistUpdateInventory,
                    enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                ) {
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
            }
        }

        // Database & Receipt Storage Section
        item(key = "section_database") {
            SectionHeader(
                title = "Database & Receipt Storage",
                subtitle = "Manage offline/cloud storage and how receipt photos are saved"
            )
            Spacer(modifier = Modifier.height(10.dp))
            StonksCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = if (storageMode == StorageMode.LOCAL) Icons.Default.PhoneAndroid else Icons.Default.CloudDone,
                    iconTint = semanticColors.profit,
                    iconBg = semanticColors.profitContainer,
                    title = if (storageMode == StorageMode.LOCAL) "Local Device Database" else "Firebase Cloud Database",
                    subtitle = if (storageMode == StorageMode.LOCAL) {
                        "${workspaces.size} workspace(s) encrypted with AES-256-GCM"
                    } else {
                        projectId.ifBlank { "Connected to Firestore" }
                    },
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = semanticColors.profitContainer
                        ) {
                            Text(
                                text = if (storageMode == StorageMode.LOCAL) "AES-256" else "Connected",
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

                if (storageMode == StorageMode.LOCAL) {
                    SettingsRow(
                        icon = Icons.Default.Image,
                        title = "Local Receipt Photos",
                        subtitle = "$localReceiptCount encrypted receipt(s) on device (${localReceiptSizeKb} KB)",
                        trailing = {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "Encrypted",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                    SettingsRow(
                        icon = Icons.Default.Backup,
                        title = "Backup Local Database",
                        subtitle = "Export workspaces with optional AES-256 passphrase protection",
                        trailing = {
                            OutlinedButton(
                                shape = RoundedCornerShape(10.dp),
                                onClick = {
                                    exportPassphraseInput = ""
                                    showExportPassphraseDialog = true
                                }
                            ) {
                                Text("Export")
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                    SettingsRow(
                        icon = Icons.Default.Restore,
                        title = "Restore Local Backup",
                        subtitle = "Import encrypted or plain JSON backup files",
                        trailing = {
                            OutlinedButton(
                                shape = RoundedCornerShape(10.dp),
                                onClick = { importBackupLauncher.launch("application/json") }
                            ) {
                                Text("Import")
                            }
                        }
                    )
                } else {
                    // Cloud DB Receipt Storage Mode Choice
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Receipt Photo Handling",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (receiptStorageMode == ReceiptStorageMode.LOCAL) {
                                        "Saving receipts locally ($localReceiptCount stored • ${localReceiptSizeKb} KB)"
                                    } else if (imgbbConfigured) {
                                        "Uploading receipts to ImgBB Cloud"
                                    } else {
                                        "ImgBB selected — add an API key below"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                ReceiptStorageMode.LOCAL to "Local Device",
                                ReceiptStorageMode.IMGBB to "ImgBB Cloud"
                            ).forEach { (mode, label) ->
                                val selected = receiptStorageMode == mode
                                Surface(
                                    onClick = {
                                        ConfigManager.setReceiptStorageMode(context, mode)
                                        viewModel.updateReceiptStorageMode(mode)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Receipt storage set to $label")
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = receiptStorageMode == ReceiptStorageMode.IMGBB) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (imgbbConfigured) "ImgBB API key configured" else "No ImgBB API key set yet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilledTonalButton(
                                    onClick = {
                                        imgbbInput = ConfigManager.getImgbbKey(context) ?: ""
                                        showImgbbDialog = true
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(if (imgbbConfigured) "Edit Key" else "Add Key")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                SettingsRow(
                    icon = Icons.Default.SwapHoriz,
                    iconTint = semanticColors.expense,
                    iconBg = semanticColors.expenseContainer,
                    title = "Switch Database",
                    subtitle = if (storageMode == StorageMode.LOCAL) {
                        "Switch to Firebase Cloud (local data stays safe on device)"
                    } else {
                        "Switch to Local Storage or another Firebase project"
                    },
                    titleColor = semanticColors.expense,
                    trailing = {
                        OutlinedButton(
                            onClick = { showDisconnectDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semanticColors.expense),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Switch")
                        }
                    }
                )
            }
        }

        // Exports Section
        item(key = "section_exports") {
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

        // Users section
        item(key = "section_users_header") {
            SectionHeader(
                title = "Team & Users",
                subtitle = if (profiles.size <= 1) {
                    "At least 1 user must remain active in this workspace"
                } else {
                    "Assign who recorded each sale or expense"
                }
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
            val isLastProfile = profiles.size <= 1
            StonksCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
            ) {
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isLastProfile) {
                            Text(
                                text = "Default user • add another before removing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isLastProfile) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    snackbarHostState.showSnackbar("At least 1 user is required. Add another user first.")
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = "Cannot delete sole user",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else {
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
        }

        // Payment types section
        item(key = "section_payments_header") {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "Payment Methods",
                subtitle = if (paymentTypes.size <= 1) {
                    "At least 1 payment method must remain active in this workspace"
                } else {
                    "Available payment options when recording transactions"
                }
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
            val isLastPayment = paymentTypes.size <= 1
            StonksCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
            ) {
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pType,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isLastPayment) {
                            Text(
                                text = "Default method • add another before removing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isLastPayment) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    snackbarHostState.showSnackbar("At least 1 payment method is required. Add another first.")
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = "Cannot delete sole payment method",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else {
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
                        text = "Used to upload receipt photos to the cloud when ImgBB mode is selected.",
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
            title = { Text("Switch Database", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (storageMode == StorageMode.LOCAL) {
                        "Return to the setup screen to switch to Firebase Cloud? Your local workspaces and receipts will remain safely stored on this device."
                    } else {
                        "Clear your saved Firebase connection and return to the setup screen to pick Local Storage or another Firebase project?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDisconnectDialog = false
                        onSwitchDatabase()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Switch Database")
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
                        val deleted = viewModel.deleteProfile(profileToDelete!!)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (deleted) "User deleted" else "Cannot delete the last remaining user"
                            )
                        }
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
                        val deleted = viewModel.deletePaymentType(paymentTypeToDelete!!)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (deleted) "Payment method deleted" else "Cannot delete the last remaining payment method"
                            )
                        }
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

    if (showExportPassphraseDialog) {
        AlertDialog(
            onDismissRequest = { showExportPassphraseDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Encrypt Backup File?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter a passphrase to protect your backup with AES-256-GCM (PBKDF2), or leave blank for standard JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = exportPassphraseInput,
                        onValueChange = { exportPassphraseInput = it },
                        label = { Text("Backup Passphrase (Optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingExportPassphrase = exportPassphraseInput
                        showExportPassphraseDialog = false
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        val suffix = if (pendingExportPassphrase.isNotEmpty()) "_encrypted" else ""
                        exportBackupLauncher.launch("stonks_backup_${stamp}${suffix}.json")
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (exportPassphraseInput.isNotEmpty()) "Export Encrypted" else "Export Plain JSON")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportPassphraseDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (pendingEncryptedImportPayload != null) {
        AlertDialog(
            onDismissRequest = { pendingEncryptedImportPayload = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Unlock Encrypted Backup", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This backup is encrypted with AES-256-GCM. Enter the passphrase used when exporting it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importPassphraseInput,
                        onValueChange = { importPassphraseInput = it },
                        label = { Text("Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = importPassphraseInput.isNotEmpty(),
                    onClick = {
                        val payload = pendingEncryptedImportPayload!!
                        val decrypted = BackupEncryptionUtils.decryptBackup(payload, importPassphraseInput)
                        decrypted.onSuccess { plainJson ->
                            val result = viewModel.importLocalBackupJson(plainJson)
                            pendingEncryptedImportPayload = null
                            importPassphraseInput = ""
                            result.onSuccess { count ->
                                scope.launch { snackbarHostState.showSnackbar("Decrypted & restored $count workspace(s)") }
                            }.onFailure { err ->
                                scope.launch { snackbarHostState.showSnackbar("Restore failed: ${err.message}") }
                            }
                        }.onFailure { err ->
                            scope.launch { snackbarHostState.showSnackbar(err.message ?: "Incorrect passphrase") }
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Decrypt & Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingEncryptedImportPayload = null
                    importPassphraseInput = ""
                }) { Text("Cancel") }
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
