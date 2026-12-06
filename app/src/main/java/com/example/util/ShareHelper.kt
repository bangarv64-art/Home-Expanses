package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.MonthlySummary
import com.example.data.PaymentMode
import com.example.data.RentPaymentEntity
import java.io.File

object ShareHelper {
    fun buildWhatsAppReceiptText(
        summary: MonthlySummary,
        payments: List<RentPaymentEntity>,
        landlordName: String,
        language: AppLanguage = AppLanguage.MARATHI
    ): String {
        val s = stringsFor(language)
        val monthLabel = FormatUtils.formatMonthLocalized(summary.monthKey, s)
        val prevR = FormatUtils.formatCleanNumber(summary.previousReading)
        val currR = summary.currentReading?.let { FormatUtils.formatCleanNumber(it) } ?: "-"
        val units = FormatUtils.formatCleanNumber(summary.unitsConsumed)
        val rate = FormatUtils.formatRupee(summary.ratePerUnit)
        val namePart = if (landlordName.isNotBlank()) " $landlordName" else ""

        val sb = StringBuilder()
        when (language) {
            AppLanguage.MARATHI -> {
                sb.append("नमस्कार$namePart 🙏\n")
                sb.append("*रूम रेंट आणि लाईट बिल हिशोब*\n")
                sb.append("📅 महिना: *$monthLabel*\n")
                sb.append("━━━━━━━━━━━━━━\n")
                sb.append("🏠 रूम भाडे: *${FormatUtils.formatRupee(summary.baseRent)}*\n")
                sb.append("⚡ मीटर रिडिंग: $prevR → $currR\n")
                sb.append("🔢 एकूण युनिट्स: $units × $rate\n")
                sb.append("💡 लाईट बिल: *${FormatUtils.formatRupee(summary.lightBill)}*\n")
                if (summary.previousPending > 0.01) {
                    sb.append("↩️ मागील बाकी: *${FormatUtils.formatRupee(summary.previousPending)}*\n")
                }
                sb.append("━━━━━━━━━━━━━━\n")
                sb.append("🧾 एकूण देय: *${FormatUtils.formatRupee(summary.totalPayable)}*\n")
                sb.append("✅ दिलेले पैसे: *${FormatUtils.formatRupee(summary.totalPaid)}*\n")
                if (summary.remainingBalance > 0.01) {
                    sb.append("⏳ बाकी रक्कम: *${FormatUtils.formatRupee(summary.remainingBalance)}*\n")
                } else {
                    sb.append("🎉 स्थिती: *पूर्ण भरले (PAID)*\n")
                }
            }
            AppLanguage.HINDI -> {
                sb.append("नमस्कार$namePart 🙏\n")
                sb.append("*रूम रेंट और बिजली बिल हिसाब*\n")
                sb.append("📅 महीना: *$monthLabel*\n")
                sb.append("━━━━━━━━━━━━━━\n")
                sb.append("🏠 रूम किराया: *${FormatUtils.formatRupee(summary.baseRent)}*\n")
                sb.append("⚡ मीटर रीडिंग: $prevR → $currR\n")
                sb.append("🔢 कुल यूनिट: $units × $rate\n")
                sb.append("💡 बिजली बिल: *${FormatUtils.formatRupee(summary.lightBill)}*\n")
                if (summary.previousPending > 0.01) {
                    sb.append("↩️ पिछला बकाया: *${FormatUtils.formatRupee(summary.previousPending)}*\n")
                }
                sb.append("━━━━━━━━━━━━━━\n")
                sb.append("🧾 कुल देय: *${FormatUtils.formatRupee(summary.totalPayable)}*\n")
                sb.append("✅ दिए गए पैसे: *${FormatUtils.formatRupee(summary.totalPaid)}*\n")
                if (summary.remainingBalance > 0.01) {
                    sb.append("⏳ शेष बकाया: *${FormatUtils.formatRupee(summary.remainingBalance)}*\n")
                } else {
                    sb.append("🎉 स्थिति: *पूरा भरा गया (PAID)*\n")
                }
            }
            AppLanguage.ENGLISH -> {
                sb.append("Hello$namePart,\n")
                sb.append("*Room Rent & Electricity Bill Receipt*\n")
                sb.append("📅 Month: *$monthLabel*\n")
                sb.append("━━━━━━━━━━━━━━\n")
                sb.append("🏠 Room Rent: *${FormatUtils.formatRupee(summary.baseRent)}*\n")
                sb.append("⚡ Meter Reading: $prevR → $currR\n")
                sb.append("🔢 Total Units: $units × $rate\n")
                sb.append("💡 Electricity Bill: *${FormatUtils.formatRupee(summary.lightBill)}*\n")
                if (summary.previousPending > 0.01) {
                    sb.append("↩️ Previous Pending: *${FormatUtils.formatRupee(summary.previousPending)}*\n")
                }
                sb.append("━━━━━━━━━━━━━━\n")
                sb.append("🧾 Total Payable: *${FormatUtils.formatRupee(summary.totalPayable)}*\n")
                sb.append("✅ Amount Paid: *${FormatUtils.formatRupee(summary.totalPaid)}*\n")
                if (summary.remainingBalance > 0.01) {
                    sb.append("⏳ Remaining Balance: *${FormatUtils.formatRupee(summary.remainingBalance)}*\n")
                } else {
                    sb.append("🎉 Status: *PAID IN FULL*\n")
                }
            }
        }

        if (payments.isNotEmpty()) {
            val payHdr = when (language) {
                AppLanguage.MARATHI -> "\n💳 *पेमेंट तपशील:*\n"
                AppLanguage.HINDI -> "\n💳 *भुगतान विवरण:*\n"
                AppLanguage.ENGLISH -> "\n💳 *Payment Details:*\n"
            }
            sb.append(payHdr)
            payments.take(6).forEach { p ->
                val mode = s.paymentModeShort(PaymentMode.fromKey(p.paymentMode))
                val notePart = if (p.note.isNotBlank()) " (${p.note})" else ""
                sb.append("• ${FormatUtils.formatDate(p.dateMillis)}: ${FormatUtils.formatRupee(p.amountPaid)} [$mode]$notePart\n")
            }
        }
        sb.append("\n- ${s.appTitle}")
        return sb.toString()
    }

    fun shareOnWhatsApp(context: Context, text: String) {
        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage("com.whatsapp")
        }
        val pm = context.packageManager
        if (waIntent.resolveActivity(pm) != null) {
            context.startActivity(waIntent)
            return
        }
        val waBizIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage("com.whatsapp.w4b")
        }
        if (waBizIntent.resolveActivity(pm) != null) {
            context.startActivity(waBizIntent)
            return
        }
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(fallback, "Share Receipt / पावती पाठवा"))
    }

    fun sharePdfFile(context: Context, pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share / Print PDF Report"))
    }

    fun shareReceiptImage(context: Context, imageFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Receipt Photo / पावती शेअर करा"))
    }
}
