package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<SettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettingsOnce(): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: SettingsEntity)
}

@Dao
interface MonthlyMeterDao {
    @Query("SELECT * FROM monthly_meters ORDER BY monthKey DESC")
    fun observeAllMeters(): Flow<List<MonthlyMeterEntity>>

    @Query("SELECT * FROM monthly_meters ORDER BY monthKey DESC")
    suspend fun getAllMetersOnce(): List<MonthlyMeterEntity>

    @Query("SELECT * FROM monthly_meters WHERE monthKey = :monthKey")
    suspend fun getMeterForMonth(monthKey: String): MonthlyMeterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeter(meter: MonthlyMeterEntity)

    @Query("DELETE FROM monthly_meters")
    suspend fun deleteAll()
}

@Dao
interface RentPaymentDao {
    @Query("SELECT * FROM rent_payments ORDER BY dateMillis DESC, id DESC")
    fun observeAllPayments(): Flow<List<RentPaymentEntity>>

    @Query("SELECT * FROM rent_payments ORDER BY dateMillis DESC, id DESC")
    suspend fun getAllPaymentsOnce(): List<RentPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: RentPaymentEntity): Long

    @Update
    suspend fun updatePayment(payment: RentPaymentEntity)

    @Query("DELETE FROM rent_payments WHERE id = :id")
    suspend fun deletePaymentById(id: Long)

    @Query("DELETE FROM rent_payments")
    suspend fun deleteAll()
}

@Dao
interface HomeExpenseDao {
    @Query("SELECT * FROM home_expenses ORDER BY dateMillis DESC, id DESC")
    fun observeAllExpenses(): Flow<List<HomeExpenseEntity>>

    @Query("SELECT * FROM home_expenses ORDER BY dateMillis DESC, id DESC")
    suspend fun getAllExpensesOnce(): List<HomeExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: HomeExpenseEntity): Long

    @Update
    suspend fun updateExpense(expense: HomeExpenseEntity)

    @Query("DELETE FROM home_expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    @Query("DELETE FROM home_expenses")
    suspend fun deleteAll()
}
