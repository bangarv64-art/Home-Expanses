package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HisobRepository(private val database: AppDatabase) {
    private val settingsDao = database.settingsDao()
    private val meterDao = database.monthlyMeterDao()
    private val paymentDao = database.rentPaymentDao()
    private val expenseDao = database.homeExpenseDao()

    val settingsFlow: Flow<SettingsEntity> =
        settingsDao.observeSettings().map { it ?: SettingsEntity() }

    val allMetersFlow: Flow<List<MonthlyMeterEntity>> = meterDao.observeAllMeters()
    val allPaymentsFlow: Flow<List<RentPaymentEntity>> = paymentDao.observeAllPayments()
    val allExpensesFlow: Flow<List<HomeExpenseEntity>> = expenseDao.observeAllExpenses()

    suspend fun saveSettings(settings: SettingsEntity) {
        settingsDao.upsertSettings(settings.copy(id = 1))
    }

    suspend fun saveMeter(meter: MonthlyMeterEntity) {
        meterDao.upsertMeter(meter.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun addPayment(payment: RentPaymentEntity): Long {
        return paymentDao.insertPayment(payment)
    }

    suspend fun deletePayment(id: Long) {
        paymentDao.deletePaymentById(id)
    }

    suspend fun upsertExpense(expense: HomeExpenseEntity) {
        if (expense.id == 0L) {
            expenseDao.insertExpense(expense)
        } else {
            expenseDao.updateExpense(expense)
        }
    }

    suspend fun deleteExpense(id: Long) {
        expenseDao.deleteExpenseById(id)
    }

    suspend fun getFullSnapshot(): DatabaseSnapshot {
        return DatabaseSnapshot(
            settings = settingsDao.getSettingsOnce() ?: SettingsEntity(),
            meters = meterDao.getAllMetersOnce(),
            payments = paymentDao.getAllPaymentsOnce(),
            expenses = expenseDao.getAllExpensesOnce()
        )
    }

    suspend fun restoreFullSnapshot(snapshot: DatabaseSnapshot) {
        database.withTransaction {
            meterDao.deleteAll()
            paymentDao.deleteAll()
            expenseDao.deleteAll()
            settingsDao.upsertSettings(snapshot.settings.copy(id = 1))
            snapshot.meters.forEach { meterDao.upsertMeter(it) }
            snapshot.payments.forEach { paymentDao.insertPayment(it.copy(id = 0)) }
            snapshot.expenses.forEach { expenseDao.insertExpense(it.copy(id = 0)) }
        }
    }
}

data class DatabaseSnapshot(
    val settings: SettingsEntity,
    val meters: List<MonthlyMeterEntity>,
    val payments: List<RentPaymentEntity>,
    val expenses: List<HomeExpenseEntity>
)
