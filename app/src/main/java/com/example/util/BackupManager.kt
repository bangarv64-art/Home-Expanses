package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.DatabaseSnapshot
import com.example.data.HomeExpenseEntity
import com.example.data.MonthlyMeterEntity
import com.example.data.RentPaymentEntity
import com.example.data.SettingsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Exports and imports 100% offline JSON backups including all Room records
 * AND Base64-encoded compressed payment receipt JPEG images.
 */
object BackupManager {
    private const val BACKUP_VERSION = 1

    suspend fun exportToUri(
        context: Context,
        destUri: Uri,
        snapshot: DatabaseSnapshot
    ): Result<BackupStats> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject()
            root.put("app", "GharHisob")
            root.put("version", BACKUP_VERSION)
            root.put("exportedAt", System.currentTimeMillis())

            val settingsObj = JSONObject().apply {
                put("baseMonthlyRent", snapshot.settings.baseMonthlyRent)
                put("electricityRatePerUnit", snapshot.settings.electricityRatePerUnit)
                put("landlordName", snapshot.settings.landlordName)
                put("languageCode", snapshot.settings.languageCode)
            }
            root.put("settings", settingsObj)

            val metersArr = JSONArray()
            snapshot.meters.forEach { m ->
                metersArr.put(JSONObject().apply {
                    put("monthKey", m.monthKey)
                    put("previousReading", m.previousReading)
                    if (m.currentReading != null) put("currentReading", m.currentReading)
                    if (m.baseRentOverride != null) put("baseRentOverride", m.baseRentOverride)
                    if (m.ratePerUnitOverride != null) put("ratePerUnitOverride", m.ratePerUnitOverride)
                    put("previousPendingBalance", m.previousPendingBalance)
                    put("updatedAt", m.updatedAt)
                })
            }
            root.put("meters", metersArr)

            val receiptsObj = JSONObject()
            var imageCount = 0

            val paymentsArr = JSONArray()
            snapshot.payments.forEach { p ->
                paymentsArr.put(JSONObject().apply {
                    put("monthKey", p.monthKey)
                    put("dateMillis", p.dateMillis)
                    put("amountPaid", p.amountPaid)
                    put("paymentMode", p.paymentMode)
                    put("note", p.note)
                    if (!p.receiptFileName.isNullOrBlank()) {
                        put("receiptFileName", p.receiptFileName)
                        if (!receiptsObj.has(p.receiptFileName)) {
                            val b64 = ReceiptImageManager.encodeToBase64(context, p.receiptFileName)
                            if (b64 != null) {
                                receiptsObj.put(p.receiptFileName, b64)
                                imageCount++
                            }
                        }
                    }
                    put("createdAt", p.createdAt)
                })
            }
            root.put("payments", paymentsArr)

            val expensesArr = JSONArray()
            snapshot.expenses.forEach { e ->
                expensesArr.put(JSONObject().apply {
                    put("monthKey", e.monthKey)
                    put("dateMillis", e.dateMillis)
                    put("category", e.category)
                    put("amount", e.amount)
                    put("note", e.note)
                    put("createdAt", e.createdAt)
                })
            }
            root.put("expenses", expensesArr)
            root.put("receiptImagesBase64", receiptsObj)

