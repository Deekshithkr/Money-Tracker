package com.moneytracker.app.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.moneytracker.app.MainActivity
import com.moneytracker.app.R
import com.moneytracker.app.model.BudgetEntity
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import java.util.Calendar
import java.util.Locale

enum class BudgetStatusState {
    SAFE,
    ALMOST_COMPLETE,
    EXCEEDED
}

data class BudgetProgressInfo(
    val budget: BudgetEntity,
    val spentAmount: Double,
    val progressRatio: Float,
    val percentUsed: Int,
    val remainingAmount: Double,
    val state: BudgetStatusState
)

object BudgetAlertHelper {
    const val CHANNEL_ID = "budget_threshold_alerts"

    fun evaluateBudget(budget: BudgetEntity, currentMonthExpenses: List<TransactionEntity>): BudgetProgressInfo {
        val spent = when {
            budget.isOverall -> {
                currentMonthExpenses.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            }
            budget.isCustomCategory -> {
                val customLabel = budget.customCategoryLabel
                currentMonthExpenses
                    .filter {
                        it.type == TransactionType.EXPENSE &&
                            !customLabel.isNullOrBlank() &&
                            it.customCategoryName.equals(customLabel, ignoreCase = true)
                    }
                    .sumOf { it.amount }
            }
            else -> {
                val targetCat = budget.categoryEnum
                currentMonthExpenses
                    .filter {
                        it.type == TransactionType.EXPENSE &&
                            it.customCategoryName.isNullOrBlank() &&
                            it.category == targetCat
                    }
                    .sumOf { it.amount }
            }
        }
        val limit = budget.monthlyLimit.coerceAtLeast(1.0)
        val ratio = (spent / limit).toFloat().coerceAtLeast(0f)
        val percent = ((spent / limit) * 100).toInt()
        val remaining = (budget.monthlyLimit - spent).coerceAtLeast(0.0)
        val state = when {
            percent >= 100 -> BudgetStatusState.EXCEEDED
            percent >= budget.alertThresholdPercent -> BudgetStatusState.ALMOST_COMPLETE
            else -> BudgetStatusState.SAFE
        }
        return BudgetProgressInfo(
            budget = budget,
            spentAmount = spent,
            progressRatio = ratio.coerceIn(0f, 1f),
            percentUsed = percent,
            remainingAmount = remaining,
            state = state
        )
    }

    fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun checkAndNotifyIfNeeded(
        context: Context,
        budgets: List<BudgetEntity>,
        allTransactions: List<TransactionEntity>
    ): List<Pair<BudgetEntity, String>> {
        val notified = mutableListOf<Pair<BudgetEntity, String>>()
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthStart = cal.timeInMillis
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        val monthEnd = cal.timeInMillis

        val monthExpenses = allTransactions.filter {
            it.type == TransactionType.EXPENSE && it.dateMillis in monthStart..monthEnd
        }
        val mKey = currentMonthKey(now)

        budgets.filter { it.isActive && it.monthlyLimit > 0 }.forEach { budget ->
            val info = evaluateBudget(budget, monthExpenses)
            val tierKey = when (info.state) {
                BudgetStatusState.EXCEEDED -> "$mKey:OVER"
                BudgetStatusState.ALMOST_COMPLETE -> "$mKey:NEAR"
                BudgetStatusState.SAFE -> null
            }

            if (tierKey != null && budget.lastNotifiedKey != tierKey) {
                val alreadyExceededThisMonth = budget.lastNotifiedKey == "$mKey:OVER"
                if (!alreadyExceededThisMonth) {
                    showBudgetNotification(context, info)
                    notified.add(budget to tierKey)
                }
            }
        }
        return notified
    }

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Budget Threshold Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a monthly or category budget is almost complete or exceeded"
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    private fun showBudgetNotification(context: Context, info: BudgetProgressInfo) {
        createNotificationChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            5000 + info.budget.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isOver = info.state == BudgetStatusState.EXCEEDED
        val title = if (isOver) {
            "Budget Exceeded: ${info.budget.displayName}"
        } else {
            "Budget Almost Complete: ${info.budget.displayName}"
        }
        val body = if (isOver) {
            "You have spent ₹%,.0f (${info.percentUsed}%%) against your ₹%,.0f limit.".format(
                info.spentAmount, info.budget.monthlyLimit
            )
        } else {
            "You have used ${info.percentUsed}%% (₹%,.0f) of your ₹%,.0f budget. ₹%,.0f remaining.".format(
                info.spentAmount, info.budget.monthlyLimit, info.remainingAmount
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_wallet)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(5000 + info.budget.id.toInt(), notification)
        } catch (_: SecurityException) {
            // Notification permission not yet granted
        }
    }
}
