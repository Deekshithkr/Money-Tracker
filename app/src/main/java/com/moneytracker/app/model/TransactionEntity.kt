package com.moneytracker.app.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val category: Category,
    val paymentMethod: PaymentMethod,
    val creditCardId: Long? = null,
    val bankAccountId: Long? = null,
    val bankName: String? = null,
    val dateMillis: Long = System.currentTimeMillis(),
    val note: String = "",
    val isRecurring: Boolean = false,
    val recurringItemId: Long? = null,
    val borrowedItemId: Long? = null,
    val smsHash: String? = null,
    val customCategoryName: String? = null,
    val customCategoryEmoji: String? = null
) {
    val displayCategoryName: String
        get() = customCategoryName?.takeIf { it.isNotBlank() } ?: category.displayName

    val displayCategoryEmoji: String
        get() = customCategoryEmoji?.takeIf { it.isNotBlank() } ?: category.emoji
}
