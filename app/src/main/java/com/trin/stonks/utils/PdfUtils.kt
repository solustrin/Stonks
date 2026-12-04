package com.trin.stonks.utils

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfUtils {
    fun generateAndShareInvoice(
        context: Context,
        invoiceNumber: String,
        senderName: String,
        senderContact: String,
        clientName: String,
        clientAddress: String,
        clientContact: String,
        notes: String,
        items: List<Triple<String, Int, Double>>,
        discount: Double = 0.0,
        taxPercent: Double = 0.0,
        shareMode: Boolean,
        timestamp: Long = System.currentTimeMillis(),
        currencySymbol: String = "RM",
        status: String = "UNPAID",
        accentColorHex: String = "#059669"
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val leftMargin = 50f
        val rightMargin = 545f
        val footerY = 800f
        val maxContentY = footerY - 40f

        val accentColor = try {
            Color.parseColor(accentColorHex)
        } catch (_: Exception) {
            Color.parseColor("#059669")
        }

        val pdfDocument = PdfDocument()
        try {
            var pageNumber = 1
            var page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas

            // --- PAINTS ---
            val titlePaint = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 28f; color = Color.BLACK }
            val headerPaint = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 12f; color = Color.DKGRAY }
            val textPaint = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL); textSize = 11f; color = Color.BLACK }
            val boldTextPaint = Paint(textPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            val linePaint = Paint().apply { color = Color.LTGRAY; strokeWidth = 1f }
            val accentLinePaint = Paint().apply { color = accentColor; strokeWidth = 2.2f }
            val tableHeaderBgPaint = Paint().apply { color = Color.parseColor("#F8F9FA") }

            val rightAlignText = Paint(textPaint).apply { textAlign = Paint.Align.RIGHT }
            val rightAlignHeader = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }
            val rightAlignBold = Paint(boldTextPaint).apply { textAlign = Paint.Align.RIGHT }
            val redTextPaint = Paint(textPaint).apply { textAlign = Paint.Align.RIGHT; color = Color.parseColor("#D32F2F") }
            val footerPaint = Paint(textPaint).apply { textAlign = Paint.Align.CENTER; color = Color.GRAY }

            var yPos = 60f

            fun drawFooter() {
                canvas.drawLine(leftMargin, footerY - 20f, rightMargin, footerY - 20f, linePaint)
                canvas.drawText("Thank you for your business!", pageWidth / 2f, footerY, footerPaint)
            }

            fun drawTableHeader() {
                canvas.drawRect(leftMargin, yPos - 14f, rightMargin, yPos + 8f, tableHeaderBgPaint)
                canvas.drawText("Description", leftMargin + 8f, yPos, headerPaint)
                canvas.drawText("Qty", 360f, yPos, rightAlignHeader)
                canvas.drawText("Unit Price", 450f, yPos, rightAlignHeader)
                canvas.drawText("Total", rightMargin - 8f, yPos, rightAlignHeader)
                yPos += 25f
            }

            fun wrapTextLines(raw: String, paint: Paint, maxWidth: Float): List<String> {
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) return listOf("")
                val lines = mutableListOf<String>()
                var remaining = trimmed
                while (remaining.isNotEmpty()) {
                    val count = paint.breakText(remaining, true, maxWidth, null)
                    if (count <= 0) break
                    if (count >= remaining.length) {
                        lines.add(remaining.trimEnd())
                        break
                    }
                    val lastSpace = remaining.lastIndexOf(' ', count)
                    val splitAt = if (lastSpace > 0) lastSpace else count
                    lines.add(remaining.substring(0, splitAt).trimEnd())
                    remaining = remaining.substring(splitAt).trimStart()
                }
                return if (lines.isEmpty()) listOf(trimmed) else lines
            }

            fun ensureSpace(neededHeight: Float, repeatTableHeader: Boolean = false) {
                if (yPos + neededHeight > maxContentY) {
                    drawFooter()
                    pdfDocument.finishPage(page)
                    pageNumber += 1
                    page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    yPos = 60f
                    if (repeatTableHeader) {
                        drawTableHeader()
                    }
                }
            }

            // --- HEADER (clean minimalist A4 without top colored bar) ---
            canvas.drawText("INVOICE", leftMargin, yPos, titlePaint)
            if (status.equals("PAID", ignoreCase = true)) {
                val paidBadgeBg = Paint().apply { color = Color.parseColor("#DCFCE7") }
                val paidBadgeText = Paint(boldTextPaint).apply {
                    color = Color.parseColor("#15803D")
                    textSize = 11f
                }
                canvas.drawRoundRect(leftMargin + 130f, yPos - 20f, leftMargin + 186f, yPos - 2f, 6f, 6f, paidBadgeBg)
                canvas.drawText("PAID", leftMargin + 144f, yPos - 7f, paidBadgeText)
            } else {
                val unpaidBadgeBg = Paint().apply { color = Color.parseColor("#FEF3C7") }
                val unpaidBadgeText = Paint(boldTextPaint).apply {
                    color = Color.parseColor("#B45309")
                    textSize = 11f
                }
                canvas.drawRoundRect(leftMargin + 130f, yPos - 20f, leftMargin + 198f, yPos - 2f, 6f, 6f, unpaidBadgeBg)
                canvas.drawText("UNPAID", leftMargin + 142f, yPos - 7f, unpaidBadgeText)
            }

            // Sender Info (Right Aligned)
            canvas.drawText(if (senderName.isNotBlank()) senderName else "STONKS APP", rightMargin, yPos - 12f, rightAlignBold)
            if (senderContact.isNotBlank()) {
                canvas.drawText(senderContact, rightMargin, yPos + 3f, rightAlignText)
            }

            yPos += 30f
            canvas.drawLine(leftMargin, yPos, rightMargin, yPos, accentLinePaint)
            yPos += 25f

            // --- INVOICE DETAILS & BILL TO ---
            val topSectionY = yPos

            // Left Column: Bill To
            canvas.drawText("BILL TO:", leftMargin, yPos, headerPaint)
            var leftY = yPos + 15f
            canvas.drawText(clientName, leftMargin, leftY, boldTextPaint)

            if (clientAddress.isNotBlank()) {
                clientAddress.split("\n", ",").forEach { line ->
                    leftY += 14f
                    canvas.drawText(line.trim(), leftMargin, leftY, textPaint)
                }
            }
            if (clientContact.isNotBlank()) {
                leftY += 14f
                canvas.drawText(clientContact, leftMargin, leftY, textPaint)
            }

            // Right Column: Invoice Details
            val labelAnchor = rightMargin - 90f
            var rightY = topSectionY

            canvas.drawText("Invoice Number:", labelAnchor, rightY, rightAlignHeader)
            canvas.drawText(invoiceNumber, rightMargin, rightY, rightAlignText)
            rightY += 18f

            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp))
            canvas.drawText("Date of Issue:", labelAnchor, rightY, rightAlignHeader)
            canvas.drawText(dateStr, rightMargin, rightY, rightAlignText)

            yPos = maxOf(leftY, rightY) + 40f

            // --- TABLE HEADER ---
            drawTableHeader()

            // --- TABLE ITEMS ---
            var subtotal = 0.0
            val maxDescWidth = 248f
            items.forEach { (name, qty, price) ->
                val wrappedDesc = wrapTextLines(name, textPaint, maxDescWidth)
                val rowExtraHeight = (wrappedDesc.size - 1).coerceAtLeast(0) * 14f
                ensureSpace(32f + rowExtraHeight, repeatTableHeader = true)
                val lineTotal = qty * price
                subtotal += lineTotal

                canvas.drawText(wrappedDesc.first(), leftMargin + 8f, yPos, textPaint)
                canvas.drawText(qty.toString(), 360f, yPos, rightAlignText)
                canvas.drawText("$currencySymbol ${"%.2f".format(price)}", 450f, yPos, rightAlignText)
                canvas.drawText("$currencySymbol ${"%.2f".format(lineTotal)}", rightMargin - 8f, yPos, rightAlignText)

                for (i in 1 until wrappedDesc.size) {
                    yPos += 14f
                    canvas.drawText(wrappedDesc[i], leftMargin + 8f, yPos, textPaint)
                }

                yPos += 10f
                canvas.drawLine(leftMargin, yPos, rightMargin, yPos, linePaint)
                yPos += 18f
            }

            // --- TOTALS & ADJUSTMENTS ---
            val postDiscountTotal = (subtotal - discount).coerceAtLeast(0.0)
            val taxAmountCalc = postDiscountTotal * (taxPercent / 100.0)
            val finalTotalDue = postDiscountTotal + taxAmountCalc

            ensureSpace(90f)
            yPos += 10f
            val totalsLabelX = 410f

            if (discount > 0 || taxPercent > 0) {
                canvas.drawText("Subtotal:", totalsLabelX, yPos, rightAlignHeader)
                canvas.drawText("$currencySymbol ${"%.2f".format(subtotal)}", rightMargin - 8f, yPos, rightAlignText)
                yPos += 18f
            }

            if (discount > 0) {
                canvas.drawText("Discount:", totalsLabelX, yPos, rightAlignHeader)
                canvas.drawText("- $currencySymbol ${"%.2f".format(discount)}", rightMargin - 8f, yPos, redTextPaint)
                yPos += 18f
            }

            if (taxPercent > 0) {
                canvas.drawText("Tax ($taxPercent%):", totalsLabelX, yPos, rightAlignHeader)
                canvas.drawText("+ $currencySymbol ${"%.2f".format(taxAmountCalc)}", rightMargin - 8f, yPos, rightAlignText)
                yPos += 18f
            }

            val totalLabelPaint = Paint(headerPaint).apply { textSize = 16f; textAlign = Paint.Align.RIGHT }
            val totalValuePaint = Paint(titlePaint).apply { textSize = 16f; textAlign = Paint.Align.RIGHT; color = accentColor }

            canvas.drawText("Total Due:", totalsLabelX, yPos, totalLabelPaint)
            canvas.drawText("$currencySymbol ${"%.2f".format(finalTotalDue)}", rightMargin - 8f, yPos, totalValuePaint)

            // --- NOTES & FOOTER ---
            if (notes.isNotBlank()) {
                ensureSpace(70f)
                yPos += 50f
                canvas.drawText("Notes:", leftMargin, yPos, headerPaint)
                yPos += 15f
                val maxNotesWidth = rightMargin - leftMargin
                notes.split("\n").forEach { paragraph ->
                    wrapTextLines(paragraph, textPaint, maxNotesWidth).forEach { line ->
                        ensureSpace(18f)
                        canvas.drawText(line, leftMargin, yPos, textPaint)
                        yPos += 14f
                    }
                }
            }

            drawFooter()
            pdfDocument.finishPage(page)

            // --- SAVE AND SHARE/VIEW ---
            val folder = File(context.cacheDir, "invoices").apply { mkdirs() }
            val file = File(folder, "Invoice_${invoiceNumber}.pdf")
            FileOutputStream(file).use { out ->
                pdfDocument.writeTo(out)
            }

            val uri = FileProvider.getUriForFile(context, "com.trin.stonks.fileprovider", file)

            val intent = if (shareMode) {
                Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            val chooserTitle = if (shareMode) "Share Invoice" else "Preview Invoice"
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } finally {
            pdfDocument.close()
        }
    }
}