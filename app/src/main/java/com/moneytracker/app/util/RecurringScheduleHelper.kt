package com.moneytracker.app.util

import com.moneytracker.app.model.RecurringFrequency
import com.moneytracker.app.model.RecurringItemEntity
import java.util.Calendar
import kotlin.math.abs

enum class RecurringPaymentState {
    OVERDUE,
    DUE_TODAY,
    DUE_SOON,
    UPCOMING,
    PAID_THIS_MONTH,
    COMPLETED
}

data class RecurringStatusInfo(
    val state: RecurringPaymentState,
    val badgeText: String,
    val detailText: String,
    val monthsOverdue: Int = 0,
    val daysOverdue: Int = 0
)

object RecurringScheduleHelper {

    fun computeInitialNextDueDate(
        dueDayOfMonth: Int,
        nowMillis: Long = System.currentTimeMillis(),
        alreadyPaidThisMonth: Boolean = false
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            if (alreadyPaidThisMonth) {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, 1)
            }
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, maxDay))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun advanceOneCycle(
        currentDueMillis: Long,
        dueDayOfMonth: Int,
        frequency: RecurringFrequency
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = currentDueMillis
            when (frequency) {
                RecurringFrequency.MONTHLY -> {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, 1)
                    val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                    set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, maxDay))
                }
                RecurringFrequency.YEARLY -> {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.YEAR, 1)
                    val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                    set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, maxDay))
                }
                RecurringFrequency.WEEKLY -> {
                    add(Calendar.WEEK_OF_YEAR, 1)
                }
            }
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun rewindOneCycle(
        currentDueMillis: Long,
        dueDayOfMonth: Int,
        frequency: RecurringFrequency
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = currentDueMillis
            when (frequency) {
                RecurringFrequency.MONTHLY -> {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -1)
                    val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                    set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, maxDay))
                }
                RecurringFrequency.YEARLY -> {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.YEAR, -1)
                    val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                    set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, maxDay))
                }
                RecurringFrequency.WEEKLY -> {
                    add(Calendar.WEEK_OF_YEAR, -1)
                }
            }
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun getStatus(
        item: RecurringItemEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): RecurringStatusInfo {
        if (!item.isActive || (item.hasEndDuration && item.totalTenureMonths > 0 && item.paidTenureMonths >= item.totalTenureMonths)) {
            return RecurringStatusInfo(
                state = RecurringPaymentState.COMPLETED,
                badgeText = "COMPLETED",
                detailText = "All ${item.totalTenureMonths} payments settled"
            )
        }

        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dueCal = Calendar.getInstance().apply { timeInMillis = item.nextDueDateMillis }

        val nowYearMonth = nowCal.get(Calendar.YEAR) * 12 + nowCal.get(Calendar.MONTH)
        val dueYearMonth = dueCal.get(Calendar.YEAR) * 12 + dueCal.get(Calendar.MONTH)

        val nowDayStart = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val dueDayStart = Calendar.getInstance().apply {
            timeInMillis = item.nextDueDateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val diffDays = ((dueDayStart - nowDayStart) / (24L * 60L * 60L * 1000L)).toInt()
        val monthDiff = nowYearMonth - dueYearMonth

        return when {
            monthDiff > 0 -> {
                val overdueDays = abs(diffDays).coerceAtLeast(1)
                val label = if (monthDiff == 1) "OVERDUE • Missed last month" else "OVERDUE • $monthDiff months unpaid"
                RecurringStatusInfo(
                    state = RecurringPaymentState.OVERDUE,
                    badgeText = "OVERDUE",
                    detailText = label,
                    monthsOverdue = monthDiff,
                    daysOverdue = overdueDays
                )
            }
            diffDays < 0 -> {
                val lateDays = abs(diffDays)
                RecurringStatusInfo(
                    state = RecurringPaymentState.OVERDUE,
                    badgeText = "OVERDUE",
                    detailText = if (lateDays == 1) "OVERDUE • 1 day past due" else "OVERDUE • $lateDays days past due",
                    monthsOverdue = 0,
                    daysOverdue = lateDays
                )
            }
            diffDays == 0 -> {
                RecurringStatusInfo(
                    state = RecurringPaymentState.DUE_TODAY,
                    badgeText = "DUE TODAY",
                    detailText = "Due today (${item.dueDayOfMonth}th)"
                )
            }
            dueYearMonth > nowYearMonth -> {
                RecurringStatusInfo(
                    state = RecurringPaymentState.PAID_THIS_MONTH,
                    badgeText = "PAID",
                    detailText = "Paid for this month"
                )
            }
            diffDays <= 3 -> {
                RecurringStatusInfo(
                    state = RecurringPaymentState.DUE_SOON,
                    badgeText = "DUE IN ${diffDays}D",
                    detailText = "Due in $diffDays day${if (diffDays > 1) "s" else ""}"
                )
            }
            else -> {
                RecurringStatusInfo(
                    state = RecurringPaymentState.UPCOMING,
                    badgeText = "UPCOMING",
                    detailText = "Due in $diffDays days"
                )
            }
        }
    }
}
