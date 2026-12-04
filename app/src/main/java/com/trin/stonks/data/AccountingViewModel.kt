package com.trin.stonks.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trin.stonks.utils.CalculationUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

data class InventoryStats(
    val item: InventoryItem,
    val totalRevenue: Double,
    val totalCost: Double,
    val netProfit: Double
)

@OptIn(ExperimentalCoroutinesApi::class)
class AccountingViewModel(private val repository: StonksRepository) : ViewModel() {

    val storageMode: StorageMode get() = repository.storageMode

    private val _receiptStorageMode = MutableStateFlow(repository.receiptStorageMode)
    val receiptStorageMode: StateFlow<ReceiptStorageMode> = _receiptStorageMode.asStateFlow()

    private val _currentWorkspaceId = MutableStateFlow("default")
    val currentWorkspaceId: StateFlow<String> = _currentWorkspaceId

    val cloudInvoices: StateFlow<List<CloudInvoice>> = _currentWorkspaceId.flatMapLatest { id ->
        repository.currentWorkspaceId = id
        repository.getCloudInvoicesFlow()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun peekNextInvoiceNumber(): Int = repository.peekNextInvoiceNumber()
    suspend fun getAndIncrementInvoiceNumber(): Int = repository.getAndIncrementInvoiceNumber()

    val workspaces: StateFlow<List<Workspace>> = repository.getWorkspacesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions: StateFlow<List<Transaction>> = _currentWorkspaceId.flatMapLatest { id ->
        repository.currentWorkspaceId = id
        repository.getAllTransactions()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profiles: StateFlow<List<String>> = _currentWorkspaceId.flatMapLatest { id ->
        repository.currentWorkspaceId = id
        repository.getProfiles()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paymentTypes: StateFlow<List<String>> = _currentWorkspaceId.flatMapLatest { id ->
        repository.currentWorkspaceId = id
        repository.getPaymentTypes()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uniqueItemNames: StateFlow<List<String>> = allTransactions.map { list ->
        list.map { it.itemName }.filter { !it.contains(",") }.distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalRevenue: StateFlow<Double> = allTransactions
        .map { list -> list.filter { it.type == "SALE" && it.isPaid }.sumOf { it.amount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalExpenses: StateFlow<Double> = allTransactions
        .map { list -> list.filter { it.type == "EXPENSE" && it.isPaid }.sumOf { it.amount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val netProfit: StateFlow<Double> = combine(totalRevenue, totalExpenses) { r, e -> r - e }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val pendingReceivables: StateFlow<Double> = allTransactions
        .map { list -> list.filter { it.type == "SALE" && it.isPending }.sumOf { it.amount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val pendingInvoiceCount: StateFlow<Int> = allTransactions
        .map { list ->
            val pending = list.filter { it.type == "SALE" && it.isPending }
            pending.map { it.invoiceNumber.ifBlank { it.id } }.distinct().size
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val inventory: StateFlow<List<InventoryItem>> = _currentWorkspaceId.flatMapLatest { id ->
        repository.currentWorkspaceId = id
        repository.getInventoryFlow()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Optimized O(N + M) aggregation by pre-grouping realized (PAID) transactions by lowercase item name
    val inventoryStats: StateFlow<List<InventoryStats>> = combine(inventory, allTransactions) { inv, txs ->
        val txByName = txs.filter { it.isPaid }.groupBy { it.itemName.lowercase(Locale.ROOT) }
        inv.map { stock ->
            val related = txByName[stock.name.lowercase(Locale.ROOT)].orEmpty()
            var rev = 0.0
            var cost = 0.0
            for (tx in related) {
                if (tx.type == "SALE") rev += tx.amount else cost += tx.amount
            }
            InventoryStats(stock, rev, cost, rev - cost)
        }.sortedByDescending { it.netProfit }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addTransactions(
        type: String,
        createdBy: String,
        paymentType: String,
        items: List<Triple<String, Int, Double>>,
        receiptBytes: ByteArray?,
        note: String,
        affectsStock: Boolean,
        customTimestamp: Long? = null,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val receiptUrl = if (receiptBytes != null) {
                    repository.uploadReceipt(receiptBytes)
                } else null

                val batchId = if (items.size > 1) UUID.randomUUID().toString() else ""
                val timestamp = customTimestamp ?: System.currentTimeMillis()

                val resolvedItemIds = mutableMapOf<String, String>()
                if (affectsStock) {
                    val isSale = type == "SALE"
                    items.forEach { (name, _, price) ->
                        val existingId = findInventoryItemId(name)
                        val itemId = existingId ?: repository.upsertInventoryItem(name, price, updatePrice = isSale)
                        resolvedItemIds[name.lowercase(Locale.ROOT)] = itemId
                    }
                }

                items.forEach { (name, qty, unitPrice) ->
                    repository.insert(
                        Transaction(
                            type = type,
                            itemName = name,
                            amount = qty * unitPrice,
                            quantity = qty,
                            unitPrice = unitPrice,
                            createdBy = createdBy,
                            paymentType = paymentType,
                            receiptUrl = receiptUrl,
                            timestamp = timestamp,
                            batchId = batchId,
                            note = note,
                            affectsStock = affectsStock
                        )
                    )
                }

                if (affectsStock) {
                    items.forEach { (name, qty, _) ->
                        val itemId = resolvedItemIds[name.lowercase(Locale.ROOT)] ?: findInventoryItemId(name)
                        if (itemId != null) {
                            val adjustment = CalculationUtils.calculateStockDelta(type, qty)
                            repository.adjustStock(itemId, adjustment)
                        }
                    }
                }

                onComplete(true, null)
            } catch (e: Exception) {
                onComplete(false, e.message)
            }
        }
    }

    private suspend fun findInventoryItemId(name: String): String? {
        return repository.getInventoryItemIdByName(name)
            ?: inventory.value.find { it.name.equals(name, ignoreCase = true) }?.id
    }

    fun updateInventoryItem(id: String, name: String, price: Double, stock: Int) {
        repository.updateInventoryItem(id, name, price, stock)
    }

    fun adjustStock(id: String, delta: Int) {
        if (delta != 0) {
            repository.adjustStock(id, delta)
        }
    }

    fun updateTransaction(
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
        receiptBytes: ByteArray?,
        removeReceipt: Boolean = false
    ) {
        viewModelScope.launch {
            try {
                val oldTx = allTransactions.value.find { it.id == id }
                val receiptUrl = if (receiptBytes != null) {
                    repository.uploadReceipt(receiptBytes)
                } else null
                repository.update(
                    id = id,
                    type = type,
                    name = name,
                    amt = amt,
                    qty = qty,
                    up = up,
                    cb = cb,
                    pt = pt,
                    bid = bid,
                    note = note,
                    affectsStock = affectsStock,
                    receiptUrl = receiptUrl,
                    removeReceipt = removeReceipt
                )

                if (oldTx != null) {
                    val adjustments = CalculationUtils.calculateStockAdjustmentsForEdit(
                        oldItemName = oldTx.itemName,
                        oldType = oldTx.type,
                        oldQty = oldTx.quantity,
                        oldAffectsStock = oldTx.affectsStock,
                        newItemName = name,
                        newType = type,
                        newQty = qty,
                        newAffectsStock = affectsStock
                    )
                    adjustments.forEach { adj ->
                        val existingId = findInventoryItemId(adj.itemName)
                        val targetId = existingId ?: if (affectsStock && adj.itemName.equals(name, ignoreCase = true)) {
                            repository.upsertInventoryItem(name, up, updatePrice = type == "SALE")
                        } else null
                        targetId?.let { repository.adjustStock(it, adj.delta) }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("StonksError", "Failed to update transaction: ${e.message}")
            }
        }
    }

    fun saveCloudInvoice(invoice: CloudInvoice) {
        viewModelScope.launch {
            try {
                repository.saveInvoiceToCloud(invoice)
            } catch (e: Exception) {
                android.util.Log.e("StonksError", "Failed to save invoice: ${e.message}")
            }
        }
    }

    /**
     * Saves an edited CloudInvoice and reconciles any linked PENDING ledger transactions
     * (including reversing and re-applying reserved stock deltas) so Ledger & Stock stay in sync.
     */
    fun updateSavedInvoice(updated: CloudInvoice) {
        viewModelScope.launch {
            try {
                repository.saveInvoiceToCloud(updated)
                val removedPending = repository.deletePendingTransactionsByInvoice(updated.invoiceNumber)
                if (removedPending.isNotEmpty()) {
                    removedPending.forEach { tx ->
                        if (tx.affectsStock) {
                            val reversal = -CalculationUtils.calculateStockDelta(tx.type, tx.quantity)
                            findInventoryItemId(tx.itemName)?.let { repository.adjustStock(it, reversal) }
                        }
                    }
                    val preservedCreator = removedPending.first().createdBy
                    val preservedPayment = removedPending.first().paymentType
                    val preservedDeductStock = removedPending.any { it.affectsStock }
                    insertInvoiceTransactions(
                        invoice = updated,
                        createdBy = preservedCreator,
                        paymentType = preservedPayment,
                        deductStock = preservedDeductStock
                    )
                } else {
                    val txStatus = if (updated.status.equals("PAID", ignoreCase = true)) {
                        Transaction.STATUS_PAID
                    } else {
                        Transaction.STATUS_PENDING
                    }
                    repository.updateTransactionsStatusByInvoice(updated.invoiceNumber, txStatus)
                }
            } catch (e: Exception) {
                android.util.Log.e("StonksError", "Failed to update saved invoice: ${e.message}")
            }
        }
    }

    /**
     * Records an unpaid invoice's line items in the Ledger as PENDING sales so they do not
     * inflate realized profit/tax until marked PAID, while optionally reserving stock once.
     */
    fun recordPendingInvoiceSale(
        invoice: CloudInvoice,
        createdBy: String,
        paymentType: String,
        deductStock: Boolean
    ) {
        viewModelScope.launch {
            try {
                insertInvoiceTransactions(
                    invoice = invoice,
                    createdBy = createdBy,
                    paymentType = paymentType,
                    deductStock = deductStock
                )
            } catch (e: Exception) {
                android.util.Log.e("StonksError", "Failed to record pending invoice sale: ${e.message}")
            }
        }
    }

    private suspend fun insertInvoiceTransactions(
        invoice: CloudInvoice,
        createdBy: String,
        paymentType: String,
        deductStock: Boolean
    ) {
        val items = invoice.items
        if (items.isEmpty()) return
        val subtotal = items.sumOf { it.quantity * it.price }
        val scale = if (subtotal > 0.0 && invoice.totalDue > 0.0) invoice.totalDue / subtotal else 1.0
        val batchId = if (items.size > 1) "inv_${invoice.invoiceNumber}" else ""
        val cleanCreator = createdBy.trim().ifBlank { profiles.value.firstOrNull() ?: "Owner" }
        val cleanPayment = paymentType.trim().ifBlank { paymentTypes.value.firstOrNull() ?: "Invoice" }
        val initialStatus = if (invoice.status.equals("PAID", ignoreCase = true)) {
            Transaction.STATUS_PAID
        } else {
            Transaction.STATUS_PENDING
        }

        val resolvedItemIds = mutableMapOf<String, String>()
        if (deductStock) {
            items.forEach { line ->
                val existingId = findInventoryItemId(line.name)
                val itemId = existingId ?: repository.upsertInventoryItem(line.name, line.price, updatePrice = true)
                resolvedItemIds[line.name.lowercase(Locale.ROOT)] = itemId
            }
        }

        items.forEach { line ->
            val lineAmount = (line.quantity * line.price * scale).coerceAtLeast(0.0)
            repository.insert(
                Transaction(
                    type = "SALE",
                    itemName = line.name,
                    amount = lineAmount,
                    quantity = line.quantity,
                    unitPrice = if (line.quantity > 0) lineAmount / line.quantity else line.price,
                    createdBy = cleanCreator,
                    paymentType = cleanPayment,
                    timestamp = invoice.timestamp,
                    batchId = batchId,
                    note = "Invoice ${invoice.invoiceNumber} • ${invoice.clientName}",
                    affectsStock = deductStock,
                    status = initialStatus,
                    invoiceNumber = invoice.invoiceNumber
                )
            )
        }

        if (deductStock) {
            items.forEach { line ->
                val itemId = resolvedItemIds[line.name.lowercase(Locale.ROOT)] ?: findInventoryItemId(line.name)
                if (itemId != null) {
                    repository.adjustStock(itemId, CalculationUtils.calculateStockDelta("SALE", line.quantity))
                }
            }
        }
    }

    fun updateCloudInvoiceStatus(invoiceNumber: String, status: String) {
        viewModelScope.launch {
            try {
                repository.updateCloudInvoiceStatus(invoiceNumber, status)
                val txStatus = if (status.equals("PAID", ignoreCase = true)) {
                    Transaction.STATUS_PAID
                } else {
                    Transaction.STATUS_PENDING
                }
                repository.updateTransactionsStatusByInvoice(invoiceNumber, txStatus)
            } catch (e: Exception) {
                android.util.Log.e("StonksError", "Failed to update invoice status: ${e.message}")
            }
        }
    }

    fun deleteCloudInvoice(invoiceNumber: String) {
        viewModelScope.launch {
            try {
                repository.deleteCloudInvoice(invoiceNumber)
                val removedPending = repository.deletePendingTransactionsByInvoice(invoiceNumber)
                removedPending.forEach { tx ->
                    if (tx.affectsStock) {
                        val reversal = -CalculationUtils.calculateStockDelta(tx.type, tx.quantity)
                        findInventoryItemId(tx.itemName)?.let { repository.adjustStock(it, reversal) }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("StonksError", "Failed to delete invoice: ${e.message}")
            }
        }
    }

    fun getChartBuckets(
        transactions: List<Transaction>,
        period: ChartPeriod,
        allTimeGrouping: AllTimeGrouping = AllTimeGrouping.MONTH
    ): List<com.trin.stonks.utils.ChartBucket> {
        return CalculationUtils.buildPeriodChartBuckets(
            transactions = transactions,
            period = period,
            allTimeGrouping = allTimeGrouping
        )
    }

    fun getChartData(transactions: List<Transaction>, period: ChartPeriod): List<Triple<String, Double, Int>> {
        return getChartBuckets(transactions, period)
            .map { Triple(it.label, it.netProfit, it.transactionCount) }
    }

    val clients: StateFlow<List<SavedClient>> = _currentWorkspaceId.flatMapLatest { id ->
        repository.currentWorkspaceId = id
        repository.getClientsFlow()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun saveClient(client: SavedClient) {
        try {
            repository.saveClientToCloud(client)
        } catch (e: Exception) {
            android.util.Log.e("StonksError", "Failed to save client: ${e.message}")
        }
    }

    suspend fun deleteClient(clientId: String) {
        try {
            repository.deleteClientFromCloud(clientId)
        } catch (e: Exception) {
            android.util.Log.e("StonksError", "Failed to delete client: ${e.message}")
        }
    }

    fun setWorkspace(id: String) {
        repository.currentWorkspaceId = id
        _currentWorkspaceId.value = id
    }

    fun updateImgbbKey(newKey: String) {
        repository.imgbbKey = newKey.trim()
    }

    fun updateReceiptStorageMode(mode: ReceiptStorageMode) {
        val resolved = if (storageMode == StorageMode.LOCAL) ReceiptStorageMode.LOCAL else mode
        repository.receiptStorageMode = resolved
        _receiptStorageMode.value = resolved
    }

    fun hasImgbbKey(): Boolean = repository.imgbbKey.isNotBlank()
    fun hasReceiptSupport(): Boolean = repository.hasReceiptSupport()

    fun createWorkspace(
        name: String,
        defaultUser: String = "Owner",
        defaultPaymentMethod: String = "Cash"
    ): String = repository.createWorkspace(name, defaultUser, defaultPaymentMethod)

    fun deleteWorkspace(id: String) {
        viewModelScope.launch {
            try {
                repository.deleteWorkspace(id)
            } catch (e: Exception) {
                android.util.Log.e("StonksError", "Failed to delete workspace: ${e.message}")
            }
        }
    }

    fun updateWorkspaceName(wId: String, name: String) = repository.updateWorkspaceName(wId, name)

    fun addProfile(name: String) = repository.addProfile(name)

    fun canDeleteProfile(): Boolean = profiles.value.size > 1

    fun deleteProfile(name: String): Boolean {
        if (profiles.value.size <= 1) return false
        return repository.deleteProfile(name)
    }

    fun addPaymentType(name: String) = repository.addPaymentType(name)

    fun canDeletePaymentType(): Boolean = paymentTypes.value.size > 1

    fun deletePaymentType(name: String): Boolean {
        if (paymentTypes.value.size <= 1) return false
        return repository.deletePaymentType(name)
    }

    fun deductStock(id: String, qty: Int) = repository.adjustStock(id, -kotlin.math.abs(qty))
    fun addInventoryItem(name: String, price: Double, stock: Int) = repository.addInventoryItem(name, price, stock)
    fun deleteInventoryItem(id: String) = repository.deleteInventoryItem(id)

    fun exportLocalBackupJson(): String? = repository.exportLocalBackupJson()
    fun importLocalBackupJson(json: String): Result<Int> = repository.importLocalBackupJson(json)

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            try {
                val tx = allTransactions.value.find { it.id == id }
                repository.delete(id)
                if (tx != null && tx.affectsStock) {
                    val reversal = -CalculationUtils.calculateStockDelta(tx.type, tx.quantity)
                    findInventoryItemId(tx.itemName)?.let { repository.adjustStock(it, reversal) }
                }
            } catch (e: Exception) {
                android.util.Log.e("StonksError", "Failed to delete transaction: ${e.message}")
            }
        }
    }

    fun deleteTransactionBatch(transactions: List<Transaction>) {
        viewModelScope.launch {
            try {
                transactions.forEach { tx ->
                    repository.delete(tx.id)
                    if (tx.affectsStock) {
                        val reversal = -CalculationUtils.calculateStockDelta(tx.type, tx.quantity)
                        findInventoryItemId(tx.itemName)?.let { repository.adjustStock(it, reversal) }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("StonksError", "Failed to delete transaction batch: ${e.message}")
            }
        }
    }
}
