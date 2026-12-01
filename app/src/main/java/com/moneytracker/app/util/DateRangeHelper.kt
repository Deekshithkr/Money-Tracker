package com.moneytracker.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class DateFilterType {
    MONTH,
    CUSTOM_RANGE,
    ALL_TIME
}

data class DateRangeFilter(
    val type: DateFilterType = DateFilterType.MONTH,
    val monthOffset: Int = 0, // 0 = current month, 1 = previous month, etc.
    val startMillis: Long = 0L,
    val endMillis: Long = Long.MAX_VALUE,
    val label: String = ""
)

object DateRangeHelper {

    fun monthRange(monthsBack: Int = 0, referenceMillis: Long = System.currentTimeMillis()): DateRangeFilter {
        val safeOffset = monthsBack.coerceAtLeast(0)
        val cal = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -safeOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis

        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val end = cal.timeInMillis

        val label = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(start))
        return DateRangeFilter(
            type = DateFilterType.MONTH,
            monthOffset = safeOffset,
            startMillis = start,
            endMillis = end,
            label = label
        )
    }

    fun customRange(fromMillis: Long, toMillis: Long): DateRangeFilter {
        val rawStart = minOf(fromMillis, toMillis)
        val rawEnd = maxOf(fromMillis, toMillis)

        val startCal = Calendar.getInstance().apply {
            timeInMillis = rawStart
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = rawEnd
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }

        val fmt = SimpleDateFormat("dd MMM yy", Locale.getDefault())
        val label = "${fmt.format(Date(startCal.timeInMillis))} - ${fmt.format(Date(endCal.timeInMillis))}"
        return DateRangeFilter(
            type = DateFilterType.CUSTOM_RANGE,
            monthOffset = 0,
            startMillis = startCal.timeInMillis,
            endMillis = endCal.timeInMillis,
            label = label
        )
    }

    fun allTimeRange(): DateRangeFilter {
        return DateRangeFilter(
            type = DateFilterType.ALL_TIME,
            monthOffset = 0,
            startMillis = 0L,
            endMillis = Long.MAX_VALUE,
            label = "All Time"
        )
    }

    fun previousMonthWindow(filter: DateRangeFilter): Pair<Long, Long>? {
        return when (filter.type) {
            DateFilterType.MONTH -> {
                val prev = monthRange(filter.monthOffset + 1)
                prev.startMillis to prev.endMillis
            }
            DateFilterType.CUSTOM_RANGE -> {
                val span = (filter.endMillis - filter.startMillis).coerceAtLeast(86_400_000L)
                val prevEnd = filter.startMillis - 1L
                val prevStart = prevEnd - span
                prevStart to prevEnd
            }
            DateFilterType.ALL_TIME -> null
        }
    }
}
