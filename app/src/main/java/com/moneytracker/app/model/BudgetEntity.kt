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

    val isCustomCategory: Boolean
        get() = categoryName.startsWith(CUSTOM_PREFIX)

    val customCategoryLabel: String?
        get() = if (isCustomCategory) {
            val raw = categoryName.removePrefix(CUSTOM_PREFIX)
            val idx = raw.indexOf('|')
            if (idx >= 0) raw.substring(idx + 1) else raw
        } else null

    val customCategoryEmoji: String?
        get() = if (isCustomCategory) {
            val raw = categoryName.removePrefix(CUSTOM_PREFIX)
            val idx = raw.indexOf('|')
            if (idx > 0) raw.substring(0, idx) else "🏷️"
        } else null

    val categoryEnum: Category?
        get() = if (isOverall || isCustomCategory) null else runCatching { Category.valueOf(categoryName) }.getOrNull()

    val displayName: String
        get() = categoryEnum?.displayName ?: customCategoryLabel ?: "Overall Monthly Budget"

    val displayEmoji: String
        get() = categoryEnum?.emoji ?: customCategoryEmoji ?: "🎯"

    companion object {
        const val OVERALL_KEY = "OVERALL"
        const val CUSTOM_PREFIX = "CUSTOM:"

        fun customKey(name: String, emoji: String = "🏷️"): String = "$CUSTOM_PREFIX$emoji|$name"
    }
}
