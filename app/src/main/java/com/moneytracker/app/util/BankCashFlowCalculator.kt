package com.moneytracker.app.util

import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType

data class BankAccountMetrics(
    val allTimeInflow: Double,
    val allTimeOutflow: Double,
    val allTimeNet: Double,
    val currentBalance: Double,
    val periodInflow: Double,
    val periodOutflow: Double,
    val periodNetCashFlow: Double
)

/**
 * Pure calculation helpers for bank cash flow and running balances, including
 * bank-to-bank self transfers (TransactionType.TRANSFER with toBankAccountId != null).
 */
object BankCashFlowCalculator {

    fun bankInflow(bankId: Long, transactions: List<TransactionEntity>): Double =
        transactions.filter { tx ->
            (tx.bankAccountId == bankId && tx.type == TransactionType.INCOME) ||
                (tx.toBankAccountId == bankId && tx.type == TransactionType.TRANSFER)
        }.sumOf { it.amount }

    fun bankOutflow(bankId: Long, transactions: List<TransactionEntity>): Double =
        transactions.filter { tx ->
            tx.bankAccountId == bankId &&
                (tx.type == TransactionType.EXPENSE || tx.type == TransactionType.TRANSFER)
        }.sumOf { it.amount }

    fun computeBankMetrics(
        bank: BankAccountEntity,
        allTransactions: List<TransactionEntity>,
        periodTransactions: List<TransactionEntity> = allTransactions
    ): BankAccountMetrics {
        val allIn = bankInflow(bank.id, allTransactions)
        val allOut = bankOutflow(bank.id, allTransactions)
        val allNet = allIn - allOut
        val periodIn = bankInflow(bank.id, periodTransactions)
        val periodOut = bankOutflow(bank.id, periodTransactions)
        return BankAccountMetrics(
            allTimeInflow = allIn,
            allTimeOutflow = allOut,
            allTimeNet = allNet,
            currentBalance = bank.initialBalance + allNet,
            periodInflow = periodIn,
            periodOutflow = periodOut,
            periodNetCashFlow = periodIn - periodOut
        )
    }

    fun computeCombinedBalance(
        banks: List<BankAccountEntity>,
        allTransactions: List<TransactionEntity>
    ): Double {
        if (banks.isNotEmpty()) {
            return banks.sumOf { bank ->
                computeBankMetrics(bank, allTransactions).currentBalance
            }
        }
        val incomeAll = allTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val expenseAll = allTransactions.filter {
            it.type == TransactionType.EXPENSE ||
                (it.type == TransactionType.TRANSFER && it.toBankAccountId == null)
        }.sumOf { it.amount }
        return incomeAll - expenseAll
    }

    fun matchesSelectedBank(tx: TransactionEntity, selectedBankId: Long?): Boolean {
        return selectedBankId == null ||
            tx.bankAccountId == selectedBankId ||
            tx.toBankAccountId == selectedBankId
    }
}
