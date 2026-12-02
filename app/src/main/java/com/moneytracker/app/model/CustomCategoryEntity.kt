package com.moneytracker.app.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_categories")
data class CustomCategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val emoji: String = "🏷️",
    val colorHex: Long = 0xFF10B981,
    val isExpenseCategory: Boolean = true,
    val isForRecurring: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)
