package com.trin.stonks

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.FirebaseApp
import com.trin.stonks.data.FirebaseConfig
import com.trin.stonks.data.LocalRepository
import com.trin.stonks.data.ReceiptStorageMode
import com.trin.stonks.data.StorageMode
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.components.StonksWaveLoader
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.utils.AppPreferences
import com.trin.stonks.utils.ConfigManager
import com.trin.stonks.utils.FirebaseInitializer
import com.trin.stonks.utils.JsonParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun StonksLoadingAnimation(
    title: String = "Connecting to your database...",
    subtitle: String = "Verifying access and preparing workspace"
) {
    StonksWaveLoader(title = title, subtitle = subtitle)
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
    var name: String? = null
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = cursor.getString(idx)
            }
        }
    } catch (_: Exception) {
        // Fallback below
    }
    return name ?: uri.lastPathSegment?.substringAfterLast("/") ?: "google-services.json"
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        // Ignore if no browser available
    }
}

@Composable
fun SetupScreen(
    onSetupComplete: (autoSelectWorkspaceId: String?) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val semanticColors = StonksThemeTokens.colors
    val prefs = remember { context.getSharedPreferences(AppPreferences.PREFS_NAME, Context.MODE_PRIVATE) }

    // Check if local DB already contains workspaces
    val existingLocalRepo = remember { LocalRepository.create(context) }
    var hasExistingLocalWorkspaces by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        hasExistingLocalWorkspaces = existingLocalRepo.getWorkspacesFlow().first().isNotEmpty()
    }

    var selectedMode by remember { mutableStateOf(StorageMode.LOCAL) }

    // Local DB initial workspace + defaults
    var localWorkspaceName by remember { mutableStateOf("Main Shop") }
    var localDefaultUser by remember { mutableStateOf("") }
    var localDefaultPayment by remember { mutableStateOf("Cash") }

    // Cloud DB state
    var parsedConfig by remember { mutableStateOf<FirebaseConfig?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var fileParseError by remember { mutableStateOf<String?>(null) }
    var cloudReceiptMode by remember { mutableStateOf(ReceiptStorageMode.LOCAL) }
    var imgbbKey by remember { mutableStateOf("") }
    var showFirebaseGuide by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var loadingTitle by remember { mutableStateOf("Connecting to your database...") }
    var loadingSubtitle by remember { mutableStateOf("Verifying access and preparing workspace") }
    var connectionError by remember { mutableStateOf<String?>(null) }

    fun reportError(message: String) {
        connectionError = message
        onError(message)
        scope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { selectedUri ->
            connectionError = null
            fileParseError = null
            val resolvedName = resolveDisplayName(context, selectedUri)
            try {
                val json = context.contentResolver.openInputStream(selectedUri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: throw Exception("Could not read selected file")

                val config = JsonParser.parseGoogleServicesJson(json)
                if (config != null) {
                    parsedConfig = config
                    fileName = resolvedName
                } else {
                    parsedConfig = null
                    fileName = resolvedName
                    fileParseError = "Invalid google-services.json format. Please download the Android config file from Firebase Project Settings."
                }
            } catch (e: Exception) {
                parsedConfig = null
                fileName = resolvedName
                fileParseError = "Could not read file: ${e.message}"
            }
        }
    }

    fun processLocalSetup() {
        if (!hasExistingLocalWorkspaces) {
            if (localWorkspaceName.isBlank()) {
                reportError("Please enter a workspace name.")
                return
            }
            if (localDefaultUser.isBlank()) {
                reportError("Please enter a default user name.")
                return
            }
            if (localDefaultPayment.isBlank()) {
                reportError("Please enter a default payment method.")
                return
            }
        }

        connectionError = null
        loadingTitle = "Preparing local database..."
        loadingSubtitle = "Setting up private on-device storage & receipts"
        isProcessing = true

        scope.launch {
            try {
                ConfigManager.saveLocalMode(context)
                val autoId = if (!hasExistingLocalWorkspaces) {
                    val cleanUser = localDefaultUser.trim()
                    val cleanPayment = localDefaultPayment.trim()
                    val wsId = existingLocalRepo.createWorkspace(
                        name = localWorkspaceName.trim(),
                        defaultUser = cleanUser,
                        defaultPaymentMethod = cleanPayment
                    )
                    AppPreferences.setLastProfile(prefs, cleanUser)
                    AppPreferences.setLastPaymentType(prefs, cleanPayment)
                    prefs.edit().putString(AppPreferences.KEY_WORKSPACE_ID, wsId).apply()
                    wsId
                } else {
                    null
                }
                delay(320)
                isProcessing = false
                onSetupComplete(autoId)
            } catch (e: Exception) {
                isProcessing = false
                reportError("Could not initialize local database: ${e.message}")
            }
        }
    }

    fun processCloudSetup() {
        val config = parsedConfig
        if (config == null) {
            reportError("Please select a valid google-services.json file first.")
            return
        }
        if (cloudReceiptMode == ReceiptStorageMode.IMGBB && imgbbKey.isBlank()) {
            reportError("Enter your ImgBB API key, or choose Local Device Storage for receipts.")
            return
        }

        connectionError = null
        loadingTitle = "Connecting to Firebase..."
        loadingSubtitle = "Verifying Cloud Firestore access for ${config.projectId}"
        isProcessing = true
        try {
            val firestore = FirebaseInitializer.initializeFirebase(context, config)
            firestore.collection("test").limit(1).get()
                .addOnSuccessListener {
                    ConfigManager.saveConfig(context, config, imgbbKey.trim(), cloudReceiptMode)
                    isProcessing = false
                    onSetupComplete(null)
                }
                .addOnFailureListener { e ->
                    isProcessing = false
                    val projectId = try {
                        FirebaseApp.getInstance("userApp").options.projectId
                    } catch (_: Exception) {
                        config.projectId
                    }
                    android.util.Log.e("SetupError", "Failed for project: $projectId. Error: ${e.message}")
                    reportError("Could not reach Firestore for \"$projectId\": ${e.message ?: "Unknown error"}")
                }
        } catch (e: Exception) {
            isProcessing = false
            reportError("Setup failed: ${e.message}")
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            AnimatedVisibility(
                visible = !isProcessing,
                enter = fadeIn(tween(380)),
                exit = fadeOut(tween(220))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Brand Hero Header
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_show_chart),
                            contentDescription = "STONKS",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Welcome to STONKS",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Choose how to store your business data and receipt photos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    // Storage Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StorageModeCard(
                            title = "Local Storage",
                            subtitle = "Offline • Instant",
                            icon = Icons.Default.PhoneAndroid,
                            selected = selectedMode == StorageMode.LOCAL,
                            onClick = {
                                selectedMode = StorageMode.LOCAL
                                connectionError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        StorageModeCard(
                            title = "Firebase Cloud",
                            subtitle = "Multi-device sync",
                            icon = Icons.Default.Cloud,
                            selected = selectedMode == StorageMode.CLOUD,
                            onClick = {
                                selectedMode = StorageMode.CLOUD
                                connectionError = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    AnimatedContent(
                        targetState = selectedMode,
                        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                        label = "setup_mode_content"
                    ) { mode ->
                        if (mode == StorageMode.LOCAL) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                StonksCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Storage,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Private On-Device Database & Receipts",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Works 100% offline with zero external keys. Receipts are stored privately on your phone, and you can export JSON backups anytime in Settings.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                if (!hasExistingLocalWorkspaces) {
                                    StonksCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                text = "Create Your First Workspace",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Set up a workspace name, default user, and default payment method to get started right away.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            OutlinedTextField(
                                                value = localWorkspaceName,
                                                onValueChange = { localWorkspaceName = it },
                                                label = { Text("Workspace Name") },
                                                placeholder = { Text("e.g., Main Shop") },
                                                leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf("Main Shop", "Personal", "Side Business").forEach { s ->
                                                    SuggestionChip(
                                                        onClick = { localWorkspaceName = s },
                                                        label = { Text(s) }
                                                    )
                                                }
                                            }

                                            OutlinedTextField(
                                                value = localDefaultUser,
                                                onValueChange = { localDefaultUser = it },
                                                label = { Text("Default User") },
                                                placeholder = { Text("e.g., Owner, Alex...") },
                                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf("Owner", "Admin", "Staff").forEach { s ->
                                                    SuggestionChip(
                                                        onClick = { localDefaultUser = s },
                                                        label = { Text(s) }
                                                    )
                                                }
                                            }

                                            OutlinedTextField(
                                                value = localDefaultPayment,
                                                onValueChange = { localDefaultPayment = it },
                                                label = { Text("Default Payment Method") },
                                                placeholder = { Text("e.g., Cash, DuitNow QR...") },
                                                leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf("Cash", "DuitNow QR", "Bank Transfer", "Card").forEach { s ->
                                                    SuggestionChip(
                                                        onClick = { localDefaultPayment = s },
                                                        label = { Text(s) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    StonksCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = semanticColors.profit,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = "Existing Local Data Found",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Your previously saved local workspaces are ready to open immediately.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                val localReady = hasExistingLocalWorkspaces ||
                                    (localWorkspaceName.isNotBlank() && localDefaultUser.isNotBlank() && localDefaultPayment.isNotBlank())

                                Button(
                                    onClick = { processLocalSetup() },
                                    enabled = localReady,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        text = if (hasExistingLocalWorkspaces) "Open Local Database"
                                        else if (localReady) "Create Local Database & Start"
                                        else "Fill Workspace, User & Payment Method",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        } else {
                            // Firebase Cloud Setup
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Step 1: Firebase Config
                                StonksCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                StepNumberBadge(number = "1", completed = parsedConfig != null)
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = "Firebase Database",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                            ) {
                                                Text(
                                                    text = "Required",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Upload the google-services.json file from your Firebase Android app.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Spacer(modifier = Modifier.height(14.dp))

                                        val isFileValid = parsedConfig != null
                                        Surface(
                                            onClick = { filePicker.launch("*/*") },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(14.dp),
                                            color = when {
                                                fileParseError != null -> semanticColors.expenseContainer.copy(alpha = 0.35f)
                                                isFileValid -> semanticColors.profitContainer.copy(alpha = 0.45f)
                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                            },
                                            border = BorderStroke(
                                                width = 1.5.dp,
                                                color = when {
                                                    fileParseError != null -> semanticColors.expense.copy(alpha = 0.7f)
                                                    isFileValid -> semanticColors.profit.copy(alpha = 0.7f)
                                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                                }
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(
                                                            when {
                                                                fileParseError != null -> semanticColors.expense.copy(alpha = 0.14f)
                                                                isFileValid -> semanticColors.profit.copy(alpha = 0.16f)
                                                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = when {
                                                            fileParseError != null -> Icons.Default.ErrorOutline
                                                            isFileValid -> Icons.Default.CheckCircle
                                                            else -> Icons.Default.UploadFile
                                                        },
                                                        contentDescription = "Select JSON",
                                                        tint = when {
                                                            fileParseError != null -> semanticColors.expense
                                                            isFileValid -> semanticColors.profit
                                                            else -> MaterialTheme.colorScheme.primary
                                                        },
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = fileName ?: "Select google-services.json",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = when {
                                                            isFileValid -> "Project: ${parsedConfig?.projectId} • Tap to replace"
                                                            fileParseError != null -> "Tap to choose another file"
                                                            else -> "Tap to browse files on your device"
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (isFileValid) semanticColors.profit else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }

                                        if (fileParseError != null) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = fileParseError!!,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = semanticColors.expense
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { showFirebaseGuide = !showFirebaseGuide }
                                                .padding(vertical = 6.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "How do I get google-services.json?",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Icon(
                                                imageVector = if (showFirebaseGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = showFirebaseGuide,
                                            enter = expandVertically() + fadeIn(),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 8.dp),
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text("1. Open Firebase Console and create (or pick) a project.", style = MaterialTheme.typography.bodySmall)
                                                    Text("2. In Build → Firestore Database, click Create Database.", style = MaterialTheme.typography.bodySmall)
                                                    Text("3. In Project Settings → Add Android App (package: com.trin.stonks).", style = MaterialTheme.typography.bodySmall)
                                                    Text("4. Download google-services.json and select it above.", style = MaterialTheme.typography.bodySmall)
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    OutlinedButton(
                                                        onClick = { openUrl(context, "https://console.firebase.google.com/") },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Open Firebase Console")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Step 2: Receipt Photo Handling
                                StonksCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                StepNumberBadge(
                                                    number = "2",
                                                    completed = cloudReceiptMode == ReceiptStorageMode.LOCAL || imgbbKey.isNotBlank()
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = "Receipt Photo Storage",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Store receipt photos privately on this device (no API key required) or upload them via ImgBB for cross-device viewing.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ReceiptChoiceChip(
                                                title = "On Device",
                                                subtitle = "No key needed",
                                                selected = cloudReceiptMode == ReceiptStorageMode.LOCAL,
                                                onClick = { cloudReceiptMode = ReceiptStorageMode.LOCAL },
                                                modifier = Modifier.weight(1f)
                                            )
                                            ReceiptChoiceChip(
                                                title = "ImgBB Cloud",
                                                subtitle = "Syncs photos",
                                                selected = cloudReceiptMode == ReceiptStorageMode.IMGBB,
                                                onClick = { cloudReceiptMode = ReceiptStorageMode.IMGBB },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = cloudReceiptMode == ReceiptStorageMode.IMGBB,
                                            enter = expandVertically() + fadeIn(),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                                OutlinedTextField(
                                                    value = imgbbKey,
                                                    onValueChange = { imgbbKey = it },
                                                    label = { Text("ImgBB API Key") },
                                                    placeholder = { Text("Paste your ImgBB API key") },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(12.dp),
                                                    trailingIcon = if (imgbbKey.isNotEmpty()) {
                                                        {
                                                            IconButton(onClick = { imgbbKey = "" }) {
                                                                Icon(Icons.Default.Close, contentDescription = "Clear")
                                                            }
                                                        }
                                                    } else null
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 4.dp),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    TextButton(onClick = { openUrl(context, "https://api.imgbb.com/") }) {
                                                        Text("Get a free ImgBB key", fontSize = 12.sp)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.OpenInNew,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = { processCloudSetup() },
                                    enabled = parsedConfig != null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        text = if (parsedConfig != null) "Test & Connect Database" else "Select google-services.json to Continue",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    // Inline connection error banner
                    AnimatedVisibility(visible = connectionError != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = semanticColors.expenseContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, semanticColors.expense.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = semanticColors.expense,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = connectionError ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (selectedMode == StorageMode.CLOUD) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Tip: Check that Cloud Firestore is enabled in Firebase Console and your Firestore rules allow access.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (selectedMode == StorageMode.LOCAL) {
                            "You can switch to Firebase Cloud or export backups anytime in Settings."
                        } else {
                            "Your credentials are stored encrypted on this device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            AnimatedVisibility(
                visible = isProcessing,
                enter = fadeIn(tween(320)),
                exit = fadeOut(tween(220)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                StonksLoadingAnimation(title = loadingTitle, subtitle = loadingSubtitle)
            }
        }
    }
}

@Composable
private fun StorageModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StonksCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
        borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReceiptChoiceChip(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StepNumberBadge(number: String, completed: Boolean) {
    val semanticColors = StonksThemeTokens.colors
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(
                if (completed) semanticColors.profit
                else MaterialTheme.colorScheme.primary
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
}
