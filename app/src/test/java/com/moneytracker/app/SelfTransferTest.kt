package com.moneytracker.app

import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.util.BankCashFlowCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfTransferTest {

    private val hdfc = BankAccountEntity(id = 1L, bankName = "HDFC Bank", initialBalance = 10000.0)
    private val sbi = BankAccountEntity(id = 2L, bankName = "SBI", initialBalance = 5000.0)
    private val icici = BankAccountEntity(id = 3L, bankName = "ICICI", initialBalance = 2000.0)

    @Test
    fun `self transfer shifts balance between banks without changing combined balance`() {
        val transfer = TransactionEntity(
            id = 101L,
            title = "Transfer: HDFC Bank → SBI",
            amount = 2500.0,
            type = TransactionType.TRANSFER,
            category = Category.OTHER,
            paymentMethod = PaymentMethod.UPI,
            bankAccountId = hdfc.id,
            bankName = hdfc.bankName,
            toBankAccountId = sbi.id,
            toBankName = sbi.bankName
        )

        assertTrue(transfer.isSelfTransfer)
        assertEquals("Self Transfer", transfer.displayCategoryName)
        assertEquals("⇄", transfer.displayCategoryEmoji)

        val txs = listOf(transfer)
        val hdfcMetrics = BankCashFlowCalculator.computeBankMetrics(hdfc, txs)
        val sbiMetrics = BankCashFlowCalculator.computeBankMetrics(sbi, txs)
        val combined = BankCashFlowCalculator.computeCombinedBalance(listOf(hdfc, sbi), txs)

        assertEquals(7500.0, hdfcMetrics.currentBalance, 0.001)
        assertEquals(2500.0, hdfcMetrics.allTimeOutflow, 0.001)
        assertEquals(0.0, hdfcMetrics.allTimeInflow, 0.001)

        assertEquals(7500.0, sbiMetrics.currentBalance, 0.001)
        assertEquals(2500.0, sbiMetrics.allTimeInflow, 0.001)
        assertEquals(0.0, sbiMetrics.allTimeOutflow, 0.001)

        // Combined balance across all banks remains 10,000 + 5,000 = 15,000
        assertEquals(15000.0, combined, 0.001)
    }

    @Test
    fun `selected bank filter matches both source and destination banks only`() {
        val transfer = TransactionEntity(
            id = 102L,
            title = "Self Transfer",
            amount = 1200.0,
            type = TransactionType.TRANSFER,
            category = Category.OTHER,
            paymentMethod = PaymentMethod.NET_BANKING,
            bankAccountId = hdfc.id,
            bankName = hdfc.bankName,
            toBankAccountId = sbi.id,
            toBankName = sbi.bankName
        )

        assertTrue(BankCashFlowCalculator.matchesSelectedBank(transfer, null))
        assertTrue(BankCashFlowCalculator.matchesSelectedBank(transfer, hdfc.id))
        assertTrue(BankCashFlowCalculator.matchesSelectedBank(transfer, sbi.id))
        assertFalse(BankCashFlowCalculator.matchesSelectedBank(transfer, icici.id))
    }

    @Test
    fun `credit card bill transfer without toBankAccountId only debits source bank`() {
        val ccBill = TransactionEntity(
            id = 103L,
            title = "Credit Card Bill Pay",
            amount = 3000.0,
            type = TransactionType.TRANSFER,
            category = Category.BILLS,
            paymentMethod = PaymentMethod.UPI,
            creditCardId = 9L,
            bankAccountId = hdfc.id,
            bankName = hdfc.bankName,
            toBankAccountId = null,
            toBankName = null
        )

        assertFalse(ccBill.isSelfTransfer)

        val txs = listOf(ccBill)
        val hdfcMetrics = BankCashFlowCalculator.computeBankMetrics(hdfc, txs)
        val sbiMetrics = BankCashFlowCalculator.computeBankMetrics(sbi, txs)
        val combined = BankCashFlowCalculator.computeCombinedBalance(listOf(hdfc, sbi), txs)

        assertEquals(7000.0, hdfcMetrics.currentBalance, 0.001)
        assertEquals(5000.0, sbiMetrics.currentBalance, 0.001)
        assertEquals(12000.0, combined, 0.001)
    }

    @Test
    fun `empty bank list combined balance ignores bank-to-bank self transfers`() {
        val income = TransactionEntity(
            id = 1L,
            title = "Salary",
            amount = 20000.0,
            type = TransactionType.INCOME,
            category = Category.SALARY,
            paymentMethod = PaymentMethod.NET_BANKING
        )
        val expense = TransactionEntity(
            id = 2L,
            title = "Groceries",
            amount = 1500.0,
            type = TransactionType.EXPENSE,
            category = Category.GROCERIES,
            paymentMethod = PaymentMethod.UPI
        )
        val selfTransfer = TransactionEntity(
            id = 3L,
            title = "Transfer",
            amount = 5000.0,
            type = TransactionType.TRANSFER,
            category = Category.OTHER,
            paymentMethod = PaymentMethod.UPI,
            bankAccountId = hdfc.id,
            toBankAccountId = sbi.id
        )

        val combined = BankCashFlowCalculator.computeCombinedBalance(emptyList(), listOf(income, expense, selfTransfer))
        assertEquals(18500.0, combined, 0.001)
    }
}
