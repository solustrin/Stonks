package com.trin.stonks

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.trin.stonks.data.LocalRepository
import com.trin.stonks.data.StorageMode
import com.trin.stonks.data.Transaction
import com.trin.stonks.ui.calculator.CalculatorScreen
import com.trin.stonks.ui.components.StonksSplashScreen
import com.trin.stonks.ui.dashboard.CleanDashboard
import com.trin.stonks.ui.inventory.InventoryScreen
import com.trin.stonks.ui.invoice.EditInvoiceScreen
import com.trin.stonks.ui.invoice.InvoiceMakerScreen
import com.trin.stonks.ui.settings.SettingsScreen
import com.trin.stonks.ui.tax.TaxCalculatorScreen
import com.trin.stonks.ui.theme.StonksTheme
import com.trin.stonks.ui.transactions.MultiItemTransactionDialog
import com.trin.stonks.ui.transactions.TransactionHistoryScreen
import com.trin.stonks.ui.transactions.TransactionPrefill
import com.trin.stonks.ui.workspace.WorkspaceSelectionScreen
import com.trin.stonks.utils.AndroidKeystoreDataCipher
import com.trin.stonks.utils.AppIconManager
import com.trin.stonks.utils.AppPreferences
import com.trin.stonks.utils.ConfigManager
import com.trin.stonks.utils.FirebaseInitializer
import com.trin.stonks.utils.LocalReceiptStorage
import com.trin.stonks.utils.StonksAppSettings
import kotlinx.coroutines.launch

enum class StonksScreen(val title: String, val shortLabel: String, val icon: ImageVector) {
    Dashboard("Home", "Home", Icons.Default.Dashboard),
    History("Ledger", "Ledger", Icons.AutoMirrored.Filled.List),
    Inventory("Stock", "Stock", Icons.Default.Inventory),
    Tax("Tax", "Tax", Icons.Default.AccountBalance),
    Invoice("Invoice", "Invoice", Icons.Default.Receipt),
    Calculator("Calculator", "Calc", Icons.Default.Calculate),
    Settings("Settings", "Settings", Icons.Default.Settings)
}

private val BOTTOM_NAV_SCREENS = listOf(
    StonksScreen.Dashboard,
    StonksScreen.History,
    StonksScreen.Inventory,
    StonksScreen.Tax,
    StonksScreen.Invoice
)

