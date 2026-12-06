package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.ExpenseCategory
import com.example.data.HisobRepository
import com.example.data.HomeExpenseEntity
import com.example.data.MonthlyMeterEntity
import com.example.data.MonthlySummary
import com.example.data.PaymentMode
import com.example.data.RentPaymentEntity
import com.example.data.SettingsEntity
import com.example.util.AppLanguage
import com.example.util.BackupManager
import com.example.util.FormatUtils
import com.example.util.PdfReportGenerator
import com.example.util.ReceiptImageManager
import com.example.util.ShareHelper
import com.example.util.stringsFor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.max

data class HisobUiState(
    val selectedMonthKey: String = FormatUtils.currentMonthKey(),
    val settings: SettingsEntity = SettingsEntity(),
    val currentMeter: MonthlyMeterEntity? = null,
    val autoPreviousReading: Double = 0.0,
    val prevMonthRemainingBalance: Double = 0.0,
    val currentSummary: MonthlySummary = emptySummary(FormatUtils.currentMonthKey()),
    val monthPayments: List<RentPaymentEntity> = emptyList(),
    val monthExpenses: List<HomeExpenseEntity> = emptyList(),
    val categoryTotals: List<Pair<ExpenseCategory, Double>> = emptyList(),
    val historySummaries: List<MonthlySummary> = emptyList(),
    val totalStoredReceipts: Int = 0,
    val isBusy: Boolean = false
) {
    val activeLanguage: AppLanguage get() = AppLanguage.fromCode(settings.languageCode)
}

private fun emptySummary(monthKey: String) = MonthlySummary(
    monthKey = monthKey,
    baseRent = 0.0,
    ratePerUnit = 8.0,
    previousReading = 0.0,
    currentReading = null,
    unitsConsumed = 0.0,
    lightBill = 0.0,
    previousPending = 0.0,
    totalPayable = 0.0,
    totalPaid = 0.0,
    remainingBalance = 0.0,
    totalHomeExpenses = 0.0,
    paymentCount = 0,
    expenseCount = 0,
    hasMeterSaved = false
)

class HisobViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HisobRepository(AppDatabase.getInstance(application))
    private val selectedMonthFlow = MutableStateFlow(FormatUtils.currentMonthKey())
    private val isBusyFlow = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<HisobUiState> = combine(
        selectedMonthFlow,
        repository.settingsFlow,
        repository.allMetersFlow,
        repository.allPaymentsFlow,
        repository.allExpensesFlow,
        isBusyFlow
    ) { values ->
        val selectedMonth = values[0] as String
        val settings = values[1] as SettingsEntity
        @Suppress("UNCHECKED_CAST")
        val allMeters = values[2] as List<MonthlyMeterEntity>
        @Suppress("UNCHECKED_CAST")
        val allPayments = values[3] as List<RentPaymentEntity>
        @Suppress("UNCHECKED_CAST")
        val allExpenses = values[4] as List<HomeExpenseEntity>
        val isBusy = values[5] as Boolean

        val metersByMonth = allMeters.associateBy { it.monthKey }
        val paymentsByMonth = allPayments.groupBy { it.monthKey }
        val expensesByMonth = allExpenses.groupBy { it.monthKey }

        val prevKey = FormatUtils.previousMonthKey(selectedMonth)
        val prevMeter = metersByMonth[prevKey]
        val autoPrevReading = prevMeter?.currentReading ?: 0.0

        val prevSummary = computeSummary(prevKey, settings, metersByMonth, paymentsByMonth, expensesByMonth)
        val prevMonthRemaining = if (prevSummary.hasAnyActivity && prevSummary.remainingBalance > 0.01) {
            prevSummary.remainingBalance
        } else 0.0

        val currentSummary = computeSummary(
            selectedMonth,
            settings,
            metersByMonth,
            paymentsByMonth,
            expensesByMonth
        )

        val currentMonthPayments = paymentsByMonth[selectedMonth].orEmpty()
        val currentMonthExpenses = expensesByMonth[selectedMonth].orEmpty()

        val catTotals = currentMonthExpenses
            .groupBy { ExpenseCategory.fromKey(it.category) }
            .map { (cat, list) -> cat to list.sumOf { it.amount } }
            .sortedByDescending { it.second }

        val allMonthKeys = buildSet {
            add(selectedMonth)
            addAll(metersByMonth.keys)
            addAll(paymentsByMonth.keys)
            addAll(expensesByMonth.keys)
        }.sortedDescending()

        val history = allMonthKeys.map { key ->
            computeSummary(key, settings, metersByMonth, paymentsByMonth, expensesByMonth)
        }

        val receiptCount = allPayments.count { !it.receiptFileName.isNullOrBlank() }

        HisobUiState(
            selectedMonthKey = selectedMonth,
            settings = settings,
            currentMeter = metersByMonth[selectedMonth],
            autoPreviousReading = autoPrevReading,
            prevMonthRemainingBalance = prevMonthRemaining,
            currentSummary = currentSummary,
            monthPayments = currentMonthPayments,
            monthExpenses = currentMonthExpenses,
            categoryTotals = catTotals,
            historySummaries = history,
            totalStoredReceipts = receiptCount,
            isBusy = isBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HisobUiState()
    )

    private fun computeSummary(
        monthKey: String,
        settings: SettingsEntity,
        metersByMonth: Map<String, MonthlyMeterEntity>,
        paymentsByMonth: Map<String, List<RentPaymentEntity>>,
        expensesByMonth: Map<String, List<HomeExpenseEntity>>
    ): MonthlySummary {
        val meter = metersByMonth[monthKey]
        val prevMeter = metersByMonth[FormatUtils.previousMonthKey(monthKey)]
        val baseRent = meter?.baseRentOverride ?: settings.baseMonthlyRent
        val rate = meter?.ratePerUnitOverride ?: settings.electricityRatePerUnit
        val prevRead = meter?.previousReading ?: (prevMeter?.currentReading ?: 0.0)
        val currRead = meter?.currentReading
        val units = if (currRead != null && currRead >= prevRead) currRead - prevRead else 0.0
        val lightBill = units * rate
        val prevPending = meter?.previousPendingBalance ?: 0.0
        val totalPayable = baseRent + lightBill + prevPending
        val payments = paymentsByMonth[monthKey].orEmpty()
        val totalPaid = payments.sumOf { it.amountPaid }
        val remaining = max(0.0, totalPayable - totalPaid)
        val expenses = expensesByMonth[monthKey].orEmpty()
        val totalExpenses = expenses.sumOf { it.amount }

        return MonthlySummary(
            monthKey = monthKey,
            baseRent = baseRent,
            ratePerUnit = rate,
            previousReading = prevRead,
            currentReading = currRead,
            unitsConsumed = units,
            lightBill = lightBill,
            previousPending = prevPending,
            totalPayable = totalPayable,
            totalPaid = totalPaid,
            remainingBalance = remaining,
            totalHomeExpenses = totalExpenses,
            paymentCount = payments.size,
            expenseCount = expenses.size,
            hasMeterSaved = meter != null
        )
    }

    fun selectMonth(monthKey: String) {
        selectedMonthFlow.value = monthKey
    }

    fun shiftMonth(delta: Int) {
        selectedMonthFlow.value = FormatUtils.shiftMonth(selectedMonthFlow.value, delta)
    }

    private fun currentStrings() = stringsFor(uiState.value.activeLanguage)

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            val current = uiState.value.settings
            repository.saveSettings(
                current.copy(
                    id = 1,
                    languageCode = language.code
                )
            )
            _messages.emit(stringsFor(language).languageUpdatedToast)
        }
    }

    fun saveFixedRates(baseRent: Double, ratePerUnit: Double, landlordName: String) {
        viewModelScope.launch {
            val currentLang = uiState.value.settings.languageCode
            repository.saveSettings(
                SettingsEntity(
                    id = 1,
                    baseMonthlyRent = max(0.0, baseRent),
                    electricityRatePerUnit = max(0.0, ratePerUnit),
                    landlordName = landlordName.trim(),
                    languageCode = currentLang
                )
            )
            _messages.emit(currentStrings().msgRatesSaved)
        }
    }

    fun saveMonthlyMeter(
        previousReading: Double,
        currentReading: Double?,
        previousPending: Double,
        baseRentSnapshot: Double,
        ratePerUnitSnapshot: Double
    ) {
        val monthKey = selectedMonthFlow.value
        viewModelScope.launch {
            repository.saveMeter(
                MonthlyMeterEntity(
                    monthKey = monthKey,
                    previousReading = max(0.0, previousReading),
                    currentReading = currentReading?.let { max(0.0, it) },
                    baseRentOverride = max(0.0, baseRentSnapshot),
                    ratePerUnitOverride = max(0.0, ratePerUnitSnapshot),
                    previousPendingBalance = max(0.0, previousPending)
                )
            )
            _messages.emit(currentStrings().msgMeterSaved)
        }
    }

    fun addRentPayment(
        dateMillis: Long,
        amountPaid: Double,
        mode: PaymentMode,
        note: String,
        receiptFileName: String?
    ) {
        val monthKey = selectedMonthFlow.value
        if (amountPaid <= 0.0) return
        viewModelScope.launch {
            repository.addPayment(
                RentPaymentEntity(
                    monthKey = monthKey,
                    dateMillis = dateMillis,
                    amountPaid = amountPaid,
                    paymentMode = mode.key,
                    note = note.trim(),
                    receiptFileName = receiptFileName
                )
            )
            _messages.emit(currentStrings().msgPaymentAdded)
        }
    }

    fun deleteRentPayment(payment: RentPaymentEntity) {
        viewModelScope.launch {
            ReceiptImageManager.deleteReceipt(getApplication(), payment.receiptFileName)
            repository.deletePayment(payment.id)
            _messages.emit(currentStrings().msgPaymentDeleted)
        }
    }

    fun saveExpense(
        id: Long = 0L,
        dateMillis: Long,
        category: ExpenseCategory,
        amount: Double,
        note: String
    ) {
        if (amount <= 0.0) return
        val monthKey = FormatUtils.monthKeyFromMillis(dateMillis)
        viewModelScope.launch {
            repository.upsertExpense(
                HomeExpenseEntity(
                    id = id,
                    monthKey = monthKey,
                    dateMillis = dateMillis,
                    category = category.name,
                    amount = amount,
                    note = note.trim()
                )
            )
            val s = currentStrings()
            _messages.emit(if (id == 0L) s.msgExpenseSaved else s.msgExpenseUpdated)
        }
    }

    fun deleteExpense(expense: HomeExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense.id)
            _messages.emit(currentStrings().msgExpenseDeleted)
        }
    }

    fun exportBackup(destUri: Uri) {
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val snapshot = repository.getFullSnapshot()
                val result = BackupManager.exportToUri(getApplication(), destUri, snapshot)
                result.onSuccess { stats ->
                    _messages.emit(
                        currentStrings().msgBackupExported(
                            stats.paymentCount,
                            stats.expenseCount,
                            stats.receiptImageCount
                        )
                    )
                }.onFailure { err ->
                    _messages.emit("Export failed: ${err.message ?: "Error"}")
                }
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    fun importBackup(sourceUri: Uri) {
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val result = BackupManager.importFromUri(getApplication(), sourceUri)
                result.onSuccess { (snapshot, stats) ->
                    repository.restoreFullSnapshot(snapshot)
                    val restoredStrings = stringsFor(AppLanguage.fromCode(snapshot.settings.languageCode))
                    _messages.emit(
                        restoredStrings.msgBackupRestored(
                            stats.meterCount,
                            stats.paymentCount,
                            stats.expenseCount,
                            stats.receiptImageCount
                        )
                    )
                }.onFailure { err ->
                    _messages.emit("Invalid backup file: ${err.message ?: "Error"}")
                }
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    fun exportPdfToUri(destUri: Uri) {
        val state = uiState.value
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val res = PdfReportGenerator.generateMonthlyReportToUri(
                    context = getApplication(),
                    destUri = destUri,
                    summary = state.currentSummary,
                    payments = state.monthPayments,
                    expenses = state.monthExpenses,
                    landlordName = state.settings.landlordName
                )
                res.onSuccess {
                    _messages.emit(currentStrings().msgPdfSaved)
                }.onFailure { err ->
                    _messages.emit("PDF error: ${err.message ?: "Failed"}")
                }
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    fun shareMonthlyPdf(onReadyToShare: (java.io.File, String) -> Unit) {
        val state = uiState.value
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val res = PdfReportGenerator.generateMonthlyReportToFile(
                    context = getApplication(),
                    summary = state.currentSummary,
                    payments = state.monthPayments,
                    expenses = state.monthExpenses,
                    landlordName = state.settings.landlordName
                )
                res.onSuccess { file ->
                    onReadyToShare(file, "Ghar Hisob Statement - ${FormatUtils.formatMonthEnglish(state.selectedMonthKey)}")
                }.onFailure { err ->
                    _messages.emit("PDF error: ${err.message ?: "Failed"}")
                }
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    fun saveReceiptToGallery(fileName: String) {
        viewModelScope.launch {
            val res = ReceiptImageManager.saveReceiptToGallery(getApplication(), fileName)
            res.onSuccess { savedPath ->
                _messages.emit(currentStrings().msgReceiptSaved(savedPath))
            }.onFailure {
                _messages.emit(currentStrings().msgReceiptSaveFailed)
            }
        }
    }

    fun buildWhatsAppReceipt(): String {
        val state = uiState.value
        return ShareHelper.buildWhatsAppReceiptText(
            summary = state.currentSummary,
            payments = state.monthPayments,
            landlordName = state.settings.landlordName,
            language = state.activeLanguage
        )
    }

    fun emitMessage(text: String) {
        viewModelScope.launch { _messages.emit(text) }
    }
}