            val jsonString = root.toString(2)
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                out.write(jsonString.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open backup file for writing")

            BackupStats(
                meterCount = snapshot.meters.size,
                paymentCount = snapshot.payments.size,
                expenseCount = snapshot.expenses.size,
                receiptImageCount = imageCount
            )
        }
    }

    suspend fun importFromUri(
        context: Context,
        sourceUri: Uri
    ): Result<Pair<DatabaseSnapshot, BackupStats>> = withContext(Dispatchers.IO) {
        runCatching {
            val rawJson = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read backup file")

            val root = JSONObject(rawJson)
            val settingsObj = root.optJSONObject("settings")
            val settings = SettingsEntity(
                id = 1,
                baseMonthlyRent = settingsObj?.optDouble("baseMonthlyRent", 0.0) ?: 0.0,
                electricityRatePerUnit = settingsObj?.optDouble("electricityRatePerUnit", 8.0) ?: 8.0,
                landlordName = settingsObj?.optString("landlordName", "") ?: "",
                languageCode = settingsObj?.optString("languageCode", "MR")?.ifBlank { "MR" } ?: "MR"
            )

            val meters = mutableListOf<MonthlyMeterEntity>()
            val metersArr = root.optJSONArray("meters") ?: JSONArray()
            for (i in 0 until metersArr.length()) {
                val obj = metersArr.getJSONObject(i)
                val key = obj.optString("monthKey")
                if (key.isNotBlank()) {
                    meters.add(
                        MonthlyMeterEntity(
                            monthKey = key,
                            previousReading = obj.optDouble("previousReading", 0.0),
                            currentReading = if (obj.has("currentReading") && !obj.isNull("currentReading")) {
                                obj.optDouble("currentReading")
                            } else null,
                            baseRentOverride = if (obj.has("baseRentOverride") && !obj.isNull("baseRentOverride")) {
                                obj.optDouble("baseRentOverride")
                            } else null,
                            ratePerUnitOverride = if (obj.has("ratePerUnitOverride") && !obj.isNull("ratePerUnitOverride")) {
                                obj.optDouble("ratePerUnitOverride")
                            } else null,
                            previousPendingBalance = obj.optDouble("previousPendingBalance", 0.0),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            // Restore receipt images first
            ReceiptImageManager.clearAllReceipts(context)
            var restoredImages = 0
            val receiptsObj = root.optJSONObject("receiptImagesBase64")
            if (receiptsObj != null) {
                val keys = receiptsObj.keys()
                while (keys.hasNext()) {
                    val fileName = keys.next()
                    val b64 = receiptsObj.optString(fileName)
                    if (b64.isNotBlank() && ReceiptImageManager.decodeAndSaveBase64(context, fileName, b64)) {
                        restoredImages++
                    }
                }
            }

            val payments = mutableListOf<RentPaymentEntity>()
            val paymentsArr = root.optJSONArray("payments") ?: JSONArray()
            for (i in 0 until paymentsArr.length()) {
                val obj = paymentsArr.getJSONObject(i)
                val savedFile = obj.optString("receiptFileName", "").takeIf { it.isNotBlank() }
                payments.add(
                    RentPaymentEntity(
                        monthKey = obj.optString("monthKey", FormatUtils.currentMonthKey()),
                        dateMillis = obj.optLong("dateMillis", System.currentTimeMillis()),
                        amountPaid = obj.optDouble("amountPaid", 0.0),
                        paymentMode = obj.optString("paymentMode", "UPI"),
                        note = obj.optString("note", ""),
                        receiptFileName = savedFile,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val expenses = mutableListOf<HomeExpenseEntity>()
            val expensesArr = root.optJSONArray("expenses") ?: JSONArray()
            for (i in 0 until expensesArr.length()) {
                val obj = expensesArr.getJSONObject(i)
                val dateMillis = obj.optLong("dateMillis", System.currentTimeMillis())
                expenses.add(
                    HomeExpenseEntity(
                        monthKey = obj.optString("monthKey", FormatUtils.monthKeyFromMillis(dateMillis)),
                        dateMillis = dateMillis,
                        category = obj.optString("category", "OTHER"),
                        amount = obj.optDouble("amount", 0.0),
                        note = obj.optString("note", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val snapshot = DatabaseSnapshot(
                settings = settings,
                meters = meters,
                payments = payments,
                expenses = expenses
            )
            val stats = BackupStats(
                meterCount = meters.size,
                paymentCount = payments.size,
                expenseCount = expenses.size,
                receiptImageCount = restoredImages
            )
            snapshot to stats
        }
    }
}

data class BackupStats(
    val meterCount: Int,
    val paymentCount: Int,
    val expenseCount: Int,
    val receiptImageCount: Int
)
