package com.trin.stonks.ui.workspace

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trin.stonks.R
import com.trin.stonks.data.AccountingViewModel
import com.trin.stonks.data.StorageMode
import com.trin.stonks.data.Workspace
import com.trin.stonks.ui.components.EmptyStateCard
import com.trin.stonks.ui.components.StonksCard

@Composable
fun WorkspaceSelectionScreen(
    workspaces: List<Workspace>,
    onWorkspaceSelected: (String) -> Unit,
    onWorkspaceCreated: (workspaceId: String, defaultUser: String, defaultPaymentMethod: String) -> Unit,
    viewModel: AccountingViewModel,
    storageMode: StorageMode = StorageMode.CLOUD,
    projectId: String? = null,
    onDisconnectDatabase: (() -> Unit)? = null
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newWorkspaceName by remember { mutableStateOf("") }
    var newDefaultUser by remember { mutableStateOf("") }
    var newDefaultPayment by remember { mutableStateOf("Cash") }
    var searchQuery by remember { mutableStateOf("") }

    var workspaceToEdit by remember { mutableStateOf<Workspace?>(null) }
    var editWorkspaceName by remember { mutableStateOf("") }

    var workspaceToDelete by remember { mutableStateOf<Workspace?>(null) }
    var showDisconnectDialog by remember { mutableStateOf(false) }

    val filteredWorkspaces = remember(workspaces, searchQuery) {
        if (searchQuery.isBlank()) workspaces
        else workspaces.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create New Workspace", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "ws_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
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
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (storageMode == StorageMode.LOCAL) Icons.Default.PhoneAndroid else Icons.Default.Cloud,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (storageMode == StorageMode.LOCAL) {
                                        "Local Device Storage"
                                    } else {
                                        projectId?.takeIf { it.isNotBlank() } ?: "Firebase Cloud"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (onDisconnectDatabase != null) {
                        TextButton(onClick = { showDisconnectDialog = true }) {
                            Icon(
                                Icons.Default.SwapHoriz,
                                contentDescription = "Switch Database",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Switch DB")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Select Workspace",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Each workspace keeps its own transactions, inventory, tax records, clients, and invoices cleanly separated.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (workspaces.size > 4) {
                item(key = "ws_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search workspaces...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            if (workspaces.isEmpty()) {
                item(key = "ws_empty") {
                    Spacer(modifier = Modifier.height(12.dp))
                    EmptyStateCard(
                        icon = Icons.Default.Folder,
                        title = "No workspaces yet",
                        description = "Create your first workspace with a default user and payment method to start tracking sales, stock, and taxes.",
                        actionLabel = "Create First Workspace",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else if (filteredWorkspaces.isEmpty()) {
                item(key = "ws_no_match") {
                    EmptyStateCard(
                        icon = Icons.Default.Search,
                        title = "No matching workspaces",
                        description = "Try a different search term or create a new workspace."
                    )
                }
            } else {
                items(filteredWorkspaces, key = { it.id }) { ws ->
                    WorkspaceListItem(
                        workspace = ws,
                        modifier = Modifier.animateItem(),
                        onClick = { onWorkspaceSelected(ws.id) },
                        onRename = {
                            workspaceToEdit = ws
                            editWorkspaceName = ws.name
                        },
                        onDelete = { workspaceToDelete = ws }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        val wsSuggestions = listOf("Main Shop", "Personal", "Side Business")
        val userSuggestions = listOf("Owner", "Admin", "Staff")
        val paymentSuggestions = listOf("Cash", "DuitNow QR", "Bank Transfer", "Card")
        val canCreate = newWorkspaceName.isNotBlank() &&
            newDefaultUser.isNotBlank() &&
            newDefaultPayment.isNotBlank()

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            title = { Text("New Workspace", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Enter a workspace name along with your default user and payment method so everything is ready for your first transaction.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = newWorkspaceName,
                        onValueChange = { newWorkspaceName = it },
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
                        wsSuggestions.forEach { suggestion ->
                            SuggestionChip(
                                onClick = { newWorkspaceName = suggestion },
                                label = { Text(suggestion) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newDefaultUser,
                        onValueChange = { newDefaultUser = it },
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
                        userSuggestions.forEach { suggestion ->
                            SuggestionChip(
                                onClick = { newDefaultUser = suggestion },
                                label = { Text(suggestion) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newDefaultPayment,
                        onValueChange = { newDefaultPayment = it },
                        label = { Text("Default Payment Method") },
                        placeholder = { Text("e.g., Cash, Card...") },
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
                        paymentSuggestions.forEach { suggestion ->
                            SuggestionChip(
                                onClick = { newDefaultPayment = suggestion },
                                label = { Text(suggestion) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = canCreate,
                    onClick = {
                        if (canCreate) {
                            val cleanName = newWorkspaceName.trim()
                            val cleanUser = newDefaultUser.trim()
                            val cleanPayment = newDefaultPayment.trim()
                            val newId = viewModel.createWorkspace(cleanName, cleanUser, cleanPayment)
                            showCreateDialog = false
                            newWorkspaceName = ""
                            newDefaultUser = ""
                            newDefaultPayment = "Cash"
                            onWorkspaceCreated(newId, cleanUser, cleanPayment)
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (workspaceToEdit != null) {
        AlertDialog(
            onDismissRequest = { workspaceToEdit = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Rename Workspace", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = editWorkspaceName,
                    onValueChange = { editWorkspaceName = it },
                    label = { Text("Workspace Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = editWorkspaceName.isNotBlank(),
                    onClick = {
                        if (editWorkspaceName.isNotBlank() && workspaceToEdit != null) {
                            viewModel.updateWorkspaceName(
                                workspaceToEdit!!.id,
                                editWorkspaceName.trim()
                            )
                            workspaceToEdit = null
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { workspaceToEdit = null }) { Text("Cancel") }
            }
        )
    }

    if (workspaceToDelete != null) {
        AlertDialog(
            onDismissRequest = { workspaceToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete Workspace", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to permanently delete '${workspaceToDelete?.name}' and all its transactions, inventory, clients, and invoices? This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        workspaceToDelete?.let { viewModel.deleteWorkspace(it.id) }
                        workspaceToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { workspaceToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showDisconnectDialog && onDisconnectDatabase != null) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Switch Database", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (storageMode == StorageMode.LOCAL) {
                        "Return to the setup screen to connect a Firebase Cloud database? Your local workspaces and receipts will remain safely stored on this device."
                    } else {
                        "Disconnect from the current Firebase project and return to the setup screen?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDisconnectDialog = false
                        onDisconnectDatabase()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Switch DB")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun WorkspaceListItem(
    workspace: Workspace,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val initial = workspace.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"

    StonksCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = workspace.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Tap to open workspace",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Workspace Options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
