package com.trin.stonks.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.trin.stonks.data.InventoryStats
import com.trin.stonks.data.Transaction
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExportUtils {
    fun buildTransactionsCsv(transactions: List<Transaction>): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Item,Quantity,Unit Price,Total Amount,Created By,Payment Type,Batch ID,Affects Stock,Note,Receipt URL")
        transactions.forEach { tx ->
            val fields = listOf(
                dateFormat.format(Date(tx.timestamp)),
                tx.type,
                tx.itemName,
                tx.quantity.toString(),
                String.format(Locale.US, "%.2f", tx.unitPrice),
                String.format(Locale.US, "%.2f", tx.amount),
                tx.createdBy,
                tx.paymentType,
                tx.batchId,
                tx.affectsStock.toString(),
                tx.note,
                tx.receiptUrl.orEmpty()
            )
            sb.appendLine(fields.joinToString(",") { escapeCsvField(it) })
        }
        return sb.toString()
    }

    internal fun escapeCsvField(value: String): String {
        val needsQuoting = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuoting) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun exportAndShareTransactionsCsv(
        context: Context,
        workspaceName: String,
        transactions: List<Transaction>
    ) {
        val safeName = workspaceName.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "workspace" }
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val folder = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(folder, "Stonks_${safeName}_${dateStamp}.csv")
        file.writeText(buildTransactionsCsv(transactions), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "com.trin.stonks.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Stonks Transactions - $workspaceName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Transactions CSV"))
    }

    fun buildInventoryCsv(statsList: List<InventoryStats>): String {
        val sb = StringBuilder()
        sb.appendLine("Item Name,Unit Price,Current Stock,Stock Value,Total Cost,Total Revenue,Net Profit")
        statsList.forEach { stat ->
            val item = stat.item
            val stockValue = item.currentStock * item.defaultPrice
            val fields = listOf(
                item.name,
                String.format(Locale.US, "%.2f", item.defaultPrice),
                item.currentStock.toString(),
                String.format(Locale.US, "%.2f", stockValue),
                String.format(Locale.US, "%.2f", stat.totalCost),
                String.format(Locale.US, "%.2f", stat.totalRevenue),
                String.format(Locale.US, "%.2f", stat.netProfit)
            )
            sb.appendLine(fields.joinToString(",") { escapeCsvField(it) })
        }
        return sb.toString()
    }

    fun exportAndShareInventoryCsv(
        context: Context,
        workspaceName: String,
        statsList: List<InventoryStats>
    ) {
        val safeName = workspaceName.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "workspace" }
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val folder = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(folder, "Stonks_Inventory_${safeName}_${dateStamp}.csv")
        file.writeText(buildInventoryCsv(statsList), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "com.trin.stonks.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Stonks Inventory - $workspaceName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Inventory CSV"))
    }
}
