package com.trin.stonks.data

import com.google.firebase.firestore.*
import com.trin.stonks.utils.DataCipher
import com.trin.stonks.utils.LocalReceiptStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query
import java.io.File

interface ImgBBService {
    @Multipart
    @POST("1/upload")
    suspend fun uploadImage(@Query("key") apiKey: String, @Part image: MultipartBody.Part): ImgBBResponse
}

data class ImgBBResponse(val data: ImgBBData)
data class ImgBBData(val url: String)
data class Workspace(val id: String = "", val name: String = "")

class CloudRepository(
    private val db: FirebaseFirestore,
    override var imgbbKey: String,
    override var receiptStorageMode: ReceiptStorageMode = if (imgbbKey.isNotBlank()) ReceiptStorageMode.IMGBB else ReceiptStorageMode.LOCAL,
    private val localReceiptDir: File? = null,
    private val receiptCipher: DataCipher? = null
) : StonksRepository {
    override val storageMode: StorageMode = StorageMode.CLOUD

    private val imgBBService = Retrofit.Builder()
        .baseUrl("https://api.imgbb.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ImgBBService::class.java)

    override var currentWorkspaceId: String = "default"

    private fun workspaceRef() = db.collection("workspaces").document(currentWorkspaceId)
    private fun transactionsRef() = workspaceRef().collection("transactions")
    private fun inventoryRef() = workspaceRef().collection("inventory")
    private fun profilesRef() = workspaceRef().collection("profiles")
    private fun paymentTypesRef() = workspaceRef().collection("paymentTypes")
    private fun metadataRef() = workspaceRef().collection("metadata").document("counter")

    // --- Workspace ---
    override fun getWorkspacesFlow(): Flow<List<Workspace>> = callbackFlow {
        val sub = db.collection("workspaces").addSnapshotListener { snap, _ ->
            trySend(snap?.documents?.map { Workspace(it.id, it.getString("name") ?: "Unnamed") } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }

    override fun createWorkspace(
        name: String,
        defaultUser: String,
        defaultPaymentMethod: String
    ): String {
        val docRef = db.collection("workspaces").document()
        val cleanName = name.trim().ifBlank { "My Workspace" }
        val cleanUser = defaultUser.trim().ifBlank { "Owner" }
        val cleanPayment = defaultPaymentMethod.trim().ifBlank { "Cash" }
        docRef.set(mapOf("name" to cleanName))
        docRef.collection("profiles").document(cleanUser).set(mapOf("name" to cleanUser))
        docRef.collection("paymentTypes").document(cleanPayment).set(mapOf("name" to cleanPayment))
        return docRef.id
    }

    override suspend fun deleteWorkspace(id: String) {
        val wsRef = db.collection("workspaces").document(id)
        val subcollections = listOf(
            "transactions",
            "inventory",
            "profiles",
            "paymentTypes",
            "invoices",
            "clients",
            "metadata"
        )
        for (subName in subcollections) {
            val snap = wsRef.collection(subName).get().await()
            val docs = snap.documents
            for (chunk in docs.chunked(450)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
        wsRef.delete().await()
    }

    override fun updateWorkspaceName(wId: String, name: String) {
        db.collection("workspaces").document(wId).update("name", name)
    }

    override suspend fun uploadReceipt(imageBytes: ByteArray): String? {
        if (receiptStorageMode == ReceiptStorageMode.LOCAL && localReceiptDir != null) {
            return withContext(Dispatchers.IO) {
                LocalReceiptStorage.saveReceiptBytes(localReceiptDir, imageBytes, receiptCipher)
            }
        }
        val key = imgbbKey.trim()
        if (key.isBlank()) {
            return if (localReceiptDir != null) {
                withContext(Dispatchers.IO) {
                    LocalReceiptStorage.saveReceiptBytes(localReceiptDir, imageBytes, receiptCipher)
                }
            } else null
        }
        return try {
            val body = MultipartBody.Part.createFormData(
                "image",
                "receipt.jpg",
                imageBytes.toRequestBody("image/jpeg".toMediaType())
            )
            imgBBService.uploadImage(key, body).data.url
        } catch (_: Exception) {
            null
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
        val updates = mutableMapOf<String, Any>(
            "type" to type,
            "itemName" to name,
            "amount" to amt,
            "quantity" to qty,
            "unitPrice" to up,
            "createdBy" to cb,
            "paymentType" to pt,
            "batchId" to bid,
            "note" to note,
            "affectsStock" to affectsStock
        )
        when {
            receiptUrl != null -> updates["receiptUrl"] = receiptUrl
            removeReceipt -> updates["receiptUrl"] = FieldValue.delete()
        }
        transactionsRef().document(id).update(updates)
    }

    override fun updateInventoryItem(id: String, name: String, price: Double, stock: Int) {
        inventoryRef().document(id).update(
            mapOf(
                "name" to name,
                "defaultPrice" to price,
                "currentStock" to stock
            )
        )
    }

    override suspend fun peekNextInvoiceNumber(): Int {
        return try {
            val snap = metadataRef().get().await()
            val current = snap.getLong("lastInvoiceNumber") ?: 0L
            (current + 1).toInt()
        } catch (_: Exception) {
            1
        }
    }

    override suspend fun getAndIncrementInvoiceNumber(): Int {
        return try {
            db.runTransaction<Int> { transaction ->
                val snap = transaction.get(metadataRef())
                val current = snap.getLong("lastInvoiceNumber") ?: 0L
                val next = current + 1
                transaction.set(metadataRef(), mapOf("lastInvoiceNumber" to next))
                next.toInt()
            }.await()
        } catch (_: Exception) {
            1
        }
    }

    // ============================================================
    // INVOICES (Cloud sync)
    // ============================================================
    override suspend fun saveInvoiceToCloud(invoice: CloudInvoice) {
        db.collection("workspaces")
            .document(currentWorkspaceId)
            .collection("invoices")
            .document(invoice.invoiceNumber)
            .set(invoice)
            .await()
    }

    override suspend fun deleteCloudInvoice(invoiceNumber: String) {
        db.collection("workspaces")
            .document(currentWorkspaceId)
            .collection("invoices")
            .document(invoiceNumber)
            .delete()
            .await()
    }

    override suspend fun updateCloudInvoiceStatus(invoiceNumber: String, status: String) {
        db.collection("workspaces")
            .document(currentWorkspaceId)
            .collection("invoices")
            .document(invoiceNumber)
            .update("status", status)
            .await()
    }

    override fun getCloudInvoicesFlow(): Flow<List<CloudInvoice>> = callbackFlow {
        val sub = db.collection("workspaces")
            .document(currentWorkspaceId)
            .collection("invoices")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    trySend(snap.documents.mapNotNull { it.toObject(CloudInvoice::class.java) })
                }
            }
        awaitClose { sub.remove() }
    }

    // ============================================================
    // CLIENTS (Cloud sync)
    // ============================================================
    private fun clientsRef() = workspaceRef().collection("clients")

    override fun getClientsFlow(): Flow<List<SavedClient>> = callbackFlow {
        val sub = clientsRef().orderBy("name").addSnapshotListener { snap, _ ->
            trySend(snap?.documents?.mapNotNull {
                it.toObject(SavedClient::class.java)?.copy(id = it.id)
            } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }

    override suspend fun saveClientToCloud(client: SavedClient) {
        val docRef = if (client.id.isNotBlank()) {
            clientsRef().document(client.id)
        } else {
            clientsRef().document()
        }
        val data = mapOf(
            "name" to client.name,
            "contact" to client.contact,
            "address" to client.address
        )
        docRef.set(data).await()
    }

    override suspend fun deleteClientFromCloud(clientId: String) {
        clientsRef().document(clientId).delete().await()
    }

    // ============================================================
    // TRANSACTIONS & INVENTORY
    // ============================================================
    override fun getAllTransactions(): Flow<List<Transaction>> = callbackFlow {
        val sub = transactionsRef()
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    trySend(snap.documents.map { doc ->
                        Transaction(
                            doc.id,
                            doc.getString("type") ?: "SALE",
                            doc.getString("itemName") ?: "",
                            doc.getDouble("amount") ?: 0.0,
                            (doc.getLong("quantity") ?: 1L).toInt(),
                            doc.getDouble("unitPrice") ?: 0.0,
                            doc.getString("createdBy") ?: "Anonymous",
                            doc.getString("paymentType") ?: "Cash",
                            doc.getString("receiptUrl"),
                            doc.getLong("timestamp") ?: 0L,
                            doc.getString("batchId") ?: "",
                            doc.getString("note") ?: "",
                            doc.getBoolean("affectsStock") ?: false,
                            doc.getString("status") ?: Transaction.STATUS_PAID,
                            doc.getString("invoiceNumber") ?: ""
                        )
                    })
                }
            }
        awaitClose { sub.remove() }
    }

    override fun insert(t: Transaction) {
        transactionsRef().add(t)
    }

    override fun delete(id: String) {
        transactionsRef().document(id).delete()
    }

    override suspend fun updateTransactionsStatusByInvoice(invoiceNumber: String, status: String) {
        if (invoiceNumber.isBlank()) return
        val snap = transactionsRef().whereEqualTo("invoiceNumber", invoiceNumber).get().await()
        if (snap.isEmpty) return
        val batch = db.batch()
        snap.documents.forEach { doc -> batch.update(doc.reference, "status", status) }
        batch.commit().await()
    }

    override suspend fun deletePendingTransactionsByInvoice(invoiceNumber: String): List<Transaction> {
        if (invoiceNumber.isBlank()) return emptyList()
        val snap = transactionsRef().whereEqualTo("invoiceNumber", invoiceNumber).get().await()
        val pendingDocs = snap.documents.filter {
            (it.getString("status") ?: Transaction.STATUS_PAID).equals(Transaction.STATUS_PENDING, ignoreCase = true)
        }
        if (pendingDocs.isEmpty()) return emptyList()
        val removed = pendingDocs.map { doc ->
            Transaction(
                id = doc.id,
                type = doc.getString("type") ?: "SALE",
                itemName = doc.getString("itemName") ?: "",
                amount = doc.getDouble("amount") ?: 0.0,
                quantity = doc.getLong("quantity")?.toInt() ?: 1,
                unitPrice = doc.getDouble("unitPrice") ?: 0.0,
                createdBy = doc.getString("createdBy") ?: "Owner",
                paymentType = doc.getString("paymentType") ?: "Cash",
                receiptUrl = doc.getString("receiptUrl"),
                timestamp = doc.getLong("timestamp") ?: 0L,
                batchId = doc.getString("batchId") ?: "",
                note = doc.getString("note") ?: "",
                affectsStock = doc.getBoolean("affectsStock") ?: false,
                status = Transaction.STATUS_PENDING,
                invoiceNumber = invoiceNumber
            )
        }
        val batch = db.batch()
        pendingDocs.forEach { doc -> batch.delete(doc.reference) }
        batch.commit().await()
        return removed
    }

    override fun getInventoryFlow(): Flow<List<InventoryItem>> = callbackFlow {
        val sub = inventoryRef().orderBy("name").addSnapshotListener { snap, _ ->
            if (snap != null) {
                trySend(snap.documents.map {
                    InventoryItem(
                        it.id,
                        it.getString("name") ?: "",
                        it.getDouble("defaultPrice") ?: 0.0,
                        it.getLong("currentStock")?.toInt() ?: 0
                    )
                })
            }
        }
        awaitClose { sub.remove() }
    }

    override suspend fun upsertInventoryItem(name: String, price: Double, updatePrice: Boolean): String {
        val snap = inventoryRef().whereEqualTo("name", name).get().await()
        return if (snap.isEmpty) {
            val docRef = inventoryRef().document()
            docRef.set(mapOf("name" to name, "defaultPrice" to price, "currentStock" to 0)).await()
            docRef.id
        } else {
            val doc = snap.documents.first()
            if (updatePrice && price > 0.0) {
                doc.reference.update("defaultPrice", price)
            }
            doc.id
        }
    }

    override suspend fun getInventoryItemIdByName(name: String): String? {
        val snap = inventoryRef().whereEqualTo("name", name).get().await()
        return snap.documents.firstOrNull()?.id
    }

    override fun adjustStock(itemId: String, adjustment: Int) {
        inventoryRef().document(itemId).update("currentStock", FieldValue.increment(adjustment.toLong()))
    }

    override fun addInventoryItem(name: String, price: Double, stock: Int) {
        inventoryRef().add(mapOf("name" to name, "defaultPrice" to price, "currentStock" to stock))
    }

    override fun deleteInventoryItem(id: String) {
        inventoryRef().document(id).delete()
    }

    override fun getProfiles(): Flow<List<String>> = callbackFlow {
        val sub = profilesRef().orderBy("name").addSnapshotListener { snap, _ ->
            trySend(snap?.documents?.mapNotNull { it.getString("name") } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }

    override fun addProfile(name: String) {
        val clean = name.trim()
        if (clean.isNotBlank()) {
            profilesRef().document(clean).set(mapOf("name" to clean))
        }
    }

    override fun deleteProfile(name: String): Boolean {
        val clean = name.trim()
        if (clean.isBlank()) return false
        profilesRef().document(clean).delete()
        return true
    }

    override fun getPaymentTypes(): Flow<List<String>> = callbackFlow {
        val sub = paymentTypesRef().orderBy("name").addSnapshotListener { snap, _ ->
            trySend(snap?.documents?.mapNotNull { it.getString("name") } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }

    override fun addPaymentType(name: String) {
        val clean = name.trim()
        if (clean.isNotBlank()) {
            paymentTypesRef().document(clean).set(mapOf("name" to clean))
        }
    }

    override fun deletePaymentType(name: String): Boolean {
        val clean = name.trim()
        if (clean.isBlank()) return false
        paymentTypesRef().document(clean).delete()
        return true
    }
}
