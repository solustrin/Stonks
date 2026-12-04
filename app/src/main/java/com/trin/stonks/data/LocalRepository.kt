package com.trin.stonks.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.trin.stonks.utils.AndroidKeystoreDataCipher
import com.trin.stonks.utils.DataCipher
import com.trin.stonks.utils.LocalReceiptStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class LocalWorkspaceData(
    val id: String = "",
    val name: String = "",
    val transactions: List<Transaction> = emptyList(),
    val inventory: List<InventoryItem> = emptyList(),
    val profiles: List<String> = emptyList(),
    val paymentTypes: List<String> = emptyList(),
    val invoices: List<CloudInvoice> = emptyList(),
    val clients: List<SavedClient> = emptyList(),
    val lastInvoiceNumber: Int = 0
)

data class LocalDatabaseSnapshot(
    val version: Int = 1,
    val workspaces: List<LocalWorkspaceData> = emptyList()
)

class LocalRepository(
    private val dbFile: File,
    private val receiptDir: File,
    private val cipher: DataCipher? = null
) : StonksRepository {

    companion object {
        private const val DB_FILE_NAME = "stonks_local_db.json"

        fun create(context: Context): LocalRepository {
            val dbFile = File(context.filesDir, DB_FILE_NAME)
            val receiptDir = LocalReceiptStorage.getReceiptDir(context)
            return LocalRepository(dbFile, receiptDir, AndroidKeystoreDataCipher.getInstance())
        }
    }

    private val lock = Any()
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val _dbState = MutableStateFlow(loadSnapshot())

    override val storageMode: StorageMode = StorageMode.LOCAL
    override var receiptStorageMode: ReceiptStorageMode = ReceiptStorageMode.LOCAL
    override var imgbbKey: String = ""
    override var currentWorkspaceId: String = "default"

    private fun loadSnapshot(): LocalDatabaseSnapshot {
        if (!dbFile.exists()) return LocalDatabaseSnapshot()
        return try {
            val diskBytes = dbFile.readBytes()
            if (diskBytes.isEmpty()) return LocalDatabaseSnapshot()
            val wasPlaintext = cipher != null && !cipher.isEncrypted(diskBytes)
            val plainBytes = cipher?.decryptIfEncrypted(diskBytes) ?: diskBytes
            val raw = String(plainBytes, Charsets.UTF_8)
            if (raw.isBlank()) return LocalDatabaseSnapshot()
            val parsed = gson.fromJson(raw, LocalDatabaseSnapshot::class.java) ?: LocalDatabaseSnapshot()
            // Transparently migrate legacy plaintext DB to AES-256-GCM at rest
            if (wasPlaintext) {
                persistSnapshot(parsed)
            }
            parsed
        } catch (_: Exception) {
            LocalDatabaseSnapshot()
        }
    }

    private fun persistSnapshot(snapshot: LocalDatabaseSnapshot) {
        try {
            dbFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val plainBytes = gson.toJson(snapshot).toByteArray(Charsets.UTF_8)
            val bytesToWrite = cipher?.encrypt(plainBytes) ?: plainBytes
            val tempFile = File(dbFile.parentFile, "${dbFile.name}.tmp")
            tempFile.writeBytes(bytesToWrite)
            if (!tempFile.renameTo(dbFile)) {
                dbFile.writeBytes(bytesToWrite)
                tempFile.delete()
            }
        } catch (_: Exception) {
            // Keep in-memory state intact even if disk write fails transiently
        }
    }

    private fun updateSnapshot(transform: (LocalDatabaseSnapshot) -> LocalDatabaseSnapshot): LocalDatabaseSnapshot {
        return synchronized(lock) {
            val updated = transform(_dbState.value)
            _dbState.value = updated
            persistSnapshot(updated)
            updated
        }
    }

    private fun updateCurrentWorkspace(
        workspaceId: String = currentWorkspaceId,
        transform: (LocalWorkspaceData) -> LocalWorkspaceData
    ) {
        updateSnapshot { snap ->
            val exists = snap.workspaces.any { it.id == workspaceId }
            val nextWorkspaces = if (exists) {
                snap.workspaces.map { ws ->
                    if (ws.id == workspaceId) transform(ws) else ws
                }
            } else {
                snap.workspaces
            }
            snap.copy(workspaces = nextWorkspaces)
        }
    }

    private fun findWorkspace(snap: LocalDatabaseSnapshot, id: String): LocalWorkspaceData? =
        snap.workspaces.find { it.id == id }

    // --- Workspaces ---

    override fun getWorkspacesFlow(): Flow<List<Workspace>> =
        _dbState.map { snap -> snap.workspaces.map { Workspace(it.id, it.name) } }

    override fun createWorkspace(
        name: String,
        defaultUser: String,
        defaultPaymentMethod: String
    ): String {
        val newId = UUID.randomUUID().toString()
        val cleanName = name.trim().ifBlank { "My Workspace" }
        val cleanUser = defaultUser.trim().ifBlank { "Owner" }
        val cleanPayment = defaultPaymentMethod.trim().ifBlank { "Cash" }
        val ws = LocalWorkspaceData(
            id = newId,
            name = cleanName,
            profiles = listOf(cleanUser),
            paymentTypes = listOf(cleanPayment)
        )
        updateSnapshot { snap ->
            snap.copy(workspaces = snap.workspaces + ws)
        }
        return newId
    }

    override suspend fun deleteWorkspace(id: String) {
        val removedReceipts = mutableListOf<String>()
        updateSnapshot { snap ->
            val target = snap.workspaces.find { it.id == id }
            target?.transactions?.mapNotNull { it.receiptUrl }?.let { removedReceipts.addAll(it) }
            snap.copy(workspaces = snap.workspaces.filterNot { it.id == id })
        }
        withContext(Dispatchers.IO) {
            val stillReferenced = _dbState.value.workspaces
                .flatMap { it.transactions }
                .mapNotNull { it.receiptUrl }
                .toSet()
            removedReceipts.distinct().forEach { ref ->
                if (ref !in stillReferenced) {
                    LocalReceiptStorage.deleteReceiptIfLocal(receiptDir, ref)
                }
            }
        }
    }

    override fun updateWorkspaceName(wId: String, name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        updateCurrentWorkspace(wId) { ws -> ws.copy(name = clean) }
    }

    // --- Receipts ---

    override suspend fun uploadReceipt(imageBytes: ByteArray): String? {
        return withContext(Dispatchers.IO) {
            LocalReceiptStorage.saveReceiptBytes(receiptDir, imageBytes, cipher)
        }
    }

    // --- Transactions ---

    override fun getAllTransactions(): Flow<List<Transaction>> {
        val wsId = currentWorkspaceId
        return _dbState.map { snap ->
            findWorkspace(snap, wsId)?.transactions?.sortedByDescending { it.timestamp } ?: emptyList()
        }
    }

    override fun insert(t: Transaction) {
        val withId = if (t.id.isBlank()) t.copy(id = UUID.randomUUID().toString()) else t
        updateCurrentWorkspace { ws ->
            ws.copy(transactions = listOf(withId) + ws.transactions)
        }
    }

    override fun update(
        id: String,
        type: String,
        name: String,
        amt: Double,
        qty: Int,
        up: Double,
        cb: String,
        pt: String,
        bid: String,
        note: String,
        affectsStock: Boolean,
        receiptUrl: String?,
        removeReceipt: Boolean
    ) {
        var oldReceiptToClean: String? = null
        updateCurrentWorkspace { ws ->
            val nextTxs = ws.transactions.map { tx ->
                if (tx.id == id) {
                    val resolvedReceipt = when {
                        receiptUrl != null -> {
                            oldReceiptToClean = tx.receiptUrl
                            receiptUrl
                        }
                        removeReceipt -> {
                            oldReceiptToClean = tx.receiptUrl
                            null
                        }
                        else -> tx.receiptUrl
                    }
                    tx.copy(
                        type = type,
                        itemName = name,
                        amount = amt,
                        quantity = qty,
                        unitPrice = up,
                        createdBy = cb,
                        paymentType = pt,
                        batchId = bid,
                        note = note,
                        affectsStock = affectsStock,
                        receiptUrl = resolvedReceipt
                    )
                } else tx
            }
            ws.copy(transactions = nextTxs)
        }
        cleanupReceiptIfUnreferenced(oldReceiptToClean)
    }

    override fun delete(id: String) {
        var removedReceipt: String? = null
        updateCurrentWorkspace { ws ->
            val target = ws.transactions.find { it.id == id }
            removedReceipt = target?.receiptUrl
            ws.copy(transactions = ws.transactions.filterNot { it.id == id })
        }
        cleanupReceiptIfUnreferenced(removedReceipt)
    }

    override suspend fun updateTransactionsStatusByInvoice(invoiceNumber: String, status: String) {
        if (invoiceNumber.isBlank()) return
        updateCurrentWorkspace { ws ->
            ws.copy(transactions = ws.transactions.map { tx ->
                if (tx.invoiceNumber.equals(invoiceNumber, ignoreCase = true)) {
                    tx.copy(status = status)
                } else tx
            })
        }
    }

    override suspend fun deletePendingTransactionsByInvoice(invoiceNumber: String): List<Transaction> {
        if (invoiceNumber.isBlank()) return emptyList()
        val removed = mutableListOf<Transaction>()
        updateCurrentWorkspace { ws ->
            val (toRemove, toKeep) = ws.transactions.partition { tx ->
                tx.invoiceNumber.equals(invoiceNumber, ignoreCase = true) && tx.isPending
            }
            removed.addAll(toRemove)
            ws.copy(transactions = toKeep)
        }
        return removed
    }

    private fun cleanupReceiptIfUnreferenced(ref: String?) {
        if (ref.isNullOrBlank()) return
        val stillUsed = _dbState.value.workspaces.any { ws ->
            ws.transactions.any { it.receiptUrl == ref }
        }
        if (!stillUsed) {
            LocalReceiptStorage.deleteReceiptIfLocal(receiptDir, ref)
        }
    }

    // --- Inventory ---

    override fun getInventoryFlow(): Flow<List<InventoryItem>> {
        val wsId = currentWorkspaceId
        return _dbState.map { snap ->
            findWorkspace(snap, wsId)?.inventory?.sortedBy { it.name.lowercase() } ?: emptyList()
        }
    }

    override suspend fun upsertInventoryItem(name: String, price: Double, updatePrice: Boolean): String {
        var resolvedId = ""
        updateCurrentWorkspace { ws ->
            val existing = ws.inventory.find { it.name.equals(name, ignoreCase = true) }
            if (existing == null) {
                val newItem = InventoryItem(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    defaultPrice = price,
                    currentStock = 0
                )
                resolvedId = newItem.id
                ws.copy(inventory = ws.inventory + newItem)
            } else {
                resolvedId = existing.id
                if (updatePrice && price > 0.0) {
                    ws.copy(inventory = ws.inventory.map {
                        if (it.id == existing.id) it.copy(defaultPrice = price) else it
                    })
                } else ws
            }
        }
        return resolvedId
    }

    override suspend fun getInventoryItemIdByName(name: String): String? {
        return findWorkspace(_dbState.value, currentWorkspaceId)
            ?.inventory
            ?.find { it.name.equals(name, ignoreCase = true) }
            ?.id
    }

    override fun adjustStock(itemId: String, adjustment: Int) {
        if (adjustment == 0) return
        updateCurrentWorkspace { ws ->
            ws.copy(inventory = ws.inventory.map { item ->
                if (item.id == itemId) item.copy(currentStock = item.currentStock + adjustment) else item
            })
        }
    }

    override fun addInventoryItem(name: String, price: Double, stock: Int) {
        val newItem = InventoryItem(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            defaultPrice = price,
            currentStock = stock
        )
        updateCurrentWorkspace { ws -> ws.copy(inventory = ws.inventory + newItem) }
    }

    override fun updateInventoryItem(id: String, name: String, price: Double, stock: Int) {
        updateCurrentWorkspace { ws ->
            ws.copy(inventory = ws.inventory.map { item ->
                if (item.id == id) item.copy(name = name, defaultPrice = price, currentStock = stock) else item
            })
        }
    }

    override fun deleteInventoryItem(id: String) {
        updateCurrentWorkspace { ws ->
            ws.copy(inventory = ws.inventory.filterNot { it.id == id })
        }
    }

    // --- Profiles & Payment Types (Guarded: cannot delete the last remaining item) ---

    override fun getProfiles(): Flow<List<String>> {
        val wsId = currentWorkspaceId
        return _dbState.map { snap ->
            findWorkspace(snap, wsId)?.profiles?.sortedBy { it.lowercase() } ?: emptyList()
        }
    }

    override fun addProfile(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        updateCurrentWorkspace { ws ->
            if (ws.profiles.any { it.equals(clean, ignoreCase = true) }) ws
            else ws.copy(profiles = ws.profiles + clean)
        }
    }

    override fun deleteProfile(name: String): Boolean {
        var deleted = false
        updateCurrentWorkspace { ws ->
            if (ws.profiles.size <= 1) {
                deleted = false
                ws
            } else {
                val next = ws.profiles.filterNot { it == name }
                deleted = next.size < ws.profiles.size
                ws.copy(profiles = next)
            }
        }
        return deleted
    }

    override fun getPaymentTypes(): Flow<List<String>> {
        val wsId = currentWorkspaceId
        return _dbState.map { snap ->
            findWorkspace(snap, wsId)?.paymentTypes?.sortedBy { it.lowercase() } ?: emptyList()
        }
    }

    override fun addPaymentType(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        updateCurrentWorkspace { ws ->
            if (ws.paymentTypes.any { it.equals(clean, ignoreCase = true) }) ws
            else ws.copy(paymentTypes = ws.paymentTypes + clean)
        }
    }

    override fun deletePaymentType(name: String): Boolean {
        var deleted = false
        updateCurrentWorkspace { ws ->
            if (ws.paymentTypes.size <= 1) {
                deleted = false
                ws
            } else {
                val next = ws.paymentTypes.filterNot { it == name }
                deleted = next.size < ws.paymentTypes.size
                ws.copy(paymentTypes = next)
            }
        }
        return deleted
    }

    // --- Invoices ---

    override suspend fun peekNextInvoiceNumber(): Int {
        val current = findWorkspace(_dbState.value, currentWorkspaceId)?.lastInvoiceNumber ?: 0
        return current + 1
    }

    override suspend fun getAndIncrementInvoiceNumber(): Int {
        var next = 1
        updateCurrentWorkspace { ws ->
            next = ws.lastInvoiceNumber + 1
            ws.copy(lastInvoiceNumber = next)
        }
        return next
    }

    override suspend fun saveInvoiceToCloud(invoice: CloudInvoice) {
        updateCurrentWorkspace { ws ->
            val filtered = ws.invoices.filterNot { it.invoiceNumber == invoice.invoiceNumber }
            ws.copy(invoices = listOf(invoice) + filtered)
        }
    }

    override suspend fun deleteCloudInvoice(invoiceNumber: String) {
        updateCurrentWorkspace { ws ->
            ws.copy(invoices = ws.invoices.filterNot { it.invoiceNumber == invoiceNumber })
        }
    }

    override suspend fun updateCloudInvoiceStatus(invoiceNumber: String, status: String) {
        updateCurrentWorkspace { ws ->
            ws.copy(invoices = ws.invoices.map { inv ->
                if (inv.invoiceNumber == invoiceNumber) inv.copy(status = status) else inv
            })
        }
    }

    override fun getCloudInvoicesFlow(): Flow<List<CloudInvoice>> {
        val wsId = currentWorkspaceId
        return _dbState.map { snap ->
            findWorkspace(snap, wsId)?.invoices?.sortedByDescending { it.timestamp } ?: emptyList()
        }
    }

    // --- Clients ---

    override fun getClientsFlow(): Flow<List<SavedClient>> {
        val wsId = currentWorkspaceId
        return _dbState.map { snap ->
            findWorkspace(snap, wsId)?.clients?.sortedBy { it.name.lowercase() } ?: emptyList()
        }
    }

    override suspend fun saveClientToCloud(client: SavedClient) {
        val resolved = if (client.id.isBlank()) client.copy(id = UUID.randomUUID().toString()) else client
        updateCurrentWorkspace { ws ->
            val filtered = ws.clients.filterNot { it.id == resolved.id }
            ws.copy(clients = filtered + resolved)
        }
    }

    override suspend fun deleteClientFromCloud(clientId: String) {
        updateCurrentWorkspace { ws ->
            ws.copy(clients = ws.clients.filterNot { it.id == clientId })
        }
    }

    // --- Backup / Restore ---

    override fun exportLocalBackupJson(): String = gson.toJson(_dbState.value)

    override fun importLocalBackupJson(json: String): Result<Int> {
        return try {
            val parsed = gson.fromJson(json, LocalDatabaseSnapshot::class.java)
                ?: return Result.failure(IllegalArgumentException("Invalid backup file format"))
            val sanitizedWorkspaces = parsed.workspaces.map { ws ->
                ws.copy(
                    id = ws.id.ifBlank { UUID.randomUUID().toString() },
                    name = ws.name.ifBlank { "Imported Workspace" },
                    profiles = ws.profiles.filter { it.isNotBlank() }.ifEmpty { listOf("Owner") },
                    paymentTypes = ws.paymentTypes.filter { it.isNotBlank() }.ifEmpty { listOf("Cash") }
                )
            }
            updateSnapshot { LocalDatabaseSnapshot(version = parsed.version, workspaces = sanitizedWorkspaces) }
            Result.success(sanitizedWorkspaces.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getDatabaseSizeBytes(): Long = if (dbFile.exists()) dbFile.length() else 0L
}
