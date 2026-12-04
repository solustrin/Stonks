package com.trin.stonks.data

import kotlinx.coroutines.flow.Flow

enum class StorageMode {
    CLOUD,
    LOCAL
}

enum class ReceiptStorageMode {
    LOCAL,
    IMGBB
}

interface StonksRepository {
    val storageMode: StorageMode
    var receiptStorageMode: ReceiptStorageMode
    var imgbbKey: String
    var currentWorkspaceId: String

    fun hasReceiptSupport(): Boolean =
        receiptStorageMode == ReceiptStorageMode.LOCAL || imgbbKey.isNotBlank()

    // Workspaces
    fun getWorkspacesFlow(): Flow<List<Workspace>>
    fun createWorkspace(
        name: String,
        defaultUser: String = "Owner",
        defaultPaymentMethod: String = "Cash"
    ): String
    suspend fun deleteWorkspace(id: String)
    fun updateWorkspaceName(wId: String, name: String)

    // Receipts
    suspend fun uploadReceipt(imageBytes: ByteArray): String?

    // Transactions
    fun getAllTransactions(): Flow<List<Transaction>>
    fun insert(t: Transaction)
    fun update(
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
        receiptUrl: String? = null,
        removeReceipt: Boolean = false
    )
    fun delete(id: String)
    suspend fun updateTransactionsStatusByInvoice(invoiceNumber: String, status: String)
    suspend fun deletePendingTransactionsByInvoice(invoiceNumber: String): List<Transaction>

    // Inventory
    fun getInventoryFlow(): Flow<List<InventoryItem>>
    suspend fun upsertInventoryItem(name: String, price: Double, updatePrice: Boolean = true): String
    suspend fun getInventoryItemIdByName(name: String): String?
    fun adjustStock(itemId: String, adjustment: Int)
    fun addInventoryItem(name: String, price: Double, stock: Int)
    fun updateInventoryItem(id: String, name: String, price: Double, stock: Int)
    fun deleteInventoryItem(id: String)

    // Profiles & Payment Types
    fun getProfiles(): Flow<List<String>>
    fun addProfile(name: String)
    fun deleteProfile(name: String): Boolean

    fun getPaymentTypes(): Flow<List<String>>
    fun addPaymentType(name: String)
    fun deletePaymentType(name: String): Boolean

    // Invoices
    suspend fun peekNextInvoiceNumber(): Int
    suspend fun getAndIncrementInvoiceNumber(): Int
    suspend fun saveInvoiceToCloud(invoice: CloudInvoice)
    suspend fun deleteCloudInvoice(invoiceNumber: String)
    suspend fun updateCloudInvoiceStatus(invoiceNumber: String, status: String)
    fun getCloudInvoicesFlow(): Flow<List<CloudInvoice>>

    // Clients
    fun getClientsFlow(): Flow<List<SavedClient>>
    suspend fun saveClientToCloud(client: SavedClient)
    suspend fun deleteClientFromCloud(clientId: String)

    // Local Backup Utilities (no-op / unsupported in Cloud mode)
    fun exportLocalBackupJson(): String? = null
    fun importLocalBackupJson(json: String): Result<Int> =
        Result.failure(UnsupportedOperationException("Backup import is only available in Local Storage mode"))
}
