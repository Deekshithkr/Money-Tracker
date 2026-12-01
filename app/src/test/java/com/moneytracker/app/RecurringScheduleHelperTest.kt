package com.moneytracker.app

import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.RecurringFrequency
import com.moneytracker.app.model.RecurringItemEntity
import com.moneytracker.app.model.RecurringType
import com.moneytracker.app.util.RecurringPaymentState
import com.moneytracker.app.util.RecurringScheduleHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class RecurringScheduleHelperTest {

    private fun dateMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int = 12): Long {
        return Calendar.getInstance().apply {
            set(year, monthZeroBased, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `status is OVERDUE when due month passed without marking paid`() {
        val novDue = dateMillis(2026, Calendar.NOVEMBER, 10, 23)
        val decNow = dateMillis(2026, Calendar.DECEMBER, 1, 10)

        val loan = RecurringItemEntity(
            title = "Home Loan EMI",
            amount = 38500.0,
            recurringType = RecurringType.HOME_LOAN_EMI,
            dueDayOfMonth = 10,
            isLoan = true,
            hasEndDuration = true,
            totalTenureMonths = 12,
            paidTenureMonths = 2,
            nextDueDateMillis = novDue
        )

        val status = RecurringScheduleHelper.getStatus(loan, decNow)
        assertEquals(RecurringPaymentState.OVERDUE, status.state)
        assertEquals(1, status.monthsOverdue)
        assertEquals(10, loan.monthsLeftIncludingCurrent)
    }

    @Test
    fun `status becomes PAID_THIS_MONTH after advancing one cycle`() {
        val decDue = dateMillis(2026, Calendar.DECEMBER, 5, 23)
        val decNow = dateMillis(2026, Calendar.DECEMBER, 1, 10)
        val nextDue = RecurringScheduleHelper.advanceOneCycle(decDue, 5, RecurringFrequency.MONTHLY)

        val paidLoan = RecurringItemEntity(
            title = "Car Loan",
            amount = 14200.0,
            recurringType = RecurringType.CAR_LOAN_EMI,
            dueDayOfMonth = 5,
            isLoan = true,
            hasEndDuration = true,
            totalTenureMonths = 10,
            paidTenureMonths = 1,
            nextDueDateMillis = nextDue,
            lastPaidMillis = decNow
        )

        val status = RecurringScheduleHelper.getStatus(paidLoan, decNow)
        assertEquals(RecurringPaymentState.PAID_THIS_MONTH, status.state)
        assertEquals(9, paidLoan.monthsLeftIncludingCurrent)
    }

    @Test
    fun `rewinding cycle restores previous month due date on transaction delete`() {
        val decDue = dateMillis(2026, Calendar.DECEMBER, 15, 23)
        val janDue = RecurringScheduleHelper.advanceOneCycle(decDue, 15, RecurringFrequency.MONTHLY)
        val rewound = RecurringScheduleHelper.rewindOneCycle(janDue, 15, RecurringFrequency.MONTHLY)

        val calOriginal = Calendar.getInstance().apply { timeInMillis = decDue }
        val calRewound = Calendar.getInstance().apply { timeInMillis = rewound }

        assertEquals(calOriginal.get(Calendar.YEAR), calRewound.get(Calendar.YEAR))
        assertEquals(calOriginal.get(Calendar.MONTH), calRewound.get(Calendar.MONTH))
        assertEquals(15, calRewound.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `status is COMPLETED when all months are paid`() {
        val loan = RecurringItemEntity(
            title = "Phone EMI",
            amount = 4000.0,
            recurringType = RecurringType.PERSONAL_LOAN_EMI,
            dueDayOfMonth = 5,
            defaultPaymentMethod = PaymentMethod.CREDIT_CARD,
            isLoan = true,
            hasEndDuration = true,
            totalTenureMonths = 6,
            paidTenureMonths = 6,
            isActive = false
        )

        val status = RecurringScheduleHelper.getStatus(loan)
        assertEquals(RecurringPaymentState.COMPLETED, status.state)
        assertEquals(0, loan.monthsLeftIncludingCurrent)
    }
}
