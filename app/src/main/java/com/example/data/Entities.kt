package com.example.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ui.theme.CatGas
import com.example.ui.theme.CatGrocery
import com.example.ui.theme.CatMedical
import com.example.ui.theme.CatMilk
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatTravel
import com.example.ui.theme.CatVegetables

@Entity(tableName = "app_settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val baseMonthlyRent: Double = 0.0,
    val electricityRatePerUnit: Double = 8.0,
    val landlordName: String = "",
    val languageCode: String = "MR"
)

@Entity(tableName = "monthly_meters")
data class MonthlyMeterEntity(
    @PrimaryKey val monthKey: String, // Format: "YYYY-MM", e.g., "2026-12"
    val previousReading: Double = 0.0,
    val currentReading: Double? = null,
    val baseRentOverride: Double? = null,
    val ratePerUnitOverride: Double? = null,
    val previousPendingBalance: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "rent_payments")
data class RentPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monthKey: String,
    val dateMillis: Long,
    val amountPaid: Double,
    val paymentMode: String, // "UPI", "CASH", "BANK"
    val note: String = "",
    val receiptFileName: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "home_expenses")
data class HomeExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monthKey: String,
    val dateMillis: Long,
    val category: String, // ExpenseCategory.name
    val amount: Double,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class ExpenseCategory(
    val marathiLabel: String,
    val englishLabel: String,
    val color: Color,
    val icon: ImageVector
) {
    GROCERY("किराणा", "Grocery", CatGrocery, Icons.Rounded.ShoppingCart),
    VEGETABLES("भाजीपाला", "Vegetables", CatVegetables, Icons.Rounded.Eco),
    MILK("दूध", "Milk", CatMilk, Icons.Rounded.WaterDrop),
    GAS("गॅस", "Gas", CatGas, Icons.Rounded.LocalFireDepartment),
    TRAVEL("प्रवास/पेट्रोल", "Travel/Fuel", CatTravel, Icons.Rounded.DirectionsCar),
    MEDICAL("मेडिकल", "Medical", CatMedical, Icons.Rounded.LocalHospital),
    OTHER("इतर", "Other", CatOther, Icons.Rounded.MoreHoriz);

    val bilingualLabel: String get() = "$marathiLabel ($englishLabel)"

    companion object {
        fun fromKey(key: String): ExpenseCategory =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: OTHER
    }
}

enum class PaymentMode(val key: String, val marathiLabel: String, val englishLabel: String) {
    UPI("UPI", "यूपीआय", "UPI"),
    CASH("CASH", "रोख", "Cash"),
    BANK("BANK", "बँक ट्रान्सफर", "Bank Transfer");

    val bilingualLabel: String get() = "$englishLabel ($marathiLabel)"

    companion object {
        fun fromKey(key: String): PaymentMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: UPI
    }
}

data class MonthlySummary(
    val monthKey: String,
    val baseRent: Double,
    val ratePerUnit: Double,
    val previousReading: Double,
    val currentReading: Double?,
    val unitsConsumed: Double,
    val lightBill: Double,
    val previousPending: Double,
    val totalPayable: Double,
    val totalPaid: Double,
    val remainingBalance: Double,
    val totalHomeExpenses: Double,
    val paymentCount: Int,
    val expenseCount: Int,
    val hasMeterSaved: Boolean
) {
    val currentMonthRentAndLight: Double get() = baseRent + lightBill
    val isPaidInFull: Boolean get() = totalPayable > 0.0 && remainingBalance <= 0.01
    val hasAnyActivity: Boolean
        get() = hasMeterSaved || paymentCount > 0 || expenseCount > 0 || previousPending > 0.0
}
