package com.example.hisab

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.HisabCustomerEntity
import com.example.data.model.HisabTransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * 100% offline PDF Account Statement generator using Android's native PdfDocument API.
 * Produces clean, paginated A4 statements branded for Aura Player • My Hisab.
 */
object HisabPdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val FOOTER_Y = 816f

    suspend fun generateCustomerStatementPdf(
        context: Context,
        customer: HisabCustomerEntity,
        transactionsChronological: List<HisabTransactionEntity>
    ): File = withContext(Dispatchers.IO) {
        val summary = HisabLedgerCalculator.computeCustomerSummary(customer, transactionsChronological)
        val document = PdfDocument()

        val headerBgPaint = Paint().apply { color = Color.rgb(12, 22, 42) }
        val accentPaint = Paint().apply { color = Color.rgb(0, 188, 212) }
        val cardBgPaint = Paint().apply { color = Color.rgb(244, 247, 252) }
        val tableHeaderBgPaint = Paint().apply { color = Color.rgb(22, 34, 58) }
        val rowAltPaint = Paint().apply { color = Color.rgb(248, 250, 253) }
        val dividerPaint = Paint().apply {
            color = Color.rgb(215, 222, 232)
            strokeWidth = 0.8f
        }

        val brandTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val brandSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(160, 230, 245)
            textSize = 10f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(95, 108, 128)
            textSize = 9.5f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 28, 42)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableHeadTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 38, 52)
            textSize = 9.2f
        }
        val receivedTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 138, 86)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val givenTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(204, 46, 74)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 130, 145)
            textSize = 8.5f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        fun drawFooter(pNum: Int) {
            canvas.drawLine(MARGIN, FOOTER_Y - 12f, PAGE_WIDTH - MARGIN, FOOTER_Y - 12f, dividerPaint)
            canvas.drawText(
                "Generated offline by Aura Player • My Hisab Ledger",
                MARGIN,
                FOOTER_Y,
                footerPaint
            )
            val pageStr = "Page $pNum"
            canvas.drawText(pageStr, PAGE_WIDTH - MARGIN - footerPaint.measureText(pageStr), FOOTER_Y, footerPaint)
        }

        fun drawTableHeader(topY: Float): Float {
            canvas.drawRect(MARGIN, topY, PAGE_WIDTH - MARGIN, topY + 22f, tableHeaderBgPaint)
            canvas.drawText("Date & Time", MARGIN + 6f, topY + 14f, tableHeadTextPaint)
            canvas.drawText("Description", MARGIN + 128f, topY + 14f, tableHeadTextPaint)
            canvas.drawText("Given (₹)", MARGIN + 305f, topY + 14f, tableHeadTextPaint)
            canvas.drawText("Received (₹)", MARGIN + 382f, topY + 14f, tableHeadTextPaint)
            canvas.drawText("Balance", MARGIN + 462f, topY + 14f, tableHeadTextPaint)
            return topY + 24f
        }

        // Top Banner
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 76f, headerBgPaint)
        canvas.drawRect(0f, 72f, PAGE_WIDTH.toFloat(), 76f, accentPaint)
        canvas.drawText("Aura Player • My Hisab", MARGIN, 34f, brandTitlePaint)
        canvas.drawText("ACCOUNT STATEMENT", MARGIN, 52f, brandSubPaint)
        val genDate = "Generated: ${HisabLedgerCalculator.formatDateTime(System.currentTimeMillis())}"
        canvas.drawText(genDate, PAGE_WIDTH - MARGIN - brandSubPaint.measureText(genDate), 52f, brandSubPaint)

        // Customer Details Box
        var cursorY = 92f
        canvas.drawRoundRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 74f, 8f, 8f, cardBgPaint)
        canvas.drawText("CUSTOMER / PARTY", MARGIN + 12f, cursorY + 18f, labelPaint)
        canvas.drawText(customer.name.take(36), MARGIN + 12f, cursorY + 34f, valuePaint)
        canvas.drawText("Phone: ${customer.phone}", MARGIN + 12f, cursorY + 50f, rowTextPaint)
        if (customer.address.isNotBlank()) {
            canvas.drawText("Address: ${customer.address.take(44)}", MARGIN + 12f, cursorY + 64f, rowTextPaint)
        }

        val rightColX = PAGE_WIDTH / 2f + 16f
        val typeLabel = if (customer.customerType == HisabCustomerEntity.TYPE_SUPPLIER) "Supplier" else "Customer"
        canvas.drawText("ACCOUNT INFO", rightColX, cursorY + 18f, labelPaint)
        canvas.drawText("$typeLabel • ${customer.category}", rightColX, cursorY + 34f, valuePaint)
        val openingStr = when {
            customer.openingBalancePaise > 0L -> "${HisabLedgerCalculator.formatRupees(customer.openingBalancePaise)} (Receivable)"
            customer.openingBalancePaise < 0L -> "${HisabLedgerCalculator.formatRupees(abs(customer.openingBalancePaise))} (Payable)"
            else -> "₹0"
        }
        canvas.drawText("Opening Balance: $openingStr", rightColX, cursorY + 50f, rowTextPaint)
        canvas.drawText("Total Entries: ${transactionsChronological.size}", rightColX, cursorY + 64f, rowTextPaint)

        // Totals Summary Box
        cursorY += 86f
        canvas.drawRoundRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 56f, 8f, 8f, cardBgPaint)
        val colWidth = (PAGE_WIDTH - 2 * MARGIN) / 3f

        canvas.drawText("TOTAL GIVEN", MARGIN + 12f, cursorY + 18f, labelPaint)
        canvas.drawText(HisabLedgerCalculator.formatRupees(summary.totalGivenPaise), MARGIN + 12f, cursorY + 38f, givenTextPaint.apply { textSize = 13f })
        givenTextPaint.textSize = 9.5f

        canvas.drawText("TOTAL RECEIVED", MARGIN + colWidth + 12f, cursorY + 18f, labelPaint)
        canvas.drawText(HisabLedgerCalculator.formatRupees(summary.totalReceivedPaise), MARGIN + colWidth + 12f, cursorY + 38f, receivedTextPaint.apply { textSize = 13f })
        receivedTextPaint.textSize = 9.5f

        val netLabel = when {
            summary.netBalancePaise > 0L -> "NET RECEIVABLE"
            summary.netBalancePaise < 0L -> "NET PAYABLE"
            else -> "NET BALANCE"
        }
        val netPaint = when {
            summary.netBalancePaise > 0L -> givenTextPaint
            summary.netBalancePaise < 0L -> receivedTextPaint
            else -> valuePaint
        }
        canvas.drawText(netLabel, MARGIN + colWidth * 2f + 12f, cursorY + 18f, labelPaint)
        val oldSize = netPaint.textSize
        netPaint.textSize = 13f
        canvas.drawText(HisabLedgerCalculator.formatRupees(abs(summary.netBalancePaise)), MARGIN + colWidth * 2f + 12f, cursorY + 38f, netPaint)
        netPaint.textSize = oldSize

        // Ledger Table
        cursorY += 72f
        cursorY = drawTableHeader(cursorY)

        var runningBalance = customer.openingBalancePaise
        if (customer.openingBalancePaise != 0L) {
            canvas.drawRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 20f, rowAltPaint)
            canvas.drawText(HisabLedgerCalculator.formatDateOnly(customer.createdAt), MARGIN + 6f, cursorY + 13f, rowTextPaint)
            canvas.drawText("Opening Balance", MARGIN + 128f, cursorY + 13f, rowTextPaint)
            if (customer.openingBalancePaise > 0L) {
                canvas.drawText(HisabLedgerCalculator.formatRupees(customer.openingBalancePaise), MARGIN + 305f, cursorY + 13f, givenTextPaint)
            } else {
                canvas.drawText(HisabLedgerCalculator.formatRupees(abs(customer.openingBalancePaise)), MARGIN + 382f, cursorY + 13f, receivedTextPaint)
            }
            canvas.drawText(HisabLedgerCalculator.formatRupees(runningBalance, includeSign = true), MARGIN + 462f, cursorY + 13f, rowTextPaint)
            cursorY += 20f
        }

        if (transactionsChronological.isEmpty()) {
            canvas.drawText("No transactions recorded yet.", MARGIN + 10f, cursorY + 18f, labelPaint)
            cursorY += 28f
        } else {
            transactionsChronological.forEachIndexed { idx, tx ->
                if (cursorY > FOOTER_Y - 36f) {
                    drawFooter(pageNumber)
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    cursorY = drawTableHeader(MARGIN)
                }

                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 22f, rowAltPaint)
                }
                if (tx.type == HisabTransactionEntity.TYPE_GIVEN) {
                    runningBalance += tx.amountPaise
                } else {
                    runningBalance -= tx.amountPaise
                }

                canvas.drawText(HisabLedgerCalculator.formatDateTime(tx.timestamp).take(21), MARGIN + 6f, cursorY + 14f, rowTextPaint)
                val desc = tx.description.trim().ifEmpty {
                    if (tx.type == HisabTransactionEntity.TYPE_RECEIVED) "Payment Received" else "Payment Given"
                }
                canvas.drawText(desc.take(28), MARGIN + 128f, cursorY + 14f, rowTextPaint)

                if (tx.type == HisabTransactionEntity.TYPE_GIVEN) {
                    canvas.drawText(HisabLedgerCalculator.formatRupees(tx.amountPaise), MARGIN + 305f, cursorY + 14f, givenTextPaint)
                    canvas.drawText("-", MARGIN + 382f, cursorY + 14f, labelPaint)
                } else {
                    canvas.drawText("-", MARGIN + 305f, cursorY + 14f, labelPaint)
                    canvas.drawText(HisabLedgerCalculator.formatRupees(tx.amountPaise), MARGIN + 382f, cursorY + 14f, receivedTextPaint)
                }
                canvas.drawText(HisabLedgerCalculator.formatRupees(runningBalance, includeSign = true), MARGIN + 462f, cursorY + 14f, rowTextPaint)
                canvas.drawLine(MARGIN, cursorY + 22f, PAGE_WIDTH - MARGIN, cursorY + 22f, dividerPaint)
                cursorY += 22f
            }
        }

        drawFooter(pageNumber)
        document.finishPage(page)

        val safeCustomer = customer.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifEmpty { "Customer" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val pdfDir = File(context.cacheDir, "hisab_pdfs").apply { mkdirs() }
        val outFile = File(pdfDir, "MyHisab_${safeCustomer}_$stamp.pdf")

        FileOutputStream(outFile).use { fos ->
            document.writeTo(fos)
        }
        document.close()
        outFile
    }

    /**
     * Copies a generated PDF statement into Downloads (API 29+ via MediaStore, zero permission)
     * or app Documents folder (API 24-28), returning a human-readable saved location.
     */
    suspend fun savePdfToDevice(context: Context, pdfFile: File): String = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, pdfFile.name)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AuraPlayer")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    pdfFile.inputStream().use { input -> input.copyTo(out) }
                }
                return@withContext "Downloads/AuraPlayer/${pdfFile.name}"
            }
        }
        val docsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val destDir = File(docsDir, "MyHisab").apply { mkdirs() }
        val dest = File(destDir, pdfFile.name)
        pdfFile.copyTo(dest, overwrite = true)
        "Documents/MyHisab/${dest.name}"
    }
}
