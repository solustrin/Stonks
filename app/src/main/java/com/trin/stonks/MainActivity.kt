package com.trin.stonks

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.AccountingViewModelFactory
import com.trin.stonks.data.CloudInvoice
import com.trin.stonks.data.CloudRepository
import com.trin.stonks.data.Transaction
import com.trin.stonks.ui.calculator.CalculatorScreen
import com.trin.stonks.ui.components.StonksSplashScreen
import com.trin.stonks.ui.dashboard.CleanDashboard
import com.trin.stonks.ui.inventory.InventoryScreen
import com.trin.stonks.ui.invoice.EditInvoiceScreen
import com.trin.stonks.ui.invoice.InvoiceMakerScreen
import com.trin.stonks.ui.settings.SettingsScreen
import com.trin.stonks.ui.theme.StonksTheme
import com.trin.stonks.ui.transactions.MultiItemTransactionDialog
import com.trin.stonks.ui.transactions.TransactionHistoryScreen
import com.trin.stonks.ui.transactions.TransactionPrefill
import com.trin.stonks.ui.workspace.WorkspaceSelectionScreen
import com.trin.stonks.utils.AppPreferences
import com.trin.stonks.utils.ConfigManager
import com.trin.stonks.utils.FirebaseInitializer
import com.trin.stonks.utils.StonksAppSettings
import kotlinx.coroutines.launch

