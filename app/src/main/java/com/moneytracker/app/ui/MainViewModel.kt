package com.moneytracker.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.moneytracker.app.data.CategorySpend
import com.moneytracker.app.data.MoneyTrackerRepository
import com.moneytracker.app.data.PaymentMethodSpend
import com.moneytracker.app.email.GmailApiHelper
import com.moneytracker.app.email.ImapMailClient
import com.moneytracker.app.email.MailAccountConfig
import com.moneytracker.app.email.MailConnectionPrefs
import com.moneytracker.app.email.MailScanResult
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.BankAccountType
import com.moneytracker.app.model.BorrowedItemEntity
import com.moneytracker.app.model.BudgetEntity
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.model.CustomCategoryEntity
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.model.RecurringItemEntity
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.notification.BudgetAlertHelper
import com.moneytracker.app.notification.BudgetProgressInfo
import com.moneytracker.app.notification.BudgetStatusState
import com.moneytracker.app.security.BiometricAuthHelper
import com.moneytracker.app.sync.AppBackupPreferences
import com.moneytracker.app.sync.GoogleAuthDriveHelper
import com.moneytracker.app.sync.UserDataSnapshot
import com.moneytracker.app.sync.UserProfile
import com.moneytracker.app.ui.components.MonthTrendData
import com.moneytracker.app.update.AppReleaseInfo
import com.moneytracker.app.update.AppUpdateHelper
import com.moneytracker.app.update.UpdateCheckResult
import com.moneytracker.app.util.DateFilterType
import com.moneytracker.app.util.DateRangeFilter
import com.moneytracker.app.util.DateRangeHelper
import com.moneytracker.app.util.ExcelExportHelper
import com.moneytracker.app.util.RecurringPaymentState
import com.moneytracker.app.util.RecurringScheduleHelper
import com.moneytracker.app.util.SmsTransactionParser
import java.io.File
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

data class BankCashFlow(
    val bank: BankAccountEntity,
    val totalInflow: Double,
    val totalOutflow: Double,
    val netCashFlow: Double,
    val currentBalance: Double
)

data class CategoryAnalyticsItem(
    val key: String,
    val displayName: String,
    val emoji: String,
    val colorHex: Long,
    val totalAmount: Double,
    val builtInCategory: Category? = null
)

data class DashboardUiState(
    val selectedBankId: Long? = null,
    val dateFilter: DateRangeFilter = DateRangeHelper.monthRange(0),
    val totalBalance: Double = 0.0,
    val combinedBalance: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val previousPeriodExpense: Double = 0.0,
    val monthlyCreditCardSpend: Double = 0.0,
    val periodTransactions: List<TransactionEntity> = emptyList(),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val creditCards: List<CreditCardEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val bankCashFlows: List<BankCashFlow> = emptyList(),
    val cardSpendMap: Map<Long, Double> = emptyMap(),
    val cardOutstandingMap: Map<Long, Double> = emptyMap(),
    val upcomingRecurring: List<RecurringItemEntity> = emptyList(),
    val allRecurringItems: List<RecurringItemEntity> = emptyList(),
    val activeLoans: List<RecurringItemEntity> = emptyList(),
    val nonLoanRecurring: List<RecurringItemEntity> = emptyList(),
    val overdueRecurringCount: Int = 0,
    val categoryBreakdown: List<CategorySpend> = emptyList(),
    val categoryAnalytics: List<CategoryAnalyticsItem> = emptyList(),
    val customCategories: List<CustomCategoryEntity> = emptyList(),
    val paymentBreakdown: List<PaymentMethodSpend> = emptyList(),
    val trendData: List<MonthTrendData> = emptyList(),
    val borrowedItems: List<BorrowedItemEntity> = emptyList(),
    val totalBorrowedPending: Double = 0.0,
    val totalLentAmount: Double = 0.0,
    val totalLentReceived: Double = 0.0,
    val pendingLentCount: Int = 0,
    val overdueLentCount: Int = 0,
    val lentTransactionsMap: Map<Long, List<TransactionEntity>> = emptyMap(),
    val visibleSmsMessages: List<ProcessedSmsEntity> = emptyList(),
    val pendingSmsCount: Int = 0,
    val budgetProgressList: List<BudgetProgressInfo> = emptyList(),
    val budgetAlertCount: Int = 0
)

private data class CoreData(
    val cards: List<CreditCardEntity>,
    val activeRecurring: List<RecurringItemEntity>,
    val allRecurring: List<RecurringItemEntity>,
    val banks: List<BankAccountEntity>
)

private data class ExtraData(
    val loans: List<RecurringItemEntity>,
    val nonLoanRecurring: List<RecurringItemEntity>,
    val allTx: List<TransactionEntity>,
    val borrowed: List<BorrowedItemEntity>,
    val smsList: List<ProcessedSmsEntity>
)

data class MetaData(
    val budgets: List<BudgetEntity>,
    val customCategories: List<CustomCategoryEntity>
)

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val availableRelease: AppReleaseInfo? = null,
    val isUpToDate: Boolean = false,
    val errorMessage: String? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Int = 0,
    val downloadedApkFile: File? = null,
    val preUpdateBackupPath: String? = null
)

data class MailUiState(
    val config: MailAccountConfig = MailAccountConfig(),
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
    val recoverableIntent: Intent? = null
)

