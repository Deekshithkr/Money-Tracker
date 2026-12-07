package com.moneytracker.app.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "processed_sms")
data class ProcessedSmsEntity(
    @PrimaryKey
    val smsHash: String,
    val sender: String,
    val body: String,
    val dateMillis: Long,
    val parsedAmount: Double,
    val detectedType: TransactionType,
    val detectedMethod: PaymentMethod,
    val detectedMerchant: String,
    val detectedBankName: String? = null,
    val detectedCardLast4: String? = null,
    val isAdded: Boolean = false,
    val isDismissed: Boolean = false,
    val linkedTransactionId: Long? = null
) {
    val isEmail: Boolean
        get() = smsHash.startsWith("EMAIL:")

    val sourceLabel: String
        get() = if (isEmail) "MAIL" else "SMS"

    val displaySender: String
        get() = sender.removePrefix("EMAIL • ").trim()
}
