package com.moneytracker.app.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class RecurringType(val displayName: String, val isCredit: Boolean) {
    SALARY("Salary Inflow", isCredit = true),
    RENTAL_INCOME("Rental Income", isCredit = true),
    FREELANCE_RETAINER("Freelance Retainer", isCredit = true),
    HOME_LOAN_EMI("Home Loan EMI", isCredit = false),
    CAR_LOAN_EMI("Car Loan EMI", isCredit = false),
    PERSONAL_LOAN_EMI("Personal Loan EMI", isCredit = false),
    SUBSCRIPTION("Subscription (Netflix/Spotify/etc)", isCredit = false),
    HOUSE_RENT("House Rent", isCredit = false),
    UTILITY_BILL("Utility Bill (WiFi/Electricity)", isCredit = false),
    SIP_INVESTMENT("SIP / Mutual Fund", isCredit = false)
}

enum class RecurringFrequency(val displayName: String) {
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    WEEKLY("Weekly")
}

@Entity(tableName = "recurring_items")
data class RecurringItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val amount: Double,
    val recurringType: RecurringType,
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val dueDayOfMonth: Int, // 1 - 31
    val defaultPaymentMethod: PaymentMethod = PaymentMethod.UPI,
    val linkedCreditCardId: Long? = null,
    val linkedBankAccountId: Long? = null,

    // Duration & Loan tracking details
    val isLoan: Boolean = false,
    val hasEndDuration: Boolean = true,
    val totalTenureMonths: Int = 0,
    val paidTenureMonths: Int = 0,
    val originalLoanAmount: Double = 0.0,
    val interestRatePercent: Double = 0.0,

    val nextDueDateMillis: Long = System.currentTimeMillis(),
    val lastPaidMillis: Long? = null,
    val isActive: Boolean = true,
    val customCategoryName: String? = null,
    val customCategoryEmoji: String? = null
) {
    val monthsLeftIncludingCurrent: Int
        get() = if (hasEndDuration && totalTenureMonths > 0) {
            (totalTenureMonths - paidTenureMonths).coerceAtLeast(0)
        } else {
            0
        }

    val displayTypeName: String
        get() = customCategoryName?.takeIf { it.isNotBlank() } ?: recurringType.displayName

    val displayTypeEmoji: String
        get() = customCategoryEmoji?.takeIf { it.isNotBlank() } ?: if (recurringType.isCredit) "💰" else "🔄"
}
