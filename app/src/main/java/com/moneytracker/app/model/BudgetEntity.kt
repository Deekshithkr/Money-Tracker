package com.moneytracker.app.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val categoryName: String = OVERALL_KEY, // "OVERALL" or Category.name
    val monthlyLimit: Double,
    val alertThresholdPercent: Int = 80, // Notify when budget is almost complete (e.g. 80%)
    val lastNotifiedKey: String? = null, // e.g. "2026-12:NEAR" or "2026-12:OVER"
    val isActive: Boolean = true
) {
    val isOverall: Boolean
        get() = categoryName == OVERALL_KEY

    val categoryEnum: Category?
        get() = if (isOverall) null else runCatching { Category.valueOf(categoryName) }.getOrNull()

    val displayName: String
        get() = categoryEnum?.displayName ?: "Overall Monthly Budget"

    val displayEmoji: String
        get() = categoryEnum?.emoji ?: "🎯"

    companion object {
        const val OVERALL_KEY = "OVERALL"
    }
}