class MainActivity : ComponentActivity() {
    override fun onStop() {
        super.onStop()
        AppIconManager.applyPendingIconIfNeeded(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = AppPreferences.getEncryptedPrefs(this)

        setContent {
            var showSplash by remember { mutableStateOf(true) }
            var settings by remember { mutableStateOf(AppPreferences.loadSettings(prefs)) }
            var isConfigured by remember { mutableStateOf(ConfigManager.hasConfig(this)) }
            var workspaceSelected by remember { mutableStateOf(false) }
            var pendingAutoWorkspaceId by remember { mutableStateOf<String?>(null) }
            var sessionNonce by remember { mutableIntStateOf(0) }

            StonksTheme(
                darkTheme = settings.isDarkTheme,
                currencySymbol = settings.currencySymbol,
                accentTheme = settings.accentTheme
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (showSplash) {
                        StonksSplashScreen(onAnimationFinished = { showSplash = false })
                    } else {
                        AnimatedContent(
                            targetState = isConfigured,
                            transitionSpec = {
                                (fadeIn(tween(380, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.98f, animationSpec = tween(380)))
                                    .togetherWith(fadeOut(tween(240)))
                            },
                            label = "app_flow"
                        ) { configured ->
                            if (!configured) {
                                SetupScreen(
                                    onSetupComplete = { autoWsId ->
                                        pendingAutoWorkspaceId = autoWsId
                                        sessionNonce++
                                        isConfigured = true
                                    },
                                    onError = { android.util.Log.e("SetupError", it) }
                                )
                            } else {
                                val storageMode = remember(configured, sessionNonce) {
                                    ConfigManager.getStorageMode(this@MainActivity)
                                }
                                val config = remember(configured, sessionNonce) {
                                    if (storageMode == StorageMode.CLOUD) ConfigManager.getConfig(this@MainActivity) else null
                                }
                                val imgbbKey = remember(configured, sessionNonce) {
                                    ConfigManager.getImgbbKey(this@MainActivity) ?: ""
                                }
                                val receiptMode = remember(configured, sessionNonce) {
                                    ConfigManager.getReceiptStorageMode(this@MainActivity)
                                }

                                val canBuildRepo = storageMode == StorageMode.LOCAL || config != null
                                if (canBuildRepo) {
                                    val projectId = config?.projectId ?: ""
                                    val viewModel = remember(storageMode, config, sessionNonce) {
                                        val repo = if (storageMode == StorageMode.LOCAL) {
                                            LocalRepository.create(this@MainActivity)
                                        } else {
                                            val firestore = FirebaseInitializer.initializeFirebase(this@MainActivity, config!!)
                                            CloudRepository(
                                                db = firestore,
                                                imgbbKey = imgbbKey,
                                                receiptStorageMode = receiptMode,
                                                localReceiptDir = LocalReceiptStorage.getReceiptDir(this@MainActivity),
                                                receiptCipher = AndroidKeystoreDataCipher.getInstance()
                                            )
                                        }
                                        val factory = AccountingViewModelFactory(repo)
                                        val key = "vm_${storageMode.name}_${projectId}_$sessionNonce"
                                        ViewModelProvider(this@MainActivity, factory)[key, AccountingViewModel::class.java]
                                    }

                                    val workspaces by viewModel.workspaces.collectAsState()
                                    var hasAttemptedAutoRestore by remember(sessionNonce) { mutableStateOf(false) }
                                    val savedWorkspaceId = remember(sessionNonce) {
                                        prefs.getString(AppPreferences.KEY_WORKSPACE_ID, null)
                                    }

                                    LaunchedEffect(pendingAutoWorkspaceId) {
                                        val autoId = pendingAutoWorkspaceId
                                        if (autoId != null) {
                                            viewModel.setWorkspace(autoId)
                                            prefs.edit().putString(AppPreferences.KEY_WORKSPACE_ID, autoId).apply()
                                            workspaceSelected = true
                                            hasAttemptedAutoRestore = true
                                            pendingAutoWorkspaceId = null
                                        }
                                    }

                                    LaunchedEffect(workspaces, settings.rememberWorkspace, hasAttemptedAutoRestore) {
                                        if (!hasAttemptedAutoRestore && settings.rememberWorkspace && savedWorkspaceId != null && workspaces.isNotEmpty()) {
                                            hasAttemptedAutoRestore = true
                                            if (workspaces.any { it.id == savedWorkspaceId }) {
                                                viewModel.setWorkspace(savedWorkspaceId)
                                                workspaceSelected = true
                                            }
                                        }
                                    }

                                    fun switchDatabase() {
                                        ConfigManager.clearConfig(this@MainActivity)
                                        prefs.edit().remove(AppPreferences.KEY_WORKSPACE_ID).apply()
                                        workspaceSelected = false
                                        pendingAutoWorkspaceId = null
                                        isConfigured = false
                                    }

                                    AnimatedContent(
                                        targetState = workspaceSelected,
                                        transitionSpec = {
                                            (fadeIn(tween(340, easing = FastOutSlowInEasing)) +
                                                scaleIn(initialScale = 0.98f, animationSpec = tween(340)))
                                                .togetherWith(fadeOut(tween(220)))
                                        },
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
                                                onWorkspaceCreated = { id, defaultUser, defaultPayment ->
                                                    AppPreferences.setLastProfile(prefs, defaultUser)
                                                    AppPreferences.setLastPaymentType(prefs, defaultPayment)
                                                    viewModel.setWorkspace(id)
                                                    prefs.edit().putString(AppPreferences.KEY_WORKSPACE_ID, id).apply()
                                                    workspaceSelected = true
                                                },
                                                viewModel = viewModel,
                                                storageMode = storageMode,
                                                projectId = projectId,
                                                onDisconnectDatabase = { switchDatabase() }
                                            )
                                        } else {
                                            MainNavigationShell(
                                                viewModel = viewModel,
                                                prefs = prefs,
                                                storageMode = storageMode,
                                                projectId = projectId,
                                                settings = settings,
                                                onSettingsChange = { settings = it },
                                                onExitToWorkspaceSelection = { workspaceSelected = false },
                                                onSwitchDatabase = { switchDatabase() }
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
    storageMode: StorageMode,
    projectId: String,
    settings: StonksAppSettings,
    onSettingsChange: (StonksAppSettings) -> Unit,
    onExitToWorkspaceSelection: () -> Unit,
    onSwitchDatabase: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    var currentScreen by remember { mutableStateOf(StonksScreen.Dashboard) }
    var showAddDialog by remember { mutableStateOf(false) }
    var transactionPrefill by remember { mutableStateOf<TransactionPrefill?>(null) }
    val inventoryList by viewModel.inventory.collectAsState()
    var prefillForInvoice by remember { mutableStateOf<List<Transaction>?>(null) }

    val profiles by viewModel.profiles.collectAsState()
    val paymentTypes by viewModel.paymentTypes.collectAsState()
    val workspaces by viewModel.workspaces.collectAsState()
    val currentWorkspaceId by viewModel.currentWorkspaceId.collectAsState()
    val receiptStorageMode by viewModel.receiptStorageMode.collectAsState()

    val currentWorkspaceName = workspaces.find { it.id == currentWorkspaceId }?.name ?: "Default"

    var editTargetInvoice by remember { mutableStateOf<CloudInvoice?>(null) }
    var openUnpaidInvoicesNonce by remember { mutableIntStateOf(0) }

    fun openNewTransaction(prefill: TransactionPrefill? = null) {
        transactionPrefill = prefill
        showAddDialog = true
    }

    LaunchedEffect(workspaces, currentWorkspaceId) {
        if (workspaces.isNotEmpty() && workspaces.none { it.id == currentWorkspaceId }) {
            onExitToWorkspaceSelection()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        AnimatedContent(
                            targetState = currentScreen.title,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                            label = "topbar_title"
                        ) { title ->
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (currentScreen != StonksScreen.Dashboard) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentScreen = StonksScreen.Dashboard
                                }
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_show_chart),
                                    contentDescription = "STONKS Home",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            onClick = onExitToWorkspaceSelection,
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .widthIn(max = 120.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (storageMode == StorageMode.LOCAL) Icons.Default.PhoneAndroid else Icons.Default.Folder,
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
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentScreen = if (currentScreen == StonksScreen.Calculator) {
                                    StonksScreen.Dashboard
                                } else {
                                    StonksScreen.Calculator
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Calculate,
                                contentDescription = "Calculator",
                                tint = if (currentScreen == StonksScreen.Calculator) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentScreen = if (currentScreen == StonksScreen.Settings) {
                                    StonksScreen.Dashboard
                                } else {
                                    StonksScreen.Settings
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = if (currentScreen == StonksScreen.Settings) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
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
                bottomBar = {
                    if (editTargetInvoice == null) {
                        Column {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                BOTTOM_NAV_SCREENS.forEach { screen ->
                                    val selected = currentScreen == screen
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (!selected) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                currentScreen = screen
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = screen.icon,
                                                contentDescription = screen.title,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = screen.shortLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                },
                floatingActionButton = {
                    val showFab = editTargetInvoice == null &&
                        (currentScreen == StonksScreen.Dashboard || currentScreen == StonksScreen.History)
                    AnimatedVisibility(
                        visible = showFab,
                        enter = scaleIn(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                        exit = scaleOut(tween(160)) + fadeOut(tween(140))
                    ) {
                        FloatingActionButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                openNewTransaction()
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Transaction")
                        }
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
                                viewModel.updateSavedInvoice(updated)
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
                                val movingForward = targetState.ordinal >= initialState.ordinal
                                val slideOffset = if (movingForward) 36 else -36
                                (fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(animationSpec = tween(240, easing = FastOutSlowInEasing)) { slideOffset })
                                    .togetherWith(
                                        fadeOut(animationSpec = tween(160)) +
                                            slideOutHorizontally(animationSpec = tween(160)) { -slideOffset / 2 }
                                    )
                            },
                            label = "screen_transition"
                        ) { targetScreen ->
                            when (targetScreen) {
                                StonksScreen.Dashboard -> CleanDashboard(
                                    viewModel = viewModel,
                                    lowStockThreshold = settings.lowStockThreshold,
                                    stockWarningsEnabled = settings.stockWarningsEnabled,
                                    onNavigateToHistory = { currentScreen = StonksScreen.History },
                                    onNavigateToInventory = { currentScreen = StonksScreen.Inventory },
                                    onNavigateToInvoice = { currentScreen = StonksScreen.Invoice },
                                    onNavigateToPendingInvoices = {
                                        openUnpaidInvoicesNonce++
                                        currentScreen = StonksScreen.Invoice
                                    },
                                    onNavigateToTax = { currentScreen = StonksScreen.Tax },
                                    onAddSale = { openNewTransaction(TransactionPrefill(isSale = true)) },
                                    onAddExpense = { openNewTransaction(TransactionPrefill(isSale = false)) },
                                    onAddTransaction = { openNewTransaction() }
                                )

                                StonksScreen.Inventory -> InventoryScreen(
                                    viewModel = viewModel,
                                    currentWorkspaceName = currentWorkspaceName,
                                    lowStockThreshold = settings.lowStockThreshold,
                                    stockWarningsEnabled = settings.stockWarningsEnabled,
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

                                StonksScreen.Tax -> TaxCalculatorScreen(
                                    viewModel = viewModel,
                                    currentWorkspaceName = currentWorkspaceName,
                                    snackbarHostState = snackbarHostState,
                                    scope = scope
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
                                    onPrefillConsumed = { prefillForInvoice = null },
                                    openUnpaidHistoryNonce = openUnpaidInvoicesNonce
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
                                    storageMode = storageMode,
                                    projectId = projectId,
                                    isDarkTheme = settings.isDarkTheme,
                                    onThemeToggle = { enabled ->
                                        AppPreferences.setDarkTheme(prefs, enabled)
                                        onSettingsChange(settings.copy(isDarkTheme = enabled))
                                    },
                                    accentTheme = settings.accentTheme,
                                    onAccentThemeChange = { accent ->
                                        AppPreferences.setAccentTheme(prefs, accent)
                                        AppIconManager.scheduleAccentIcon(accent)
                                        onSettingsChange(settings.copy(accentTheme = accent))
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Theme switched to ${accent.label} • Icon updates when you leave the app")
                                        }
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
                                    stockWarningsEnabled = settings.stockWarningsEnabled,
                                    onStockWarningsToggle = { enabled ->
                                        AppPreferences.setStockWarningsEnabled(prefs, enabled)
                                        onSettingsChange(settings.copy(stockWarningsEnabled = enabled))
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
                                    onSwitchDatabase = onSwitchDatabase,
                                    snackbarHostState = snackbarHostState,
                                    scope = scope
                                )
                            }
                        }
                    }
                }
            }

    if (showAddDialog) {
        MultiItemTransactionDialog(
            profiles = profiles,
            paymentTypes = paymentTypes,
            inventoryList = inventoryList,
            hasReceiptSupport = viewModel.hasReceiptSupport(),
            receiptStorageMode = receiptStorageMode,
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