class MainViewModel(
    private val repository: MoneyTrackerRepository
) : ViewModel() {

    private val safeHandler = CoroutineExceptionHandler { _, throwable ->
        throwable.printStackTrace()
    }

    private val _currencySymbol = MutableStateFlow("₹")
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    private val _selectedBankFilterId = MutableStateFlow<Long?>(null)
    val selectedBankFilterId: StateFlow<Long?> = _selectedBankFilterId.asStateFlow()

    private val _dateFilter = MutableStateFlow(DateRangeHelper.monthRange(0))
    val dateFilter: StateFlow<DateRangeFilter> = _dateFilter.asStateFlow()

    private val _isScanningSms = MutableStateFlow(false)
    val isScanningSms: StateFlow<Boolean> = _isScanningSms.asStateFlow()

    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private val _mailState = MutableStateFlow(MailUiState())
    val mailState: StateFlow<MailUiState> = _mailState.asStateFlow()

    val allTransactions: StateFlow<List<TransactionEntity>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCreditCards: StateFlow<List<CreditCardEntity>> = repository.allCreditCards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBankAccounts: StateFlow<List<BankAccountEntity>> = repository.allBankAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeRecurringItems: StateFlow<List<RecurringItemEntity>> = repository.activeRecurringItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecurringItems: StateFlow<List<RecurringItemEntity>> = repository.allRecurringItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeLoans: StateFlow<List<RecurringItemEntity>> = repository.activeLoans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val nonLoanRecurring: StateFlow<List<RecurringItemEntity>> = repository.nonLoanRecurringItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBorrowedItems: StateFlow<List<BorrowedItemEntity>> = repository.allBorrowedItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visibleSmsMessages: StateFlow<List<ProcessedSmsEntity>> = repository.visibleSmsMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBudgets: StateFlow<List<BudgetEntity>> = repository.allBudgets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _userProfile = MutableStateFlow(UserProfile())
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    fun selectBankFilter(bankId: Long?) {
        _selectedBankFilterId.value = bankId
    }

    fun selectMonthOffset(monthsBack: Int) {
        _dateFilter.value = DateRangeHelper.monthRange(monthsBack.coerceAtLeast(0))
    }

    fun goToPreviousMonth() {
        val current = _dateFilter.value
        val nextOffset = if (current.type == DateFilterType.MONTH) current.monthOffset + 1 else 1
        _dateFilter.value = DateRangeHelper.monthRange(nextOffset)
    }

    fun goToNextMonth() {
        val current = _dateFilter.value
        if (current.type == DateFilterType.MONTH && current.monthOffset > 0) {
            _dateFilter.value = DateRangeHelper.monthRange(current.monthOffset - 1)
        } else {
            _dateFilter.value = DateRangeHelper.monthRange(0)
        }
    }

    fun selectCustomDateRange(fromMillis: Long, toMillis: Long) {
        _dateFilter.value = DateRangeHelper.customRange(fromMillis, toMillis)
    }

    fun selectAllTime() {
        _dateFilter.value = DateRangeHelper.allTimeRange()
    }

    // Combined Dashboard state: updates everywhere whenever transactions, accounts, cards, recurring, SMS, or filters change
    val dashboardState: StateFlow<DashboardUiState> = combine(
        combine(
            repository.allCreditCards,
            repository.activeRecurringItems,
            repository.allRecurringItems,
            repository.allBankAccounts
        ) { cards, activeRec, allRec, banks ->
            CoreData(cards, activeRec, allRec, banks)
        },
        combine(
            repository.activeLoans,
            repository.nonLoanRecurringItems,
            repository.allTransactions,
            repository.allBorrowedItems,
            repository.visibleSmsMessages
        ) { loans, nonLoans, allTx, borrowed, smsList ->
            ExtraData(loans, nonLoans, allTx, borrowed, smsList)
        },
        combine(
            repository.allBudgets,
            repository.allCustomCategories
        ) { budgets, customCats ->
            MetaData(budgets, customCats)
        },
        _selectedBankFilterId,
        _dateFilter
    ) { core, extra, meta, selectedBankId, filter ->
        val budgets = meta.budgets
        val customCategories = meta.customCategories
        val cards = core.cards
        val activeRecurring = core.activeRecurring
        val allRecurring = core.allRecurring
        val banks = core.banks
        val loans = extra.loans
        val nonLoans = extra.nonLoanRecurring
        val allTx = extra.allTx
        val borrowedItems = extra.borrowed
        val smsList = extra.smsList

        // Combined all-time bank balances
        val combinedIncomeAll = allTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val combinedExpenseAll = allTx.filter { it.type == TransactionType.EXPENSE || it.type == TransactionType.TRANSFER }.sumOf { it.amount }
        val combinedBalance = if (banks.isNotEmpty()) {
            banks.sumOf { bank ->
                val inflow = allTx.filter { it.bankAccountId == bank.id && it.type == TransactionType.INCOME }.sumOf { it.amount }
                val outflow = allTx.filter {
                    it.bankAccountId == bank.id && (it.type == TransactionType.EXPENSE || it.type == TransactionType.TRANSFER)
                }.sumOf { it.amount }
                bank.initialBalance + inflow - outflow
            }
        } else {
            combinedIncomeAll - combinedExpenseAll
        }

        // Transactions within selected date range
        val rangeStart = filter.startMillis
        val rangeEnd = filter.endMillis
        val periodAllTx = allTx.filter { it.dateMillis in rangeStart..rangeEnd }

        // Per-bank cashflows (current balance is always true running balance; inflows/outflows in selected period)
        val bankFlows = banks.map { bank ->
            val allTimeInflow = allTx.filter { it.bankAccountId == bank.id && it.type == TransactionType.INCOME }.sumOf { it.amount }
            val allTimeOutflow = allTx.filter {
                it.bankAccountId == bank.id && (it.type == TransactionType.EXPENSE || it.type == TransactionType.TRANSFER)
            }.sumOf { it.amount }

            val periodInflow = periodAllTx.filter { it.bankAccountId == bank.id && it.type == TransactionType.INCOME }.sumOf { it.amount }
            val periodOutflow = periodAllTx.filter {
                it.bankAccountId == bank.id && (it.type == TransactionType.EXPENSE || it.type == TransactionType.TRANSFER)
            }.sumOf { it.amount }

            BankCashFlow(
                bank = bank,
                totalInflow = periodInflow,
                totalOutflow = periodOutflow,
                netCashFlow = periodInflow - periodOutflow,
                currentBalance = bank.initialBalance + allTimeInflow - allTimeOutflow
            )
        }

        // Apply optional bank filter to period transactions
        val scopedPeriodTx = if (selectedBankId == null) {
            periodAllTx
        } else {
            periodAllTx.filter { it.bankAccountId == selectedBankId }
        }

        val displayBalance = if (selectedBankId == null) {
            combinedBalance
        } else {
            bankFlows.find { it.bank.id == selectedBankId }?.currentBalance ?: 0.0
        }

        val periodIncome = scopedPeriodTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val periodExpense = scopedPeriodTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val periodCCSpend = periodAllTx
            .filter { it.paymentMethod == PaymentMethod.CREDIT_CARD && it.type == TransactionType.EXPENSE }
            .sumOf { it.amount }

        // Previous period expense comparison
        val prevWindow = DateRangeHelper.previousMonthWindow(filter)
        val prevExpense = if (prevWindow != null) {
            allTx.filter {
                it.type == TransactionType.EXPENSE &&
                    it.dateMillis in prevWindow.first..prevWindow.second &&
                    (selectedBankId == null || it.bankAccountId == selectedBankId)
            }.sumOf { it.amount }
        } else 0.0

        // Dynamic Category & Payment Method Breakdown for selected date range (+ bank filter)
        val expenseTx = scopedPeriodTx.filter { it.type == TransactionType.EXPENSE }
        val categoryBreakdown = expenseTx
            .groupBy { it.category }
            .map { (cat, list) -> CategorySpend(cat, list.sumOf { it.amount }) }
            .sortedByDescending { it.totalAmount }

        val customColorMap = customCategories.associate { it.name.lowercase() to it.colorHex }
        val categoryAnalytics = expenseTx
            .groupBy { tx ->
                val customName = tx.customCategoryName?.takeIf { it.isNotBlank() }
                if (customName != null) "CUSTOM:${customName.lowercase()}" else "ENUM:${tx.category.name}"
            }
            .map { (key, list) ->
                val sample = list.first()
                val customName = sample.customCategoryName?.takeIf { it.isNotBlank() }
                if (customName != null) {
                    CategoryAnalyticsItem(
                        key = key,
                        displayName = customName,
                        emoji = sample.displayCategoryEmoji,
                        colorHex = customColorMap[customName.lowercase()] ?: 0xFF10B981,
                        totalAmount = list.sumOf { it.amount },
                        builtInCategory = null
                    )
                } else {
                    CategoryAnalyticsItem(
                        key = key,
                        displayName = sample.category.displayName,
                        emoji = sample.category.emoji,
                        colorHex = sample.category.colorHex,
                        totalAmount = list.sumOf { it.amount },
                        builtInCategory = sample.category
                    )
                }
            }
            .sortedByDescending { it.totalAmount }

        val paymentBreakdown = expenseTx
            .groupBy { it.paymentMethod }
            .map { (method, list) -> PaymentMethodSpend(method, list.sumOf { it.amount }) }
            .sortedByDescending { it.totalAmount }

        // Per-card spend in selected period + true unpaid outstanding across all time
        val cardSpends = mutableMapOf<Long, Double>()
        val cardOutstanding = mutableMapOf<Long, Double>()
        cards.forEach { card ->
            val pSpend = periodAllTx
                .filter { it.creditCardId == card.id && it.type == TransactionType.EXPENSE }
                .sumOf { it.amount }
            val allCharged = allTx
                .filter { it.creditCardId == card.id && it.type == TransactionType.EXPENSE }
                .sumOf { it.amount }
            val allSettled = allTx
                .filter { it.creditCardId == card.id && it.type == TransactionType.TRANSFER }
                .sumOf { it.amount }
            cardSpends[card.id] = pSpend
            cardOutstanding[card.id] = (allCharged - allSettled).coerceAtLeast(0.0)
        }

        val trends = calculateTrends(allTx, selectedBankId, filter)
        val totalPending = borrowedItems.filter { !it.isSettled }.sumOf { it.remainingAmount }
        val totalLentAmt = borrowedItems.sumOf { it.totalAmount }
        val totalLentRec = borrowedItems.sumOf { it.amountReceived }
        val pendingLentCnt = borrowedItems.count { !it.isSettled }
        val todayStartMillis = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val overdueLentCnt = borrowedItems.count { !it.isSettled && it.dueDateMillis < todayStartMillis }
        val lentTxMap = allTx
            .filter { it.borrowedItemId != null }
            .groupBy { it.borrowedItemId!! }
        val overdueCount = activeRecurring.count {
            RecurringScheduleHelper.getStatus(it).state == RecurringPaymentState.OVERDUE
        }
        val pendingSmsCount = smsList.count { !it.isAdded && !it.isDismissed }

        // Evaluate budgets for current period (if month/custom selected, evaluate against period expenses; otherwise current month)
        val budgetPeriodExpenses = if (filter.type == DateFilterType.ALL_TIME) {
            val curMonth = DateRangeHelper.monthRange(0)
            allTx.filter { it.type == TransactionType.EXPENSE && it.dateMillis in curMonth.startMillis..curMonth.endMillis }
        } else {
            periodAllTx.filter { it.type == TransactionType.EXPENSE }
        }
        val budgetProgressList = budgets.filter { it.isActive }.map { budget ->
            BudgetAlertHelper.evaluateBudget(budget, budgetPeriodExpenses)
        }
        val budgetAlertCount = budgetProgressList.count {
            it.state == BudgetStatusState.ALMOST_COMPLETE || it.state == BudgetStatusState.EXCEEDED
        }

        DashboardUiState(
            selectedBankId = selectedBankId,
            dateFilter = filter,
            totalBalance = displayBalance,
            combinedBalance = combinedBalance,
            monthlyIncome = periodIncome,
            monthlyExpense = periodExpense,
            previousPeriodExpense = prevExpense,
            monthlyCreditCardSpend = periodCCSpend,
            periodTransactions = scopedPeriodTx,
            recentTransactions = scopedPeriodTx.take(25),
            creditCards = cards,
            bankAccounts = banks,
            bankCashFlows = bankFlows,
            cardSpendMap = cardSpends,
            cardOutstandingMap = cardOutstanding,
            upcomingRecurring = activeRecurring,
            allRecurringItems = allRecurring,
            activeLoans = loans,
            nonLoanRecurring = nonLoans,
            overdueRecurringCount = overdueCount,
            categoryBreakdown = categoryBreakdown,
            categoryAnalytics = categoryAnalytics,
            customCategories = customCategories,
            paymentBreakdown = paymentBreakdown,
            trendData = trends,
            borrowedItems = borrowedItems,
            totalBorrowedPending = totalPending,
            totalLentAmount = totalLentAmt,
            totalLentReceived = totalLentRec,
            pendingLentCount = pendingLentCnt,
            overdueLentCount = overdueLentCnt,
            lentTransactionsMap = lentTxMap,
            visibleSmsMessages = smsList,
            pendingSmsCount = pendingSmsCount,
            budgetProgressList = budgetProgressList,
            budgetAlertCount = budgetAlertCount
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun setUserProfile(profile: UserProfile) {
        _userProfile.value = profile
    }

    fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: Category,
        paymentMethod: PaymentMethod,
        creditCardId: Long? = null,
        bankAccountId: Long? = null,
        bankName: String? = null,
        note: String = "",
        dateMillis: Long = System.currentTimeMillis(),
        smsHash: String? = null,
        newAccountTypeChoice: String? = null, // "BANK" or "CARD" when auto-creating a newly detected SMS bank/card
        newAccountName: String? = null,
        newAccountLast4: String? = null,
        newCardLimit: Double = 100000.0,
        appContext: Context? = null,
        customCategoryName: String? = null,
        customCategoryEmoji: String? = null
    ) {
        viewModelScope.launch(safeHandler) {
            var finalBankId = bankAccountId
            var finalBankName = bankName
            var finalCardId = creditCardId
            var finalMethod = paymentMethod

            if (!newAccountName.isNullOrBlank()) {
                when (newAccountTypeChoice) {
                    "BANK" -> {
                        val newBank = BankAccountEntity(
                            bankName = newAccountName.trim(),
                            accountNumberLast4 = newAccountLast4?.take(4).orEmpty(),
                            accountType = BankAccountType.SAVINGS,
                            initialBalance = 0.0
                        )
                        finalBankId = repository.addBankAccount(newBank)
                        finalBankName = newBank.bankName
                        finalCardId = null
                    }
                    "CARD" -> {
                        val newCard = CreditCardEntity(
                            cardName = "${newAccountName.trim()} Card",
                            bankName = newAccountName.trim(),
                            last4Digits = newAccountLast4?.take(4)?.ifBlank { "0000" } ?: "0000",
                            creditLimit = newCardLimit.coerceAtLeast(10000.0),
                            billingCycleDay = 15,
                            paymentDueDay = 5,
                            cardGradientStart = 0xFF161E29,
                            cardGradientEnd = 0xFF1E293B
                        )
                        finalCardId = repository.addCreditCard(newCard)
                        finalBankId = null
                        finalBankName = null
                        finalMethod = PaymentMethod.CREDIT_CARD
                    }
                }
            }

            val entity = TransactionEntity(
                title = title,
                amount = amount,
                type = type,
                category = category,
                paymentMethod = finalMethod,
                creditCardId = finalCardId,
                bankAccountId = finalBankId,
                bankName = finalBankName,
                dateMillis = dateMillis,
                note = note,
                smsHash = smsHash,
                customCategoryName = customCategoryName,
                customCategoryEmoji = customCategoryEmoji
            )
            repository.addTransaction(entity)

            if (appContext != null && type == TransactionType.EXPENSE) {
                evaluateAndNotifyBudgets(appContext)
            }
        }
    }

    fun updateTransaction(transaction: TransactionEntity, appContext: Context? = null) {
        viewModelScope.launch(safeHandler) {
            repository.updateTransaction(transaction)
            if (appContext != null && transaction.type == TransactionType.EXPENSE) {
                evaluateAndNotifyBudgets(appContext)
            }
        }
    }

    fun addBudget(
        category: Category?,
        monthlyLimit: Double,
        alertThresholdPercent: Int = 80,
        appContext: Context? = null,
        customCategoryKey: String? = null
    ) {
        viewModelScope.launch(safeHandler) {
            val resolvedKey = customCategoryKey ?: category?.name ?: BudgetEntity.OVERALL_KEY
            repository.addBudget(
                BudgetEntity(
                    categoryName = resolvedKey,
                    monthlyLimit = monthlyLimit,
                    alertThresholdPercent = alertThresholdPercent.coerceIn(50, 99)
                )
            )
            if (appContext != null) {
                evaluateAndNotifyBudgets(appContext)
            }
        }
    }

    fun addCustomCategory(
        name: String,
        emoji: String = "🏷️",
        colorHex: Long = 0xFF10B981,
        isExpenseCategory: Boolean = true,
        isForRecurring: Boolean = true
    ) {
        if (name.isBlank()) return
        viewModelScope.launch(safeHandler) {
            repository.addCustomCategory(
                CustomCategoryEntity(
                    name = name.trim(),
                    emoji = emoji.ifBlank { "🏷️" },
                    colorHex = colorHex,
                    isExpenseCategory = isExpenseCategory,
                    isForRecurring = isForRecurring
                )
            )
        }
    }

    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch(safeHandler) {
            repository.deleteBudget(budget)
        }
    }

    private suspend fun evaluateAndNotifyBudgets(context: Context) {
        val budgets = repository.getActiveBudgetsSnapshot()
        if (budgets.isEmpty()) return
        val currentTx = repository.getFullBackupSnapshot().transactions
        val notified = BudgetAlertHelper.checkAndNotifyIfNeeded(context, budgets, currentTx)
        notified.forEach { (budget, tierKey) ->
            repository.updateBudget(budget.copy(lastNotifiedKey = tierKey))
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch(safeHandler) {
            repository.deleteTransaction(transaction)
        }
    }

    fun addBankAccount(
        bankName: String,
        accountHolder: String = "",
        accountNumberLast4: String = "",
        accountType: BankAccountType = BankAccountType.SAVINGS,
        initialBalance: Double = 0.0,
        colorHex: String = "#10B981"
    ) {
        viewModelScope.launch(safeHandler) {
            val bank = BankAccountEntity(
                bankName = bankName,
                accountHolder = accountHolder,
                accountNumberLast4 = accountNumberLast4,
                accountType = accountType,
                initialBalance = initialBalance,
                colorHex = colorHex
            )
            repository.addBankAccount(bank)
        }
    }

    fun updateBankAccount(bank: BankAccountEntity) {
        viewModelScope.launch(safeHandler) {
            repository.updateBankAccount(bank)
        }
    }

    fun deleteBankAccount(bank: BankAccountEntity) {
        viewModelScope.launch(safeHandler) {
            repository.deleteBankAccount(bank)
            if (_selectedBankFilterId.value == bank.id) {
                _selectedBankFilterId.value = null
            }
        }
    }

    fun addCreditCard(card: CreditCardEntity) {
        viewModelScope.launch(safeHandler) {
            repository.addCreditCard(card)
        }
    }

    fun updateCreditCard(card: CreditCardEntity) {
        viewModelScope.launch(safeHandler) {
            repository.updateCreditCard(card)
        }
    }

    fun deleteCreditCard(card: CreditCardEntity) {
        viewModelScope.launch(safeHandler) {
            repository.deleteCreditCard(card)
        }
    }

    fun addRecurringItem(item: RecurringItemEntity) {
        viewModelScope.launch(safeHandler) {
            repository.addRecurringItem(item)
        }
    }

    fun updateRecurringItem(item: RecurringItemEntity) {
        viewModelScope.launch(safeHandler) {
            repository.updateRecurringItem(item)
        }
    }

    fun deleteRecurringItem(item: RecurringItemEntity) {
        viewModelScope.launch(safeHandler) {
            repository.deleteRecurringItem(item)
        }
    }

    fun addBorrowedItem(
        personName: String,
        totalAmount: Double,
        receiveMethod: String = "UPI",
        dueDateMillis: Long = System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000,
        isSplit: Boolean = false,
        splitCount: Int = 1,
        splitDetails: String = "",
        notes: String = "",
        lentMethod: String = "UPI",
        lentBankAccountId: Long? = null,
        lentBankName: String? = null,
        lentDateMillis: Long = System.currentTimeMillis(),
        recordOutgoingTransaction: Boolean = true,
        splitMode: String = "FULL_PAID",
        myShareAmount: Double = 0.0
    ) {
        viewModelScope.launch(safeHandler) {
            val item = BorrowedItemEntity(
                personName = personName,
                totalAmount = totalAmount,
                receiveMethod = receiveMethod,
                dueDateMillis = dueDateMillis,
                isSplit = isSplit,
                splitCount = splitCount,
                splitDetails = splitDetails,
                dateMillis = lentDateMillis,
                notes = notes,
                lentMethod = lentMethod,
                lentBankAccountId = lentBankAccountId,
                lentBankName = lentBankName,
                splitMode = splitMode,
                myShareAmount = myShareAmount
            )
            repository.addBorrowedItem(item, recordOutgoingTransaction)
        }
    }

    fun addSplitLendRecords(
        items: List<BorrowedItemEntity>,
        myShareAmount: Double = 0.0,
        lentMethod: String = "UPI",
        lentBankAccountId: Long? = null,
        lentBankName: String? = null,
        lentDateMillis: Long = System.currentTimeMillis(),
        recordOutgoingTransaction: Boolean = true,
        splitNote: String = ""
    ) {
        viewModelScope.launch(safeHandler) {
            repository.addSplitBorrowedItems(
                items = items,
                myShareAmount = myShareAmount,
                lentMethod = lentMethod,
                lentBankAccountId = lentBankAccountId,
                lentBankName = lentBankName,
                lentDateMillis = lentDateMillis,
                recordOutgoingTransaction = recordOutgoingTransaction,
                splitNote = splitNote
            )
        }
    }

    fun updateBorrowedItem(item: BorrowedItemEntity) {
        viewModelScope.launch(safeHandler) {
            repository.updateBorrowedItem(item)
        }
    }

    fun recordBorrowedRepayment(
        item: BorrowedItemEntity,
        amountReceived: Double,
        paymentMethod: PaymentMethod = PaymentMethod.UPI,
        bankAccountId: Long? = null,
        bankName: String? = null,
        note: String = "",
        dateMillis: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch(safeHandler) {
            repository.recordBorrowedRepayment(item, amountReceived, paymentMethod, bankAccountId, bankName, note, dateMillis)
        }
    }

    fun deleteBorrowedItem(item: BorrowedItemEntity) {
        viewModelScope.launch(safeHandler) {
            repository.deleteBorrowedItem(item)
        }
    }

    fun markRecurringPaid(
        item: RecurringItemEntity,
        paymentMethod: PaymentMethod = item.defaultPaymentMethod,
        bankAccountId: Long? = item.linkedBankAccountId,
        bankName: String? = null,
        creditCardId: Long? = item.linkedCreditCardId,
        appContext: Context? = null
    ) {
        viewModelScope.launch(safeHandler) {
            repository.markRecurringPaid(item, paymentMethod, bankAccountId, bankName, creditCardId)
            if (appContext != null && !item.recurringType.isCredit) {
                evaluateAndNotifyBudgets(appContext)
            }
        }
    }

    fun settleCreditCard(
        card: CreditCardEntity,
        amount: Double,
        bankAccountId: Long? = null,
        bankName: String? = null
    ) {
        viewModelScope.launch(safeHandler) {
            repository.settleCreditCardBill(card, amount, bankAccountId, bankName)
        }
    }

    fun scanSmsMessages(context: Context, onResult: (Int) -> Unit = {}) {
        viewModelScope.launch(safeHandler) {
            _isScanningSms.value = true
            val scanned = withContext(Dispatchers.IO) {
                SmsTransactionParser.readInboxTransactions(context)
            }
            repository.saveScannedSms(scanned)
            _isScanningSms.value = false
            onResult(scanned.size)
        }
    }

    fun parseAndSaveManualSms(sender: String, body: String, onParsed: (Boolean) -> Unit = {}) {
        viewModelScope.launch(safeHandler) {
            val parsed = SmsTransactionParser.parseSmsBody(
                sender = sender.ifBlank { "BANK-SMS" },
                body = body,
                dateMillis = System.currentTimeMillis()
            )
            if (parsed != null) {
                repository.saveScannedSms(listOf(parsed))
                onParsed(true)
            } else {
                onParsed(false)
            }
        }
    }

    fun dismissSms(sms: ProcessedSmsEntity) {
        viewModelScope.launch(safeHandler) {
            repository.dismissSms(sms)
        }
    }

    fun initMailState(context: Context) {
        val loaded = MailConnectionPrefs.load(context)
        if (_mailState.value.config != loaded) {
            _mailState.value = _mailState.value.copy(config = loaded)
        }
    }

    fun clearMailStatus() {
        _mailState.value = _mailState.value.copy(statusMessage = null, recoverableIntent = null)
    }

    fun connectAndScanImapMail(
        context: Context,
        providerLabel: String,
        host: String,
        port: Int,
        email: String,
        appPassword: String
    ) {
        viewModelScope.launch(safeHandler) {
            val saved = MailConnectionPrefs.saveImapConfig(
                context = context,
                providerLabel = providerLabel,
                host = host,
                port = port,
                email = email,
                appPassword = appPassword
            )
            _mailState.value = _mailState.value.copy(
                config = saved,
                isScanning = true,
                statusMessage = null,
                recoverableIntent = null
            )
            val result = withContext(Dispatchers.IO) { ImapMailClient.scanInbox(saved) }
            handleMailScanResult(context, result)
        }
    }

    fun scanConnectedMail(context: Context) {
        viewModelScope.launch(safeHandler) {
            val cfg = MailConnectionPrefs.load(context)
            if (!cfg.isConfigured) {
                _mailState.value = _mailState.value.copy(
                    config = cfg,
                    statusMessage = "Connect your email account first using Gmail or IMAP App Password."
                )
                return@launch
            }
            _mailState.value = _mailState.value.copy(
                config = cfg,
                isScanning = true,
                statusMessage = null,
                recoverableIntent = null
            )
            val result = withContext(Dispatchers.IO) {
                if (cfg.isGmailOAuth) {
                    GmailApiHelper.scanGmailInbox(context)
                } else {
                    ImapMailClient.scanInbox(cfg)
                }
            }
            handleMailScanResult(context, result)
        }
    }

    fun connectAndScanGmailOAuth(context: Context, email: String) {
        viewModelScope.launch(safeHandler) {
            val saved = MailConnectionPrefs.saveGmailOAuthConfig(context, email)
            _mailState.value = _mailState.value.copy(
                config = saved,
                isScanning = true,
                statusMessage = null,
                recoverableIntent = null
            )
            val result = withContext(Dispatchers.IO) { GmailApiHelper.scanGmailInbox(context) }
            handleMailScanResult(context, result)
        }
    }

    private suspend fun handleMailScanResult(context: Context, result: MailScanResult) {
        when (result) {
            is MailScanResult.Success -> {
                if (result.parsedItems.isNotEmpty()) {
                    repository.saveScannedSms(result.parsedItems)
                }
                val now = System.currentTimeMillis()
                MailConnectionPrefs.updateLastSync(context, now)
                val updatedConfig = MailConnectionPrefs.load(context)
                _mailState.value = _mailState.value.copy(
                    config = updatedConfig,
                    isScanning = false,
                    statusMessage = "Checked ${result.inspectedCount} recent emails • ${result.parsedItems.size} transaction alert${if (result.parsedItems.size == 1) "" else "s"} matched.",
                    recoverableIntent = null
                )
            }
            is MailScanResult.Error -> {
                _mailState.value = _mailState.value.copy(
                    isScanning = false,
                    statusMessage = result.message,
                    recoverableIntent = result.recoverableIntent
                )
            }
        }
    }

    fun disconnectMail(context: Context) {
        MailConnectionPrefs.clear(context)
        _mailState.value = MailUiState()
    }

    fun parseAndSaveSharedEmailText(
        senderOrSubject: String,
        bodyText: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(safeHandler) {
            val cleanText = bodyText.trim()
            if (cleanText.isBlank()) {
                onDone(false)
                return@launch
            }
            val bucketTime = System.currentTimeMillis()
            val parsed = SmsTransactionParser.parseEmailMessage(
                uniqueId = "shared:${cleanText.hashCode()}:${bucketTime / 60000L}",
                sender = senderOrSubject.ifBlank { "Shared Email" },
                subject = senderOrSubject,
                bodyText = cleanText,
                dateMillis = bucketTime
            ) ?: SmsTransactionParser.parseSmsBody(
                sender = senderOrSubject.ifBlank { "SHARED-MAIL" },
                body = cleanText,
                dateMillis = bucketTime
            )
            if (parsed != null) {
                repository.saveScannedSms(listOf(parsed))
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun checkForUpdates(context: Context, silent: Boolean = false) {
        viewModelScope.launch(safeHandler) {
            val appCtx = context.applicationContext
            if (silent && !AppUpdateHelper.shouldAutoCheck(appCtx)) return@launch
            _updateState.value = _updateState.value.copy(
                isChecking = true,
                errorMessage = if (silent) _updateState.value.errorMessage else null
            )
            val currentVer = AppUpdateHelper.getCurrentVersionName(appCtx)
            val result = withContext(Dispatchers.IO) {
                AppUpdateHelper.markCheckedNow(appCtx)
                AppUpdateHelper.checkForUpdate(currentVer)
            }
            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _updateState.value = _updateState.value.copy(
                        isChecking = false,
                        availableRelease = result.release,
                        isUpToDate = false,
                        errorMessage = null
                    )
                }
                is UpdateCheckResult.UpToDate -> {
                    _updateState.value = _updateState.value.copy(
                        isChecking = false,
                        availableRelease = null,
                        isUpToDate = true,
                        errorMessage = null
                    )
                }
                is UpdateCheckResult.Error -> {
                    _updateState.value = _updateState.value.copy(
                        isChecking = false,
                        isUpToDate = false,
                        errorMessage = if (silent) null else result.message
                    )
                }
            }
        }
    }

    fun downloadAndPrepareUpdate(
        context: Context,
        release: AppReleaseInfo,
        onNeedInstallPermission: () -> Unit,
        onReadyToInstall: (File) -> Unit
    ) {
        if (_updateState.value.isDownloading) return
        viewModelScope.launch(safeHandler) {
            val appCtx = context.applicationContext
            val currentVer = AppUpdateHelper.getCurrentVersionName(appCtx)
            _updateState.value = _updateState.value.copy(
                isDownloading = true,
                downloadProgress = 0,
                errorMessage = null
            )

            // Guarantee existing data is protected via a pre-update safety JSON snapshot
            val backupPath = withContext(Dispatchers.IO) {
                val snapshot = buildFullSnapshotWithPrefs(appCtx)
                val json = GoogleAuthDriveHelper.buildBackupJsonString(
                    transactions = snapshot.transactions,
                    bankAccounts = snapshot.bankAccounts,
                    creditCards = snapshot.creditCards,
                    recurringItems = snapshot.recurringItems,
                    borrowedItems = snapshot.borrowedItems,
                    budgets = snapshot.budgets,
                    customCategories = snapshot.customCategories,
                    processedSms = snapshot.processedSms,
                    appPreferences = snapshot.appPreferences
                )
                AppUpdateHelper.createSafetyPreUpdateBackup(appCtx, json, currentVer)
            }

            val apkFile = withContext(Dispatchers.IO) {
                AppUpdateHelper.downloadApk(
                    context = appCtx,
                    apkUrl = release.apkUrl,
                    versionTag = release.tagName,
                    expectedSize = release.apkSizeBytes,
                    onProgress = { pct ->
                        _updateState.value = _updateState.value.copy(downloadProgress = pct)
                    }
                )
            }

            if (apkFile == null) {
                _updateState.value = _updateState.value.copy(
                    isDownloading = false,
                    downloadProgress = 0,
                    preUpdateBackupPath = backupPath,
                    errorMessage = "Failed to download update APK. Check internet connectivity or retry."
                )
                return@launch
            }

            _updateState.value = _updateState.value.copy(
                isDownloading = false,
                downloadProgress = 100,
                downloadedApkFile = apkFile,
                preUpdateBackupPath = backupPath
            )

            if (AppUpdateHelper.canInstallPackages(appCtx)) {
                onReadyToInstall(apkFile)
            } else {
                onNeedInstallPermission()
            }
        }
    }

    fun installDownloadedUpdateIfReady(context: Context): Boolean {
        val file = _updateState.value.downloadedApkFile ?: return false
        if (!file.exists() || !AppUpdateHelper.canInstallPackages(context)) return false
        return AppUpdateHelper.installApk(context, file)
    }

    private suspend fun buildFullSnapshotWithPrefs(context: Context): UserDataSnapshot {
        val dbSnapshot = repository.getFullBackupSnapshot()
        val prefs = AppBackupPreferences(
            currencySymbol = _currencySymbol.value,
            appLockEnabled = BiometricAuthHelper.isAppLockEnabled(context),
            lockOnBackgroundEnabled = BiometricAuthHelper.isLockOnBackgroundEnabled(context),
            maskBalancesEnabled = BiometricAuthHelper.isMaskBalancesEnabled(context)
        )
        return dbSnapshot.copy(appPreferences = prefs)
    }

    private fun formatBackupSummary(prefix: String, snapshot: UserDataSnapshot): String {
        return "$prefix: ${snapshot.transactions.size} transactions, " +
            "${snapshot.bankAccounts.size} banks, " +
            "${snapshot.creditCards.size} cards, " +
            "${snapshot.recurringItems.size} recurring/loans, " +
            "${snapshot.borrowedItems.size} lent/splits, " +
            "${snapshot.budgets.size} budgets, " +
            "${snapshot.customCategories.size} custom categories."
    }

    fun backupToGoogleDrive(context: Context, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch(safeHandler) {
            val snapshot = withContext(Dispatchers.IO) { buildFullSnapshotWithPrefs(context) }
            val file = withContext(Dispatchers.IO) {
                GoogleAuthDriveHelper.createBackupJsonFile(context = context, snapshot = snapshot)
            }
            if (file != null) {
                val launched = GoogleAuthDriveHelper.launchGoogleDriveBackup(context, file)
                if (!launched) {
                    onResult(false, "Could not open Google Drive share sheet. Try 'Save to Drive' to save directly.")
                } else {
                    onResult(true, formatBackupSummary("Backup ready", snapshot))
                }
            } else {
                onResult(false, "Failed to generate backup file.")
            }
        }
    }

    fun saveBackupToUri(context: Context, uri: Uri, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch(safeHandler) {
            val snapshot = withContext(Dispatchers.IO) { buildFullSnapshotWithPrefs(context) }
            val ok = withContext(Dispatchers.IO) {
                GoogleAuthDriveHelper.saveBackupToUri(
                    context = context,
                    uri = uri,
                    snapshot = snapshot
                )
            }
            if (ok) {
                onResult(true, formatBackupSummary("Full backup saved", snapshot))
            } else {
                onResult(false, "Failed to write backup file to the selected location.")
            }
        }
    }

    fun exportToExcel(context: Context) {
        viewModelScope.launch(safeHandler) {
            val snapshot = withContext(Dispatchers.IO) { repository.getFullBackupSnapshot() }
            val file = withContext(Dispatchers.IO) {
                ExcelExportHelper.exportToExcel(
                    context = context,
                    transactions = snapshot.transactions,
                    bankAccounts = snapshot.bankAccounts,
                    creditCards = snapshot.creditCards,
                    recurringItems = snapshot.recurringItems,
                    borrowedItems = snapshot.borrowedItems
                )
            }
            if (file != null) {
                ExcelExportHelper.shareExportFile(context, file)
            }
        }
    }

    fun restoreUserData(
        snapshot: UserDataSnapshot,
        context: Context? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(safeHandler) {
            try {
                repository.restoreAllData(snapshot)
                val prefs = snapshot.appPreferences
                if (prefs != null) {
                    _currencySymbol.value = prefs.currencySymbol.ifBlank { "₹" }
                    if (context != null) {
                        BiometricAuthHelper.setAppLockEnabled(context, prefs.appLockEnabled)
                        BiometricAuthHelper.setLockOnBackgroundEnabled(context, prefs.lockOnBackgroundEnabled)
                        BiometricAuthHelper.setMaskBalancesEnabled(context, prefs.maskBalancesEnabled)
                    }
                }
                onComplete(true)
            } catch (e: Exception) {
                e.printStackTrace()
                onComplete(false)
            }
        }
    }

    fun restoreFromDriveBackup(context: Context, uri: Uri, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch(safeHandler) {
            val snapshot = withContext(Dispatchers.IO) {
                GoogleAuthDriveHelper.restoreBackupFromUri(context, uri)
            }
            if (snapshot != null) {
                restoreUserData(snapshot, context) { success ->
                    if (success) {
                        onResult(true, formatBackupSummary("Restored full app backup", snapshot))
                    } else {
                        onResult(false, "Failed to import items into database.")
                    }
                }
            } else {
                onResult(false, "Invalid or corrupted backup JSON file.")
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch(safeHandler) {
            repository.clearAllData()
        }
    }

    private fun calculateTrends(
        allTx: List<TransactionEntity>,
        selectedBankId: Long?,
        filter: DateRangeFilter
    ): List<MonthTrendData> {
        val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val list = mutableListOf<MonthTrendData>()
        val baseOffset = if (filter.type == DateFilterType.MONTH) filter.monthOffset else 0

        for (i in 5 downTo 0) {
            val c = Calendar.getInstance()
            c.set(Calendar.DAY_OF_MONTH, 1)
            c.add(Calendar.MONTH, -(baseOffset + i))
            val monthIdx = c.get(Calendar.MONTH)
            c.set(Calendar.HOUR_OF_DAY, 0)
            c.set(Calendar.MINUTE, 0)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            val mStart = c.timeInMillis

            c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH))
            c.set(Calendar.HOUR_OF_DAY, 23)
            c.set(Calendar.MINUTE, 59)
            c.set(Calendar.SECOND, 59)
            c.set(Calendar.MILLISECOND, 999)
            val mEnd = c.timeInMillis

            val scoped = allTx.filter {
                it.dateMillis in mStart..mEnd && (selectedBankId == null || it.bankAccountId == selectedBankId)
            }
            val inc = scoped.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val exp = scoped.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            list.add(MonthTrendData(monthNames[monthIdx], inc, exp))
        }
        return list
    }

    class Factory(private val repository: MoneyTrackerRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