enum class StonksScreen(val title: String, val icon: ImageVector) {
    Dashboard("Dashboard", Icons.Default.Dashboard),
    History("Transactions", Icons.AutoMirrored.Filled.List),
    Inventory("Stock Tracker", Icons.Default.Inventory),
    Invoice("Invoice", Icons.Default.Receipt),
    Calculator("Calculator", Icons.Default.Calculate),
    Settings("Settings", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(AppPreferences.PREFS_NAME, Context.MODE_PRIVATE)

        setContent {
            var showSplash by remember { mutableStateOf(true) }
            var settings by remember { mutableStateOf(AppPreferences.loadSettings(prefs)) }
            var isConfigured by remember { mutableStateOf(ConfigManager.hasConfig(this)) }
            var workspaceSelected by remember { mutableStateOf(false) }

            StonksTheme(
                darkTheme = settings.isDarkTheme,
                currencySymbol = settings.currencySymbol
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (showSplash) {
                        StonksSplashScreen(onAnimationFinished = { showSplash = false })
                    } else {
                        AnimatedContent(
                            targetState = isConfigured,
                            transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(350)) },
                            label = "app_flow"
                        ) { configured ->
                            if (!configured) {
                                SetupScreen(
                                    onSetupComplete = { isConfigured = true },
                                    onError = { android.util.Log.e("SetupError", it) }
                                )
                            } else {
                                val config = remember(configured) { ConfigManager.getConfig(this@MainActivity) }
                                val imgbbKey = remember(configured) { ConfigManager.getImgbbKey(this@MainActivity) ?: "" }

                                if (config != null) {
                                    val viewModel = remember(config) {
                                        val firestore = FirebaseInitializer.initializeFirebase(this@MainActivity, config)
                                        val repository = CloudRepository(firestore, imgbbKey)
                                        val factory = AccountingViewModelFactory(repository)
                                        ViewModelProvider(this@MainActivity, factory)[AccountingViewModel::class.java]
                                    }
                                    val workspaces by viewModel.workspaces.collectAsState()
                                    var hasAttemptedAutoRestore by remember { mutableStateOf(false) }
                                    val savedWorkspaceId = remember { prefs.getString(AppPreferences.KEY_WORKSPACE_ID, null) }

                                    LaunchedEffect(workspaces, settings.rememberWorkspace, hasAttemptedAutoRestore) {
                                        if (!hasAttemptedAutoRestore && settings.rememberWorkspace && savedWorkspaceId != null && workspaces.isNotEmpty()) {
                                            hasAttemptedAutoRestore = true
                                            if (workspaces.any { it.id == savedWorkspaceId }) {
                                                viewModel.setWorkspace(savedWorkspaceId)
                                                workspaceSelected = true
                                            }
                                        }
                                    }

                                    AnimatedContent(
                                        targetState = workspaceSelected,
                                        transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(300)) },
                                        label = "workspace_transition"
                                    ) { selected ->
                                        if (!selected) {
                                            WorkspaceSelectionScreen(
                                                workspaces = workspaces,
                                                onWorkspaceSelected = { id ->
                                                    viewModel.setWorkspace(id)
                                                    prefs.edit().putString(AppPreferences.KEY_WORKSPACE_ID, id).apply()
                                                    workspaceSelected = true
                                                },
                                                onWorkspaceCreated = { id ->
                                                    viewModel.setWorkspace(id)
                                                    prefs.edit().putString(AppPreferences.KEY_WORKSPACE_ID, id).apply()
                                                    workspaceSelected = true
                                                },
                                                viewModel = viewModel,
                                                projectId = config.projectId,
                                                onDisconnectDatabase = {
                                                    ConfigManager.clearConfig(this@MainActivity)
                                                    prefs.edit().remove(AppPreferences.KEY_WORKSPACE_ID).apply()
                                                    workspaceSelected = false
                                                    isConfigured = false
                                                }
                                            )
                                        } else {
                                            MainNavigationShell(
                                                viewModel = viewModel,
                                                prefs = prefs,
                                                projectId = config.projectId,
                                                settings = settings,
                                                onSettingsChange = { settings = it },
                                                onExitToWorkspaceSelection = { workspaceSelected = false }
                                            )
                                        }
                                    }
                                } else {
                                    ConfigManager.clearConfig(this@MainActivity)
                                    isConfigured = false
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainNavigationShell(
    viewModel: AccountingViewModel,
    prefs: SharedPreferences,
    projectId: String,
    settings: StonksAppSettings,
    onSettingsChange: (StonksAppSettings) -> Unit,
    onExitToWorkspaceSelection: () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentScreen by remember { mutableStateOf(StonksScreen.Dashboard) }
    var showAddDialog by remember { mutableStateOf(false) }
    var transactionPrefill by remember { mutableStateOf<TransactionPrefill?>(null) }
    val inventoryList by viewModel.inventory.collectAsState()
    var prefillForInvoice by remember { mutableStateOf<List<Transaction>?>(null) }

    val profiles by viewModel.profiles.collectAsState()
    val paymentTypes by viewModel.paymentTypes.collectAsState()
    val workspaces by viewModel.workspaces.collectAsState()
    val currentWorkspaceId by viewModel.currentWorkspaceId.collectAsState()

    val currentWorkspaceName = workspaces.find { it.id == currentWorkspaceId }?.name ?: "Default"

    var editTargetInvoice by remember { mutableStateOf<CloudInvoice?>(null) }

    fun openNewTransaction(prefill: TransactionPrefill? = null) {
        transactionPrefill = prefill
        showAddDialog = true
    }

    LaunchedEffect(workspaces, currentWorkspaceId) {
        if (workspaces.isNotEmpty() && workspaces.none { it.id == currentWorkspaceId }) {
            onExitToWorkspaceSelection()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                modifier = Modifier.width(304.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .navigationBarsPadding()
                ) {
                    // Drawer Brand Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_show_chart),
                                contentDescription = "STONKS",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "STONKS",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Business & Stock Tracker",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    )

                    // Scrollable Navigation Items
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StonksScreen.entries.forEach { screen ->
                            val isSelected = currentScreen == screen
                            NavigationDrawerItem(
                                label = {
                                    Text(
                                        text = screen.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                },
                                selected = isSelected,
                                icon = {
                                    Icon(
                                        imageVector = screen.icon,
                                        contentDescription = screen.title,
                                        modifier = Modifier.size(21.dp)
                                    )
                                },
                                onClick = {
                                    currentScreen = screen
                                    scope.launch { drawerState.close() }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }

                    // Pinned Current Workspace Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ACTIVE WORKSPACE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = currentWorkspaceName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            FilledTonalButton(
                                onClick = {
                                    onExitToWorkspaceSelection()
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                shape = RoundedCornerShape(11.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Switch Workspace",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        },
        content = {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column {
                        TopAppBar(
                            title = {
                                Text(
                                    text = currentScreen.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Default.Menu, contentDescription = "Open Menu")
                                }
                            },
                            actions = {
                                Surface(
                                    onClick = onExitToWorkspaceSelection,
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                    modifier = Modifier.padding(end = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Folder,
                                            contentDescription = "Active Workspace",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = currentWorkspaceName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                    }
                },
                floatingActionButton = {
                    if (editTargetInvoice == null && (currentScreen == StonksScreen.Dashboard || currentScreen == StonksScreen.History)) {
                        ExtendedFloatingActionButton(
                            onClick = { openNewTransaction() },
                            icon = { Icon(Icons.Default.Add, contentDescription = "Add Transaction") },
                            text = { Text("Add Transaction", fontWeight = FontWeight.SemiBold) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                },
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                ) {
                    if (editTargetInvoice != null) {
                        EditInvoiceScreen(
                            invoice = editTargetInvoice!!,
                            inventoryList = inventoryList,
                            onSave = { updated ->
                                viewModel.saveCloudInvoice(updated)
                                editTargetInvoice = null
                                scope.launch {
                                    snackbarHostState.showSnackbar("Invoice updated successfully")
                                }
                            },
                            onCancel = { editTargetInvoice = null }
                        )
                    } else {
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(250, easing = LinearOutSlowInEasing)) +
                                    scaleIn(initialScale = 0.97f, animationSpec = tween(250, easing = LinearOutSlowInEasing)))
                                    .togetherWith(fadeOut(animationSpec = tween(160)))
                            },
                            label = "screen_transition"
                        ) { targetScreen ->
                            when (targetScreen) {
                                StonksScreen.Dashboard -> CleanDashboard(
                                    viewModel = viewModel,
                                    lowStockThreshold = settings.lowStockThreshold,
                                    onNavigateToHistory = { currentScreen = StonksScreen.History },
                                    onNavigateToInventory = { currentScreen = StonksScreen.Inventory },
                                    onNavigateToInvoice = { currentScreen = StonksScreen.Invoice },
                                    onAddSale = { openNewTransaction(TransactionPrefill(isSale = true)) },
                                    onAddExpense = { openNewTransaction(TransactionPrefill(isSale = false)) },
                                    onAddTransaction = { openNewTransaction() }
                                )

                                StonksScreen.Inventory -> InventoryScreen(
                                    viewModel = viewModel,
                                    currentWorkspaceName = currentWorkspaceName,
                                    lowStockThreshold = settings.lowStockThreshold,
                                    snackbarHostState = snackbarHostState,
                                    scope = scope
                                )

                                StonksScreen.History -> TransactionHistoryScreen(
                                    viewModel = viewModel,
                                    profiles = profiles,
                                    paymentTypes = paymentTypes,
                                    currentWorkspaceName = currentWorkspaceName,
                                    snackbarHostState = snackbarHostState,
                                    scope = scope,
                                    onAddTransaction = { openNewTransaction() },
                                    onDuplicateTransaction = { tx ->
                                        openNewTransaction(
                                            TransactionPrefill(
                                                isSale = tx.type == "SALE",
                                                itemName = tx.itemName,
                                                quantity = tx.quantity,
                                                unitPrice = tx.unitPrice,
                                                createdBy = tx.createdBy,
                                                paymentType = tx.paymentType,
                                                note = tx.note,
                                                affectsStockOverride = tx.affectsStock
                                            )
                                        )
                                    },
                                    onCreateInvoice = { txs ->
                                        prefillForInvoice = txs
                                        currentScreen = StonksScreen.Invoice
                                    }
                                )

                                StonksScreen.Invoice -> InvoiceMakerScreen(
                                    inventoryList = inventoryList,
                                    viewModel = viewModel,
                                    snackbarHostState = snackbarHostState,
                                    scope = scope,
                                    persistUpdateInventory = settings.persistUpdateInventory,
                                    defaultUpdateInventory = settings.defaultUpdateInventory,
                                    onEditInvoice = { invoice -> editTargetInvoice = invoice },
                                    prefillTransactions = prefillForInvoice,
                                    onPrefillConsumed = { prefillForInvoice = null }
                                )

                                StonksScreen.Calculator -> CalculatorScreen(
                                    snackbarHostState = snackbarHostState,
                                    scope = scope,
                                    onUseAmountInTransaction = { amount ->
                                        openNewTransaction(
                                            TransactionPrefill(
                                                isSale = true,
                                                quantity = 1,
                                                unitPrice = amount
                                            )
                                        )
                                    }
                                )

                                StonksScreen.Settings -> SettingsScreen(
                                    viewModel = viewModel,
                                    profiles = profiles,
                                    paymentTypes = paymentTypes,
                                    workspaces = workspaces,
                                    currentWorkspaceName = currentWorkspaceName,
                                    projectId = projectId,
                                    isDarkTheme = settings.isDarkTheme,
                                    onThemeToggle = { enabled ->
                                        AppPreferences.setDarkTheme(prefs, enabled)
                                        onSettingsChange(settings.copy(isDarkTheme = enabled))
                                    },
                                    rememberWorkspace = settings.rememberWorkspace,
                                    onRememberWorkspaceToggle = { enabled ->
                                        AppPreferences.setRememberWorkspace(prefs, enabled)
                                        onSettingsChange(settings.copy(rememberWorkspace = enabled))
                                    },
                                    currencySymbol = settings.currencySymbol,
                                    onCurrencySymbolChange = { raw ->
                                        val clean = AppPreferences.setCurrencySymbol(prefs, raw)
                                        onSettingsChange(settings.copy(currencySymbol = clean))
                                    },
                                    lowStockThreshold = settings.lowStockThreshold,
                                    onLowStockThresholdChange = { raw ->
                                        val clean = AppPreferences.setLowStockThreshold(prefs, raw)
                                        onSettingsChange(settings.copy(lowStockThreshold = clean))
                                    },
                                    persistUpdateInventory = settings.persistUpdateInventory,
                                    onPersistUpdateInventoryToggle = { persist ->
                                        AppPreferences.setPersistUpdateInventory(prefs, persist)
                                        onSettingsChange(settings.copy(persistUpdateInventory = persist))
                                    },
                                    defaultUpdateInventory = settings.defaultUpdateInventory,
                                    onDefaultUpdateInventoryToggle = { enabled ->
                                        AppPreferences.setDefaultUpdateInventory(prefs, enabled)
                                        onSettingsChange(settings.copy(defaultUpdateInventory = enabled))
                                    },
                                    snackbarHostState = snackbarHostState,
                                    scope = scope
                                )
                            }
                        }
                    }
                }
            }
        }
    )

    if (showAddDialog) {
        MultiItemTransactionDialog(
            profiles = profiles,
            paymentTypes = paymentTypes,
            inventoryList = inventoryList,
            hasImgbbKey = viewModel.hasImgbbKey(),
            persistUpdateInventory = settings.persistUpdateInventory,
            defaultUpdateInventory = settings.defaultUpdateInventory,
            onPersistUpdateInventoryChanged = { persist, currentValue ->
                AppPreferences.setPersistUpdateInventory(prefs, persist, currentValue)
                onSettingsChange(
                    settings.copy(
                        persistUpdateInventory = persist,
                        defaultUpdateInventory = currentValue
                    )
                )
            },
            onUpdateInventoryChanged = { value ->
                AppPreferences.setDefaultUpdateInventory(prefs, value)
                onSettingsChange(settings.copy(defaultUpdateInventory = value))
            },
            defaultProfile = AppPreferences.getLastProfile(prefs),
            defaultPaymentType = AppPreferences.getLastPaymentType(prefs),
            prefill = transactionPrefill,
            onDismiss = {
                showAddDialog = false
                transactionPrefill = null
            },
            onSave = { type, createdBy, paymentType, items, receiptBytes, note, affectsStock, customTimestamp ->
                AppPreferences.setLastProfile(prefs, createdBy)
                AppPreferences.setLastPaymentType(prefs, paymentType)
                viewModel.addTransactions(
                    type = type,
                    createdBy = createdBy,
                    paymentType = paymentType,
                    items = items,
                    receiptBytes = receiptBytes,
                    note = note,
                    affectsStock = affectsStock,
                    customTimestamp = customTimestamp
                ) { success, errorMsg ->
                    showAddDialog = false
                    transactionPrefill = null
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (success) "Transaction saved" else "Failed: $errorMsg"
                        )
                    }
                }
            }
        )
    }
}
