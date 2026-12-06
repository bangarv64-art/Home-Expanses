package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.ExpenseCategory
import com.example.data.HomeExpenseEntity
import com.example.data.MonthlySummary
import com.example.data.PaymentMode
import com.example.data.RentPaymentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Generates a clean, printable A4 PDF monthly statement for Rent, Electricity Meter,
 * Landlord Payments, and Home Expenses using Android's built-in PdfDocument API.
 */
object PdfReportGenerator {
    private const val PAGE_WIDTH = 595 // A4 at 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    suspend fun generateMonthlyReportToFile(
        context: Context,
        summary: MonthlySummary,
        payments: List<RentPaymentEntity>,
        expenses: List<HomeExpenseEntity>,
        landlordName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
            val file = File(dir, "GharHisob_${summary.monthKey}.pdf")
            val doc = buildDocument(summary, payments, expenses, landlordName)
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            file
        }
    }

    suspend fun generateMonthlyReportToUri(
        context: Context,
        destUri: Uri,
        summary: MonthlySummary,
        payments: List<RentPaymentEntity>,
        expenses: List<HomeExpenseEntity>,
        landlordName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = buildDocument(summary, payments, expenses, landlordName)
            context.contentResolver.openOutputStream(destUri)?.use { doc.writeTo(it) }
                ?: error("Cannot open output file")
            doc.close()
        }
    }

    private fun buildDocument(
        summary: MonthlySummary,
        payments: List<RentPaymentEntity>,
        expenses: List<HomeExpenseEntity>,
        landlordName: String
    ): PdfDocument {
        val doc = PdfDocument()
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        var y = MARGIN

        val headerBgPaint = Paint().apply { color = Color.parseColor("#1E3A8A") }
        val cardBgPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 11f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
        }
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (summary.remainingBalance > 0.01) Color.parseColor("#DC2626") else Color.parseColor("#059669")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - MARGIN) {
                drawFooter(canvas, pageNumber, mutedPaint)
                doc.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = doc.startPage(pageInfo)
                canvas = page.canvas
                y = MARGIN
            }
        }

        // Top Banner
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f, 10f, 10f, headerBgPaint)
        canvas.drawText("Ghar Hisob - Monthly Statement", MARGIN + 16f, y + 28f, titlePaint)
        val monthTitle = FormatUtils.formatMonthEnglish(summary.monthKey)
        val landlordInfo = if (landlordName.isNotBlank()) "  |  Landlord: $landlordName" else ""
        canvas.drawText("Period: $monthTitle$landlordInfo", MARGIN + 16f, y + 48f, subtitlePaint)
        y += 84f

        // Section 1: Rent & Electricity Summary
        canvas.drawText("1. Room Rent & Electricity Bill Summary", MARGIN, y, sectionPaint)
        y += 10f
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 146f, 8f, 8f, cardBgPaint)
        y += 22f

        fun drawKeyValue(label: String, value: String, valuePaint: Paint = boldPaint) {
            canvas.drawText(label, MARGIN + 14f, y, labelPaint)
            val w = valuePaint.measureText(value)
            canvas.drawText(value, PAGE_WIDTH - MARGIN - 14f - w, y, valuePaint)
            y += 19f
        }

        drawKeyValue("Base Monthly Room Rent", FormatUtils.formatRupeeAscii(summary.baseRent))
        val prevReadStr = FormatUtils.formatCleanNumber(summary.previousReading)
        val currReadStr = summary.currentReading?.let { FormatUtils.formatCleanNumber(it) } ?: "Not entered"
        drawKeyValue("Meter Reading (Previous -> Current)", "$prevReadStr  ->  $currReadStr")
        drawKeyValue(
            "Electricity (${FormatUtils.formatCleanNumber(summary.unitsConsumed)} units x ${FormatUtils.formatRupeeAscii(summary.ratePerUnit)})",
            FormatUtils.formatRupeeAscii(summary.lightBill)
        )
        drawKeyValue("Previous Pending Balance", FormatUtils.formatRupeeAscii(summary.previousPending))
        canvas.drawLine(MARGIN + 14f, y - 8f, PAGE_WIDTH - MARGIN - 14f, y - 8f, linePaint)
        drawKeyValue("Grand Total Payable", FormatUtils.formatRupeeAscii(summary.totalPayable))
        drawKeyValue("Total Paid to Landlord", FormatUtils.formatRupeeAscii(summary.totalPaid))
        val balanceText = if (summary.remainingBalance > 0.01) {
            "${FormatUtils.formatRupeeAscii(summary.remainingBalance)} (PENDING)"
        } else {
            "Rs. 0 (PAID)"
        }
        drawKeyValue("Remaining Balance", balanceText, statusPaint)
        y += 18f

        // Section 2: Landlord Payments Log
        ensureSpace(70f)
        canvas.drawText("2. Landlord Payment Log (${payments.size})", MARGIN, y, sectionPaint)
        y += 16f
        if (payments.isEmpty()) {
            canvas.drawText("No rent payments recorded for this month.", MARGIN + 6f, y, mutedPaint)
            y += 22f
        } else {
            canvas.drawText("Date", MARGIN + 4f, y, boldPaint)
            canvas.drawText("Mode", MARGIN + 95f, y, boldPaint)
            canvas.drawText("Note / UTR", MARGIN + 175f, y, boldPaint)
            canvas.drawText("Receipt", MARGIN + 390f, y, boldPaint)
            val amtHdr = "Amount"
            canvas.drawText(amtHdr, PAGE_WIDTH - MARGIN - boldPaint.measureText(amtHdr), y, boldPaint)
            y += 6f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
            y += 15f
            payments.forEach { p ->
                ensureSpace(22f)
                canvas.drawText(FormatUtils.formatDate(p.dateMillis), MARGIN + 4f, y, labelPaint)
                canvas.drawText(PaymentMode.fromKey(p.paymentMode).englishLabel, MARGIN + 95f, y, labelPaint)
                val noteTrimmed = if (p.note.length > 34) p.note.take(31) + "..." else p.note.ifBlank { "-" }
                canvas.drawText(noteTrimmed, MARGIN + 175f, y, labelPaint)
                canvas.drawText(if (p.receiptFileName != null) "Attached" else "-", MARGIN + 390f, y, mutedPaint)
                val amtStr = FormatUtils.formatRupeeAscii(p.amountPaid)
                canvas.drawText(amtStr, PAGE_WIDTH - MARGIN - boldPaint.measureText(amtStr), y, boldPaint)
                y += 18f
            }
            y += 10f
        }

        // Section 3: Home Expenses Summary & List
        ensureSpace(70f)
        canvas.drawText(
            "3. Home Expenses (${expenses.size}) - Total: ${FormatUtils.formatRupeeAscii(summary.totalHomeExpenses)}",
            MARGIN,
            y,
            sectionPaint
        )
        y += 16f
        if (expenses.isEmpty()) {
            canvas.drawText("No household expenses recorded for this month.", MARGIN + 6f, y, mutedPaint)
            y += 22f
        } else {
            // Category breakdown line
            val byCategory = expenses.groupBy { ExpenseCategory.fromKey(it.category) }
                .mapValues { (_, list) -> list.sumOf { it.amount } }
                .entries.sortedByDescending { it.value }
            byCategory.forEach { (cat, sum) ->
                ensureSpace(18f)
                canvas.drawText("• ${cat.englishLabel}", MARGIN + 8f, y, labelPaint)
                val amt = FormatUtils.formatRupeeAscii(sum)
                canvas.drawText(amt, MARGIN + 220f, y, boldPaint)
                y += 16f
            }
            y += 8f
            canvas.drawText("Date", MARGIN + 4f, y, boldPaint)
            canvas.drawText("Category", MARGIN + 95f, y, boldPaint)
            canvas.drawText("Note", MARGIN + 190f, y, boldPaint)
            val amtHdr = "Amount"
            canvas.drawText(amtHdr, PAGE_WIDTH - MARGIN - boldPaint.measureText(amtHdr), y, boldPaint)
            y += 6f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
            y += 15f
            expenses.forEach { e ->
                ensureSpace(20f)
                canvas.drawText(FormatUtils.formatDate(e.dateMillis), MARGIN + 4f, y, labelPaint)
                canvas.drawText(ExpenseCategory.fromKey(e.category).englishLabel, MARGIN + 95f, y, labelPaint)
                val noteTrimmed = if (e.note.length > 42) e.note.take(39) + "..." else e.note.ifBlank { "-" }
                canvas.drawText(noteTrimmed, MARGIN + 190f, y, labelPaint)
                val amtStr = FormatUtils.formatRupeeAscii(e.amount)
                canvas.drawText(amtStr, PAGE_WIDTH - MARGIN - boldPaint.measureText(amtStr), y, boldPaint)
                y += 17f
            }
        }

        drawFooter(canvas, pageNumber, mutedPaint)
        doc.finishPage(page)
        return doc
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, paint: Paint) {
        val text = "Generated offline by Ghar Hisob  •  Page $pageNumber"
        canvas.drawText(text, MARGIN, PAGE_HEIGHT - 18f, paint)
    }
}
