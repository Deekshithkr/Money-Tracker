package com.moneytracker.app.data

import androidx.room.withTransaction
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.BorrowedItemEntity
import com.moneytracker.app.model.BudgetEntity
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.model.CustomCategoryEntity
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.model.RecurringItemEntity
import com.moneytracker.app.model.RecurringType
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.sync.UserDataSnapshot
import com.moneytracker.app.util.RecurringScheduleHelper
import kotlinx.coroutines.flow.Flow

class MoneyTrackerRepository(
    private val database: AppDatabase,
    private val transactionDao: TransactionDao,
    private val creditCardDao: CreditCardDao,
    private val recurringDao: RecurringDao,
    private val borrowedDao: BorrowedDao,
    private val bankAccountDao: BankAccountDao,
    private val processedSmsDao: ProcessedSmsDao,
    private val budgetDao: BudgetDao,
    private val customCategoryDao: CustomCategoryDao
) {
    val allTransactions: Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
    val recentTransactions: Flow<List<TransactionEntity>> = transactionDao.getRecentTransactions(25)
    val allCreditCards: Flow<List<CreditCardEntity>> = creditCardDao.getAllCards()
    val allBankAccounts: Flow<List<BankAccountEntity>> = bankAccountDao.getAllBankAccounts()
    val allRecurringItems: Flow<List<RecurringItemEntity>> = recurringDao.getAllRecurringItems()
    val activeRecurringItems: Flow<List<RecurringItemEntity>> = recurringDao.getActiveRecurringItems()
    val activeLoans: Flow<List<RecurringItemEntity>> = recurringDao.getActiveLoans()
    val nonLoanRecurringItems: Flow<List<RecurringItemEntity>> = recurringDao.getNonLoanRecurringItems()
    val allBorrowedItems: Flow<List<BorrowedItemEntity>> = borrowedDao.getAllBorrowedItems()
    val activeBorrowedItems: Flow<List<BorrowedItemEntity>> = borrowedDao.getActiveBorrowedItems()
    val visibleSmsMessages: Flow<List<ProcessedSmsEntity>> = processedSmsDao.getVisibleSms()
    val allBudgets: Flow<List<BudgetEntity>> = budgetDao.getAllBudgets()
    val allCustomCategories: Flow<List<CustomCategoryEntity>> = customCategoryDao.getAllCustomCategories()

    fun getCategorySpending(startTime: Long, endTime: Long): Flow<List<CategorySpend>> =
        transactionDao.getCategorySpending(startTime, endTime)

    fun getPaymentMethodBreakdown(startTime: Long, endTime: Long): Flow<List<PaymentMethodSpend>> =
        transactionDao.getPaymentMethodBreakdown(startTime, endTime)

    fun getTotalExpenseInRange(startTime: Long, endTime: Long): Flow<Double?> =
        transactionDao.getTotalExpenseInRange(startTime, endTime)

    fun getTotalIncomeInRange(startTime: Long, endTime: Long): Flow<Double?> =
        transactionDao.getTotalIncomeInRange(startTime, endTime)

    fun getTotalCreditCardSpendInRange(startTime: Long, endTime: Long): Flow<Double?> =
        transactionDao.getTotalCreditCardSpendInRange(startTime, endTime)

    fun getCardSpendInRange(cardId: Long, startTime: Long, endTime: Long): Flow<Double?> =
        transactionDao.getCardSpendInRange(cardId, startTime, endTime)

    fun getTransactionsByPaymentMethod(method: PaymentMethod): Flow<List<TransactionEntity>> =
        transactionDao.getTransactionsByPaymentMethod(method)

    fun getTransactionsByCreditCard(cardId: Long): Flow<List<TransactionEntity>> =
        transactionDao.getTransactionsByCreditCard(cardId)

    suspend fun addTransaction(transaction: TransactionEntity): Long = database.withTransaction {
        val newId = transactionDao.insert(transaction)
        val smsHash = transaction.smsHash
        if (!smsHash.isNullOrBlank()) {
            val existingSms = processedSmsDao.getByHash(smsHash)
            if (existingSms != null) {
                processedSmsDao.update(
                    existingSms.copy(
                        isAdded = true,
                        isDismissed = false,
                        linkedTransactionId = newId
                    )
                )
            }
        }
        newId
    }

    suspend fun updateTransaction(updated: TransactionEntity) = database.withTransaction {
        val old = transactionDao.getById(updated.id)
        transactionDao.update(updated)

        if (old != null && old.borrowedItemId != null && old.type == TransactionType.INCOME) {
            val borrowed = borrowedDao.getById(old.borrowedItemId)
            if (borrowed != null) {
                val newReceived = if (updated.borrowedItemId == old.borrowedItemId && updated.type == TransactionType.INCOME) {
                    (borrowed.amountReceived - old.amount + updated.amount).coerceAtLeast(0.0)
                } else {
                    (borrowed.amountReceived - old.amount).coerceAtLeast(0.0)
                }
                borrowedDao.update(
                    borrowed.copy(
                        amountReceived = newReceived,
                        isSettled = newReceived >= borrowed.totalAmount - 0.001
                    )
                )
            }
        }
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) = database.withTransaction {
        transactionDao.delete(transaction)

        // Revert linked recurring payment / loan EMI progress if deleted
        val recId = transaction.recurringItemId
        if (recId != null) {
            val rec = recurringDao.getById(recId)
            if (rec != null) {
                val updatedPaid = (rec.paidTenureMonths - 1).coerceAtLeast(0)
                val rewoundDue = RecurringScheduleHelper.rewindOneCycle(
                    currentDueMillis = rec.nextDueDateMillis,
                    dueDayOfMonth = rec.dueDayOfMonth,
                    frequency = rec.frequency
                )
                val previousTx = transactionDao.getLatestForRecurring(recId)
                recurringDao.update(
                    rec.copy(
                        paidTenureMonths = updatedPaid,
                        nextDueDateMillis = rewoundDue,
                        lastPaidMillis = previousTx?.dateMillis,
                        isActive = true
                    )
                )
            }
        }

        // Revert linked borrowed repayment if deleted
        val borrowedId = transaction.borrowedItemId
        if (borrowedId != null && transaction.type == TransactionType.INCOME) {
            val borrowed = borrowedDao.getById(borrowedId)
            if (borrowed != null) {
                val newReceived = (borrowed.amountReceived - transaction.amount).coerceAtLeast(0.0)
                borrowedDao.update(
                    borrowed.copy(
                        amountReceived = newReceived,
                        isSettled = newReceived >= borrowed.totalAmount - 0.001
                    )
                )
            }
        }

        // Revert linked SMS status if deleted
        processedSmsDao.markUnaddedByTransactionId(transaction.id)
        val hash = transaction.smsHash
        if (!hash.isNullOrBlank()) {
            processedSmsDao.markUnaddedByHash(hash)
        }
    }

    suspend fun addCreditCard(card: CreditCardEntity): Long =
        creditCardDao.insert(card)

    suspend fun updateCreditCard(card: CreditCardEntity) =
        creditCardDao.update(card)

    suspend fun deleteCreditCard(card: CreditCardEntity) = database.withTransaction {
        transactionDao.clearCardReference(card.id)
        recurringDao.clearCardReference(card.id)
        creditCardDao.delete(card)
    }

    suspend fun addRecurringItem(item: RecurringItemEntity): Long =
        recurringDao.insert(item)

    suspend fun updateRecurringItem(item: RecurringItemEntity) =
        recurringDao.update(item)

    suspend fun deleteRecurringItem(item: RecurringItemEntity) = database.withTransaction {
        transactionDao.clearRecurringReference(item.id)
        recurringDao.delete(item)
    }

    suspend fun addBorrowedItem(
        item: BorrowedItemEntity,
        recordOutgoingTransaction: Boolean = false
    ): Long = database.withTransaction {
        val newId = borrowedDao.insert(item)
        if (recordOutgoingTransaction) {
            val pm = when (item.lentMethod) {
                "Cash" -> PaymentMethod.CASH
                "Bank Transfer", "Net Banking" -> PaymentMethod.NET_BANKING
                else -> PaymentMethod.UPI
            }
            transactionDao.insert(
                TransactionEntity(
                    title = "Lent to ${item.personName}",
                    amount = item.totalAmount,
                    type = TransactionType.TRANSFER,
                    category = Category.OTHER,
                    paymentMethod = pm,
                    bankAccountId = if (pm != PaymentMethod.CASH) item.lentBankAccountId else null,
                    bankName = if (pm != PaymentMethod.CASH) item.lentBankName else null,
                    dateMillis = item.dateMillis,
                    note = if (item.notes.isNotBlank()) "Money lent: ${item.notes}" else "Money lent (${item.lentMethod})",
                    borrowedItemId = newId
                )
            )
        }
        newId
    }

    suspend fun addSplitBorrowedItems(
        items: List<BorrowedItemEntity>,
        myShareAmount: Double = 0.0,
        lentMethod: String = "UPI",
        lentBankAccountId: Long? = null,
        lentBankName: String? = null,
        lentDateMillis: Long = System.currentTimeMillis(),
        recordOutgoingTransaction: Boolean = true,
        splitNote: String = ""
    ) = database.withTransaction {
        val pm = when (lentMethod) {
            "Cash" -> PaymentMethod.CASH
            "Bank Transfer", "Net Banking" -> PaymentMethod.NET_BANKING
            else -> PaymentMethod.UPI
        }
        val effectiveBankId = if (pm != PaymentMethod.CASH) lentBankAccountId else null
        val effectiveBankName = if (pm != PaymentMethod.CASH) lentBankName else null

        if (recordOutgoingTransaction && myShareAmount > 0.0) {
            transactionDao.insert(
                TransactionEntity(
                    title = if (splitNote.isNotBlank()) "My Share: $splitNote" else "My Share (Split Bill)",
                    amount = myShareAmount,
                    type = TransactionType.EXPENSE,
                    category = Category.OTHER,
                    paymentMethod = pm,
                    bankAccountId = effectiveBankId,
                    bankName = effectiveBankName,
                    dateMillis = lentDateMillis,
                    note = "Personal share from split bill"
                )
            )
        }

        items.forEach { item ->
            val newId = borrowedDao.insert(item)
            if (recordOutgoingTransaction && item.totalAmount > 0.0) {
                transactionDao.insert(
                    TransactionEntity(
                        title = "Lent to ${item.personName}",
                        amount = item.totalAmount,
                        type = TransactionType.TRANSFER,
                        category = Category.OTHER,
                        paymentMethod = pm,
                        bankAccountId = effectiveBankId,
                        bankName = effectiveBankName,
                        dateMillis = item.dateMillis,
                        note = if (item.notes.isNotBlank()) "Money lent: ${item.notes}" else "Money lent (${item.lentMethod})",
                        borrowedItemId = newId
                    )
                )
            }
        }
    }

    suspend fun updateBorrowedItem(item: BorrowedItemEntity) =
        borrowedDao.update(item)

    suspend fun deleteBorrowedItem(item: BorrowedItemEntity) = database.withTransaction {
        transactionDao.clearBorrowedReference(item.id)
        borrowedDao.delete(item)
    }

    suspend fun recordBorrowedRepayment(
        item: BorrowedItemEntity,
        amountReceived: Double,
        paymentMethod: PaymentMethod = PaymentMethod.UPI,
        bankAccountId: Long? = null,
        bankName: String? = null,
        note: String = "",
        dateMillis: Long = System.currentTimeMillis()
    ) = database.withTransaction {
        val newReceived = item.amountReceived + amountReceived
        val isSettled = newReceived >= item.totalAmount - 0.001
        borrowedDao.update(
            item.copy(
                amountReceived = newReceived,
                isSettled = isSettled
            )
        )

        transactionDao.insert(
            TransactionEntity(
                title = "Repayment from ${item.personName}",
                amount = amountReceived,
                type = TransactionType.INCOME,
                category = Category.CASHBACK,
                paymentMethod = paymentMethod,
                bankAccountId = if (paymentMethod != PaymentMethod.CASH) bankAccountId else null,
                bankName = if (paymentMethod != PaymentMethod.CASH) bankName else null,
                dateMillis = dateMillis,
                note = note.ifBlank { "Received repayment (${paymentMethod.displayName})" },
                borrowedItemId = item.id
            )
        )
    }

    suspend fun markRecurringPaid(
        item: RecurringItemEntity,
        paymentMethod: PaymentMethod = item.defaultPaymentMethod,
        bankAccountId: Long? = item.linkedBankAccountId,
        bankName: String? = null,
        creditCardId: Long? = item.linkedCreditCardId
    ) = database.withTransaction {
        val now = System.currentTimeMillis()
        val updatedPaidMonths = item.paidTenureMonths + 1
        val isFinished = item.hasEndDuration && item.totalTenureMonths > 0 && updatedPaidMonths >= item.totalTenureMonths
        val nextDue = RecurringScheduleHelper.advanceOneCycle(
            currentDueMillis = item.nextDueDateMillis,
            dueDayOfMonth = item.dueDayOfMonth,
            frequency = item.frequency
        )

        recurringDao.update(
            item.copy(
                paidTenureMonths = updatedPaidMonths,
                nextDueDateMillis = nextDue,
                lastPaidMillis = now,
                isActive = !isFinished
            )
        )

        val txType = if (item.recurringType.isCredit) TransactionType.INCOME else TransactionType.EXPENSE
        val txCategory = when {
            item.isLoan -> Category.LOAN_EMI
            item.recurringType == RecurringType.SALARY -> Category.SALARY
            item.recurringType == RecurringType.RENTAL_INCOME -> Category.SALARY
            item.recurringType == RecurringType.FREELANCE_RETAINER -> Category.FREELANCE
            item.recurringType == RecurringType.SIP_INVESTMENT -> Category.INVESTMENT
            item.recurringType == RecurringType.SUBSCRIPTION -> Category.ENTERTAINMENT
            item.recurringType == RecurringType.HOUSE_RENT || item.recurringType == RecurringType.UTILITY_BILL -> Category.BILLS
            else -> Category.OTHER
        }

        val tenureLabel = if (item.hasEndDuration && item.totalTenureMonths > 0) {
            " ($updatedPaidMonths/${item.totalTenureMonths})"
        } else ""

        transactionDao.insert(
            TransactionEntity(
                title = "${item.title}$tenureLabel",
                amount = item.amount,
                type = txType,
                category = txCategory,
                paymentMethod = paymentMethod,
                creditCardId = if (paymentMethod == PaymentMethod.CREDIT_CARD) creditCardId else null,
                bankAccountId = if (paymentMethod != PaymentMethod.CREDIT_CARD) bankAccountId else null,
                bankName = if (paymentMethod != PaymentMethod.CREDIT_CARD) bankName else null,
                dateMillis = now,
                note = if (item.recurringType.isCredit) "Recurring credit received" else "Recurring payment settled",
                isRecurring = true,
                recurringItemId = item.id,
                customCategoryName = item.customCategoryName,
                customCategoryEmoji = item.customCategoryEmoji
            )
        )
    }

    suspend fun settleCreditCardBill(
        card: CreditCardEntity,
        paymentAmount: Double,
        bankAccountId: Long? = null,
        bankName: String? = null
    ) {
        val now = System.currentTimeMillis()
        transactionDao.insert(
            TransactionEntity(
                title = "Credit Card Bill Payment (${card.cardName})",
                amount = paymentAmount,
                type = TransactionType.TRANSFER,
                category = Category.BILLS,
                paymentMethod = PaymentMethod.NET_BANKING,
                creditCardId = card.id,
                bankAccountId = bankAccountId,
                bankName = bankName,
                dateMillis = now,
                note = "Statement settlement for ending in ${card.last4Digits}"
            )
        )
    }

    suspend fun addBankAccount(bank: BankAccountEntity): Long =
        bankAccountDao.insertBankAccount(bank)

    suspend fun updateBankAccount(bank: BankAccountEntity) = database.withTransaction {
        bankAccountDao.updateBankAccount(bank)
        transactionDao.updateBankNameForAccount(bank.id, bank.bankName)
        transactionDao.updateToBankNameForAccount(bank.id, bank.bankName)
        borrowedDao.updateLentBankName(bank.id, bank.bankName)
    }

    suspend fun deleteBankAccount(bank: BankAccountEntity) = database.withTransaction {
        transactionDao.clearBankReference(bank.id)
        transactionDao.clearToBankReference(bank.id)
        recurringDao.clearBankReference(bank.id)
        borrowedDao.clearBankReference(bank.id)
        bankAccountDao.deleteBankAccount(bank)
    }

    suspend fun saveScannedSms(items: List<ProcessedSmsEntity>) {
        if (items.isNotEmpty()) {
            processedSmsDao.insertAllIgnore(items)
        }
    }

    suspend fun dismissSms(sms: ProcessedSmsEntity) {
        processedSmsDao.upsert(sms.copy(isDismissed = true))
    }

    suspend fun addBudget(budget: BudgetEntity): Long {
        val existing = budgetDao.getByCategoryName(budget.categoryName)
        return if (existing != null) {
            budgetDao.update(
                existing.copy(
                    monthlyLimit = budget.monthlyLimit,
                    alertThresholdPercent = budget.alertThresholdPercent,
                    isActive = budget.isActive
                )
            )
            existing.id
        } else {
            budgetDao.insert(budget)
        }
    }

    suspend fun updateBudget(budget: BudgetEntity) =
        budgetDao.update(budget)

    suspend fun deleteBudget(budget: BudgetEntity) =
        budgetDao.delete(budget)

    suspend fun getActiveBudgetsSnapshot(): List<BudgetEntity> =
        budgetDao.getActiveBudgetsSnapshot()

    suspend fun addCustomCategory(category: CustomCategoryEntity): Long {
        val existing = customCategoryDao.getByNameAndKind(category.name.trim(), category.isExpenseCategory)
        return if (existing != null) {
            customCategoryDao.update(
                existing.copy(
                    emoji = category.emoji,
                    colorHex = category.colorHex,
                    isForRecurring = existing.isForRecurring || category.isForRecurring
                )
            )
            existing.id
        } else {
            customCategoryDao.insert(category.copy(name = category.name.trim()))
        }
    }

    suspend fun deleteCustomCategory(category: CustomCategoryEntity) =
        customCategoryDao.delete(category)

    suspend fun getFullBackupSnapshot(): UserDataSnapshot = database.withTransaction {
        UserDataSnapshot(
            transactions = transactionDao.getAllSnapshot(),
            bankAccounts = bankAccountDao.getAllSnapshot(),
            creditCards = creditCardDao.getAllSnapshot(),
            recurringItems = recurringDao.getAllSnapshot(),
            borrowedItems = borrowedDao.getAllSnapshot(),
            budgets = budgetDao.getAllSnapshot(),
            customCategories = customCategoryDao.getAllSnapshot(),
            processedSms = processedSmsDao.getAllSnapshot()
        )
    }

    suspend fun clearAllData() {
        database.clearAllData()
    }

    suspend fun restoreAllData(snapshot: UserDataSnapshot) = database.withTransaction {
        database.clearAllData()
        if (snapshot.bankAccounts.isNotEmpty()) bankAccountDao.insertAll(snapshot.bankAccounts)
        if (snapshot.creditCards.isNotEmpty()) creditCardDao.insertAll(snapshot.creditCards)
        if (snapshot.recurringItems.isNotEmpty()) recurringDao.insertAll(snapshot.recurringItems)
        if (snapshot.borrowedItems.isNotEmpty()) borrowedDao.insertAll(snapshot.borrowedItems)
        if (snapshot.transactions.isNotEmpty()) transactionDao.insertAll(snapshot.transactions)
        if (snapshot.budgets.isNotEmpty()) budgetDao.insertAll(snapshot.budgets)
        if (snapshot.customCategories.isNotEmpty()) customCategoryDao.insertAll(snapshot.customCategories)
        if (snapshot.processedSms.isNotEmpty()) processedSmsDao.upsertAll(snapshot.processedSms)
    }
}
