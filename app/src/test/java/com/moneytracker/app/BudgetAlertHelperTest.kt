package com.moneytracker.app

import com.moneytracker.app.model.BudgetEntity
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.notification.BudgetAlertHelper
import com.moneytracker.app.notification.BudgetStatusState
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetAlertHelperTest {

    private fun tx(
        amount: Double,
        type: TransactionType = TransactionType.EXPENSE,
        category: Category = Category.FOOD
    ) = TransactionEntity(
        title = "Sample",
        amount = amount,
        type = type,
        category = category,
        paymentMethod = PaymentMethod.UPI
    )

    @Test
    fun `overall budget evaluates SAFE, ALMOST_COMPLETE, and EXCEEDED accurately`() {
        val overallBudget = BudgetEntity(
            id = 1L,
            categoryName = BudgetEntity.OVERALL_KEY,
            monthlyLimit = 10000.0,
            alertThresholdPercent = 80
        )

        // Safe: 50% spent (income ignored)
        val safeInfo = BudgetAlertHelper.evaluateBudget(
            overallBudget,
            listOf(tx(5000.0), tx(25000.0, type = TransactionType.INCOME, category = Category.SALARY))
        )
        assertEquals(BudgetStatusState.SAFE, safeInfo.state)
        assertEquals(50, safeInfo.percentUsed)
        assertEquals(5000.0, safeInfo.remainingAmount, 0.01)

        // Almost complete: 85% >= 80% threshold
        val nearInfo = BudgetAlertHelper.evaluateBudget(
            overallBudget,
            listOf(tx(6000.0), tx(2500.0, category = Category.SHOPPING))
        )
        assertEquals(BudgetStatusState.ALMOST_COMPLETE, nearInfo.state)
        assertEquals(85, nearInfo.percentUsed)
        assertEquals(1500.0, nearInfo.remainingAmount, 0.01)

        // Exceeded: 120% >= 100%
        val overInfo = BudgetAlertHelper.evaluateBudget(
            overallBudget,
            listOf(tx(12000.0))
        )
        assertEquals(BudgetStatusState.EXCEEDED, overInfo.state)
        assertEquals(120, overInfo.percentUsed)
        assertEquals(0.0, overInfo.remainingAmount, 0.01)
    }

    @Test
    fun `category budget sums only matching expense category`() {
        val foodBudget = BudgetEntity(
            id = 2L,
            categoryName = Category.FOOD.name,
            monthlyLimit = 4000.0,
            alertThresholdPercent = 75
        )

        val info = BudgetAlertHelper.evaluateBudget(
            foodBudget,
            listOf(
                tx(3200.0, category = Category.FOOD),
                tx(5000.0, category = Category.TRANSPORT)
            )
        )

        assertEquals(3200.0, info.spentAmount, 0.01)
        assertEquals(80, info.percentUsed)
        assertEquals(BudgetStatusState.ALMOST_COMPLETE, info.state)
    }

    @Test
    fun `custom category budget matches only matching customCategoryName`() {
        val petBudget = BudgetEntity(
            id = 3L,
            categoryName = BudgetEntity.customKey("Pet Care", "🐾"),
            monthlyLimit = 2000.0,
            alertThresholdPercent = 80
        )

        val petTx = TransactionEntity(
            title = "Vet visit",
            amount = 1700.0,
            type = TransactionType.EXPENSE,
            category = Category.OTHER,
            paymentMethod = PaymentMethod.UPI,
            customCategoryName = "Pet Care",
            customCategoryEmoji = "🐾"
        )

        val info = BudgetAlertHelper.evaluateBudget(
            petBudget,
            listOf(petTx, tx(500.0, category = Category.OTHER))
        )

        assertEquals(1700.0, info.spentAmount, 0.01)
        assertEquals(85, info.percentUsed)
        assertEquals(BudgetStatusState.ALMOST_COMPLETE, info.state)
    }
}
