package com.moneytracker.app.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.BankAccountType
import com.moneytracker.app.model.BorrowedItemEntity
import com.moneytracker.app.model.BudgetEntity
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.model.CustomCategoryEntity
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.model.RecurringFrequency
import com.moneytracker.app.model.RecurringItemEntity
import com.moneytracker.app.model.RecurringType
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UserProfile(
    val isSignedIn: Boolean = false,
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = ""
)

data class AppBackupPreferences(
    val currencySymbol: String = "₹",
    val appLockEnabled: Boolean = true,
    val lockOnBackgroundEnabled: Boolean = true,
    val maskBalancesEnabled: Boolean = true
)

data class UserDataSnapshot(
    val transactions: List<TransactionEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val creditCards: List<CreditCardEntity> = emptyList(),
    val recurringItems: List<RecurringItemEntity> = emptyList(),
    val borrowedItems: List<BorrowedItemEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val customCategories: List<CustomCategoryEntity> = emptyList(),
    val processedSms: List<ProcessedSmsEntity> = emptyList(),
    val appPreferences: AppBackupPreferences? = null
)

object GoogleAuthDriveHelper {
    private const val PREFS_NAME = "money_tracker_user_prefs"
    private const val KEY_SIGNED_IN = "is_signed_in"
    private const val KEY_NAME = "user_name"
    private const val KEY_EMAIL = "user_email"
    private const val KEY_PHOTO = "user_photo"
    private const val KEY_DRIVE_LAST_BACKUP = "drive_last_backup"

    fun getGoogleSignInClient(context: Context): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .requestScopes(Scope("https://www.googleapis.com/auth/drive.file"))
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun saveUserAccount(context: Context, account: GoogleSignInAccount) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_SIGNED_IN, true)
            .putString(KEY_NAME, account.displayName ?: "")
            .putString(KEY_EMAIL, account.email ?: "")
            .putString(KEY_PHOTO, account.photoUrl?.toString() ?: "")
            .apply()
    }

    fun getUserProfile(context: Context): UserProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isSignedIn = prefs.getBoolean(KEY_SIGNED_IN, false)
        val email = prefs.getString(KEY_EMAIL, "") ?: ""
        val name = prefs.getString(KEY_NAME, "") ?: ""
        val photo = prefs.getString(KEY_PHOTO, "") ?: ""
        if (isSignedIn && email.isNotBlank()) {
            return UserProfile(
                isSignedIn = true,
                displayName = name.ifBlank { "User" },
                email = email,
                photoUrl = photo
            )
        }
        val lastAccount = try {
            GoogleSignIn.getLastSignedInAccount(context)
        } catch (_: Exception) { null }
        if (lastAccount != null) {
            return UserProfile(
                isSignedIn = true,
                displayName = lastAccount.displayName ?: "Google User",
                email = lastAccount.email ?: "",
                photoUrl = lastAccount.photoUrl?.toString() ?: ""
            )
        }
        return UserProfile()
    }

    fun signOut(context: Context, onComplete: () -> Unit) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        try {
            getGoogleSignInClient(context).signOut().addOnCompleteListener {
                onComplete()
            }
        } catch (_: Exception) {
            onComplete()
        }
    }

    fun getLastDriveBackupTime(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_DRIVE_LAST_BACKUP, 0L)
    }

    fun setLastDriveBackupTime(context: Context, timeMillis: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_DRIVE_LAST_BACKUP, timeMillis)
            .apply()
    }

    fun buildBackupJsonString(
        transactions: List<TransactionEntity>,
        bankAccounts: List<BankAccountEntity>,
        creditCards: List<CreditCardEntity>,
        recurringItems: List<RecurringItemEntity>,
        borrowedItems: List<BorrowedItemEntity>,
        budgets: List<BudgetEntity> = emptyList(),
        customCategories: List<CustomCategoryEntity> = emptyList(),
        processedSms: List<ProcessedSmsEntity> = emptyList(),
        appPreferences: AppBackupPreferences? = null
    ): String {
        val root = JSONObject()
        val now = System.currentTimeMillis()
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(now))

        root.put("version", 7)
        root.put("app", "MoneyTracker")
        root.put("backupDate", dateStr)
        root.put("timestamp", now)

        // Transactions
        val txArr = JSONArray()
        transactions.forEach { tx ->
            val obj = JSONObject()
            obj.put("id", tx.id)
            obj.put("title", tx.title)
            obj.put("amount", tx.amount)
            obj.put("type", tx.type.name)
            obj.put("category", tx.category.name)
            obj.put("customCategoryName", tx.customCategoryName ?: JSONObject.NULL)
            obj.put("customCategoryEmoji", tx.customCategoryEmoji ?: JSONObject.NULL)
            obj.put("paymentMethod", tx.paymentMethod.name)
            obj.put("bankAccountId", tx.bankAccountId ?: JSONObject.NULL)
            obj.put("bankName", tx.bankName ?: JSONObject.NULL)
            obj.put("toBankAccountId", tx.toBankAccountId ?: JSONObject.NULL)
            obj.put("toBankName", tx.toBankName ?: JSONObject.NULL)
            obj.put("creditCardId", tx.creditCardId ?: JSONObject.NULL)
            obj.put("dateMillis", tx.dateMillis)
            obj.put("note", tx.note)
            obj.put("isRecurring", tx.isRecurring)
            obj.put("recurringItemId", tx.recurringItemId ?: JSONObject.NULL)
            obj.put("borrowedItemId", tx.borrowedItemId ?: JSONObject.NULL)
            obj.put("smsHash", tx.smsHash ?: JSONObject.NULL)
            txArr.put(obj)
        }
        root.put("transactions", txArr)

        // Banks
        val bankArr = JSONArray()
        bankAccounts.forEach { bank ->
            val obj = JSONObject()
            obj.put("id", bank.id)
            obj.put("bankName", bank.bankName)
            obj.put("accountHolder", bank.accountHolder)
            obj.put("accountNumberLast4", bank.accountNumberLast4)
            obj.put("accountType", bank.accountType.name)
            obj.put("initialBalance", bank.initialBalance)
            obj.put("colorHex", bank.colorHex)
            obj.put("isPrimary", bank.isPrimary)
            obj.put("createdAtMillis", bank.createdAtMillis)
            bankArr.put(obj)
        }
        root.put("bankAccounts", bankArr)

        // Credit Cards
        val cardArr = JSONArray()
        creditCards.forEach { card ->
            val obj = JSONObject()
            obj.put("id", card.id)
            obj.put("cardName", card.cardName)
            obj.put("bankName", card.bankName)
            obj.put("last4Digits", card.last4Digits)
            obj.put("creditLimit", card.creditLimit)
            obj.put("billingCycleDay", card.billingCycleDay)
            obj.put("paymentDueDay", card.paymentDueDay)
            obj.put("cardGradientStart", card.cardGradientStart)
            obj.put("cardGradientEnd", card.cardGradientEnd)
            obj.put("network", card.network)
            cardArr.put(obj)
        }
        root.put("creditCards", cardArr)

        // Recurring
        val recArr = JSONArray()
        recurringItems.forEach { rec ->
            val obj = JSONObject()
            obj.put("id", rec.id)
            obj.put("title", rec.title)
            obj.put("amount", rec.amount)
            obj.put("recurringType", rec.recurringType.name)
            obj.put("customCategoryName", rec.customCategoryName ?: JSONObject.NULL)
            obj.put("customCategoryEmoji", rec.customCategoryEmoji ?: JSONObject.NULL)
            obj.put("frequency", rec.frequency.name)
            obj.put("dueDayOfMonth", rec.dueDayOfMonth)
            obj.put("defaultPaymentMethod", rec.defaultPaymentMethod.name)
            obj.put("isActive", rec.isActive)
            obj.put("isLoan", rec.isLoan)
            obj.put("hasEndDuration", rec.hasEndDuration)
            obj.put("totalTenureMonths", rec.totalTenureMonths)
            obj.put("paidTenureMonths", rec.paidTenureMonths)
            obj.put("originalLoanAmount", rec.originalLoanAmount)
            obj.put("interestRatePercent", rec.interestRatePercent)
            obj.put("nextDueDateMillis", rec.nextDueDateMillis)
            obj.put("lastPaidMillis", rec.lastPaidMillis ?: JSONObject.NULL)
            obj.put("linkedBankAccountId", rec.linkedBankAccountId ?: JSONObject.NULL)
            obj.put("linkedCreditCardId", rec.linkedCreditCardId ?: JSONObject.NULL)
            recArr.put(obj)
        }
        root.put("recurringItems", recArr)

        // Borrowed / Lent
        val borrowedArr = JSONArray()
        borrowedItems.forEach { b ->
            val obj = JSONObject()
            obj.put("id", b.id)
            obj.put("personName", b.personName)
            obj.put("totalAmount", b.totalAmount)
            obj.put("amountReceived", b.amountReceived)
            obj.put("receiveMethod", b.receiveMethod)
            obj.put("dueDateMillis", b.dueDateMillis)
            obj.put("dateMillis", b.dateMillis)
            obj.put("isSplit", b.isSplit)
            obj.put("splitCount", b.splitCount)
            obj.put("splitDetails", b.splitDetails)
            obj.put("isSettled", b.isSettled)
            obj.put("notes", b.notes)
            obj.put("lentMethod", b.lentMethod)
            obj.put("lentBankAccountId", b.lentBankAccountId ?: JSONObject.NULL)
            obj.put("lentBankName", b.lentBankName ?: JSONObject.NULL)
            obj.put("splitMode", b.splitMode)
            obj.put("myShareAmount", b.myShareAmount)
            borrowedArr.put(obj)
        }
        root.put("borrowedItems", borrowedArr)

        // Budgets
        val budgetArr = JSONArray()
        budgets.forEach { b ->
            val obj = JSONObject()
            obj.put("id", b.id)
            obj.put("categoryName", b.categoryName)
            obj.put("monthlyLimit", b.monthlyLimit)
            obj.put("alertThresholdPercent", b.alertThresholdPercent)
            obj.put("lastNotifiedKey", b.lastNotifiedKey ?: JSONObject.NULL)
            obj.put("isActive", b.isActive)
            budgetArr.put(obj)
        }
        root.put("budgets", budgetArr)

        // Custom Categories
        val customCatArr = JSONArray()
        customCategories.forEach { c ->
            val obj = JSONObject()
            obj.put("id", c.id)
            obj.put("name", c.name)
            obj.put("emoji", c.emoji)
            obj.put("colorHex", c.colorHex)
            obj.put("isExpenseCategory", c.isExpenseCategory)
            obj.put("isForRecurring", c.isForRecurring)
            obj.put("createdAtMillis", c.createdAtMillis)
            customCatArr.put(obj)
        }
        root.put("customCategories", customCatArr)

        // Processed SMS
        val smsArr = JSONArray()
        processedSms.forEach { s ->
            val obj = JSONObject()
            obj.put("smsHash", s.smsHash)
            obj.put("sender", s.sender)
            obj.put("body", s.body)
            obj.put("dateMillis", s.dateMillis)
            obj.put("parsedAmount", s.parsedAmount)
            obj.put("detectedType", s.detectedType.name)
            obj.put("detectedMethod", s.detectedMethod.name)
            obj.put("detectedMerchant", s.detectedMerchant)
            obj.put("detectedBankName", s.detectedBankName ?: JSONObject.NULL)
            obj.put("detectedCardLast4", s.detectedCardLast4 ?: JSONObject.NULL)
            obj.put("isAdded", s.isAdded)
            obj.put("isDismissed", s.isDismissed)
            obj.put("linkedTransactionId", s.linkedTransactionId ?: JSONObject.NULL)
            smsArr.put(obj)
        }
        root.put("processedSms", smsArr)

        // App Preferences
        if (appPreferences != null) {
            val prefObj = JSONObject()
            prefObj.put("currencySymbol", appPreferences.currencySymbol)
            prefObj.put("appLockEnabled", appPreferences.appLockEnabled)
            prefObj.put("lockOnBackgroundEnabled", appPreferences.lockOnBackgroundEnabled)
            prefObj.put("maskBalancesEnabled", appPreferences.maskBalancesEnabled)
            root.put("appPreferences", prefObj)
        }

        return root.toString(2)
    }

    fun saveBackupToUri(
        context: Context,
        uri: Uri,
        snapshot: UserDataSnapshot
    ): Boolean {
        return try {
            val json = buildBackupJsonString(
                transactions = snapshot.transactions,
                bankAccounts = snapshot.bankAccounts,
                creditCards = snapshot.creditCards,
                recurringItems = snapshot.recurringItems,
                borrowedItems = snapshot.borrowedItems,
                budgets = snapshot.budgets,
                customCategories = snapshot.customCategories,
                processedSms = snapshot.processedSms,
                appPreferences = snapshot.appPreferences
            )
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return false
            setLastDriveBackupTime(context, System.currentTimeMillis())
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun createBackupJsonFile(
        context: Context,
        snapshot: UserDataSnapshot
    ): File? {
        val now = System.currentTimeMillis()
        val json = buildBackupJsonString(
            transactions = snapshot.transactions,
            bankAccounts = snapshot.bankAccounts,
            creditCards = snapshot.creditCards,
            recurringItems = snapshot.recurringItems,
            borrowedItems = snapshot.borrowedItems,
            budgets = snapshot.budgets,
            customCategories = snapshot.customCategories,
            processedSms = snapshot.processedSms,
            appPreferences = snapshot.appPreferences
        )
        val timestampStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date(now))
        val file = File(context.cacheDir, "MoneyTracker_Backup_$timestampStr.json")
        return try {
            FileOutputStream(file).use { fos ->
                fos.write(json.toByteArray(Charsets.UTF_8))
            }
            setLastDriveBackupTime(context, now)
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun parseBackupJson(jsonString: String): UserDataSnapshot? {
        return try {
            val root = JSONObject(jsonString)

            val txList = mutableListOf<TransactionEntity>()
            val txArr = root.optJSONArray("transactions")
            if (txArr != null) {
                for (i in 0 until txArr.length()) {
                    val obj = txArr.getJSONObject(i)
                    txList.add(
                        TransactionEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.optString("title", "Transaction"),
                            amount = obj.optDouble("amount", 0.0),
                            type = try { TransactionType.valueOf(obj.optString("type", "EXPENSE")) } catch (_: Exception) { TransactionType.EXPENSE },
                            category = try { Category.valueOf(obj.optString("category", "OTHER")) } catch (_: Exception) { Category.OTHER },
                            customCategoryName = if (obj.has("customCategoryName") && !obj.isNull("customCategoryName")) obj.optString("customCategoryName") else null,
                            customCategoryEmoji = if (obj.has("customCategoryEmoji") && !obj.isNull("customCategoryEmoji")) obj.optString("customCategoryEmoji") else null,
                            paymentMethod = try { PaymentMethod.valueOf(obj.optString("paymentMethod", "UPI")) } catch (_: Exception) { PaymentMethod.UPI },
                            bankAccountId = if (obj.has("bankAccountId") && !obj.isNull("bankAccountId")) obj.optLong("bankAccountId") else null,
                            bankName = if (obj.has("bankName") && !obj.isNull("bankName")) obj.optString("bankName") else null,
                            toBankAccountId = if (obj.has("toBankAccountId") && !obj.isNull("toBankAccountId")) obj.optLong("toBankAccountId") else null,
                            toBankName = if (obj.has("toBankName") && !obj.isNull("toBankName")) obj.optString("toBankName") else null,
                            creditCardId = if (obj.has("creditCardId") && !obj.isNull("creditCardId")) obj.optLong("creditCardId") else null,
                            dateMillis = obj.optLong("dateMillis", System.currentTimeMillis()),
                            note = obj.optString("note", ""),
                            isRecurring = obj.optBoolean("isRecurring", false),
                            recurringItemId = if (obj.has("recurringItemId") && !obj.isNull("recurringItemId")) obj.optLong("recurringItemId") else null,
                            borrowedItemId = if (obj.has("borrowedItemId") && !obj.isNull("borrowedItemId")) obj.optLong("borrowedItemId") else null,
                            smsHash = if (obj.has("smsHash") && !obj.isNull("smsHash")) obj.optString("smsHash") else null
                        )
                    )
                }
            }

            val bankList = mutableListOf<BankAccountEntity>()
            val bankArr = root.optJSONArray("bankAccounts")
            if (bankArr != null) {
                for (i in 0 until bankArr.length()) {
                    val obj = bankArr.getJSONObject(i)
                    bankList.add(
                        BankAccountEntity(
                            id = obj.optLong("id", 0L),
                            bankName = obj.optString("bankName", "Bank"),
                            accountHolder = obj.optString("accountHolder", ""),
                            accountNumberLast4 = obj.optString("accountNumberLast4", ""),
                            accountType = try { BankAccountType.valueOf(obj.optString("accountType", "SAVINGS")) } catch (_: Exception) { BankAccountType.SAVINGS },
                            initialBalance = obj.optDouble("initialBalance", 0.0),
                            colorHex = obj.optString("colorHex", "#10B981"),
                            isPrimary = obj.optBoolean("isPrimary", false),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }

            val cardList = mutableListOf<CreditCardEntity>()
            val cardArr = root.optJSONArray("creditCards")
            if (cardArr != null) {
                for (i in 0 until cardArr.length()) {
                    val obj = cardArr.getJSONObject(i)
                    cardList.add(
                        CreditCardEntity(
                            id = obj.optLong("id", 0L),
                            cardName = obj.optString("cardName", "Card"),
                            bankName = obj.optString("bankName", ""),
                            last4Digits = obj.optString("last4Digits", "0000"),
                            creditLimit = obj.optDouble("creditLimit", 50000.0),
                            billingCycleDay = obj.optInt("billingCycleDay", 1),
                            paymentDueDay = obj.optInt("paymentDueDay", 20),
                            cardGradientStart = obj.optLong("cardGradientStart", 0xFF161E29),
                            cardGradientEnd = obj.optLong("cardGradientEnd", 0xFF1F2A3A),
                            network = obj.optString("network", "VISA")
                        )
                    )
                }
            }

            val recList = mutableListOf<RecurringItemEntity>()
            val recArr = root.optJSONArray("recurringItems")
            if (recArr != null) {
                for (i in 0 until recArr.length()) {
                    val obj = recArr.getJSONObject(i)
                    recList.add(
                        RecurringItemEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.optString("title", "Recurring"),
                            amount = obj.optDouble("amount", 0.0),
                            recurringType = try { RecurringType.valueOf(obj.optString("recurringType", "SUBSCRIPTION")) } catch (_: Exception) { RecurringType.SUBSCRIPTION },
                            customCategoryName = if (obj.has("customCategoryName") && !obj.isNull("customCategoryName")) obj.optString("customCategoryName") else null,
                            customCategoryEmoji = if (obj.has("customCategoryEmoji") && !obj.isNull("customCategoryEmoji")) obj.optString("customCategoryEmoji") else null,
                            frequency = try { RecurringFrequency.valueOf(obj.optString("frequency", "MONTHLY")) } catch (_: Exception) { RecurringFrequency.MONTHLY },
                            dueDayOfMonth = obj.optInt("dueDayOfMonth", 1),
                            defaultPaymentMethod = try { PaymentMethod.valueOf(obj.optString("defaultPaymentMethod", "UPI")) } catch (_: Exception) { PaymentMethod.UPI },
                            isActive = obj.optBoolean("isActive", true),
                            isLoan = obj.optBoolean("isLoan", false),
                            hasEndDuration = obj.optBoolean("hasEndDuration", true),
                            totalTenureMonths = obj.optInt("totalTenureMonths", 0),
                            paidTenureMonths = obj.optInt("paidTenureMonths", 0),
                            originalLoanAmount = obj.optDouble("originalLoanAmount", 0.0),
                            interestRatePercent = obj.optDouble("interestRatePercent", 0.0),
                            nextDueDateMillis = obj.optLong("nextDueDateMillis", System.currentTimeMillis()),
                            lastPaidMillis = if (obj.has("lastPaidMillis") && !obj.isNull("lastPaidMillis")) obj.optLong("lastPaidMillis") else null,
                            linkedBankAccountId = if (obj.has("linkedBankAccountId") && !obj.isNull("linkedBankAccountId")) obj.optLong("linkedBankAccountId") else null,
                            linkedCreditCardId = if (obj.has("linkedCreditCardId") && !obj.isNull("linkedCreditCardId")) obj.optLong("linkedCreditCardId") else null
                        )
                    )
                }
            }

            val borrowedList = mutableListOf<BorrowedItemEntity>()
            val borrowedArr = root.optJSONArray("borrowedItems")
            if (borrowedArr != null) {
                for (i in 0 until borrowedArr.length()) {
                    val obj = borrowedArr.getJSONObject(i)
                    borrowedList.add(
                        BorrowedItemEntity(
                            id = obj.optLong("id", 0L),
                            personName = obj.optString("personName", "Friend"),
                            totalAmount = obj.optDouble("totalAmount", 0.0),
                            amountReceived = obj.optDouble("amountReceived", 0.0),
                            receiveMethod = obj.optString("receiveMethod", "UPI"),
                            dueDateMillis = obj.optLong("dueDateMillis", System.currentTimeMillis()),
                            dateMillis = obj.optLong("dateMillis", System.currentTimeMillis()),
                            isSplit = obj.optBoolean("isSplit", false),
                            splitCount = obj.optInt("splitCount", 1),
                            splitDetails = obj.optString("splitDetails", ""),
                            isSettled = obj.optBoolean("isSettled", false),
                            notes = obj.optString("notes", ""),
                            lentMethod = obj.optString("lentMethod", "UPI"),
                            lentBankAccountId = if (obj.has("lentBankAccountId") && !obj.isNull("lentBankAccountId")) obj.optLong("lentBankAccountId") else null,
                            lentBankName = if (obj.has("lentBankName") && !obj.isNull("lentBankName")) obj.optString("lentBankName") else null,
                            splitMode = obj.optString("splitMode", "FULL_PAID"),
                            myShareAmount = obj.optDouble("myShareAmount", 0.0)
                        )
                    )
                }
            }

            val budgetList = mutableListOf<BudgetEntity>()
            val budgetArr = root.optJSONArray("budgets")
            if (budgetArr != null) {
                for (i in 0 until budgetArr.length()) {
                    val obj = budgetArr.getJSONObject(i)
                    budgetList.add(
                        BudgetEntity(
                            id = obj.optLong("id", 0L),
                            categoryName = obj.optString("categoryName", BudgetEntity.OVERALL_KEY),
                            monthlyLimit = obj.optDouble("monthlyLimit", 0.0),
                            alertThresholdPercent = obj.optInt("alertThresholdPercent", 80),
                            lastNotifiedKey = if (obj.has("lastNotifiedKey") && !obj.isNull("lastNotifiedKey")) obj.optString("lastNotifiedKey") else null,
                            isActive = obj.optBoolean("isActive", true)
                        )
                    )
                }
            }

            val customCatList = mutableListOf<CustomCategoryEntity>()
            val customCatArr = root.optJSONArray("customCategories")
            if (customCatArr != null) {
                for (i in 0 until customCatArr.length()) {
                    val obj = customCatArr.getJSONObject(i)
                    customCatList.add(
                        CustomCategoryEntity(
                            id = obj.optLong("id", 0L),
                            name = obj.optString("name", "Custom"),
                            emoji = obj.optString("emoji", "🏷️"),
                            colorHex = obj.optLong("colorHex", 0xFF10B981),
                            isExpenseCategory = obj.optBoolean("isExpenseCategory", true),
                            isForRecurring = obj.optBoolean("isForRecurring", true),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }

            val smsList = mutableListOf<ProcessedSmsEntity>()
            val smsArr = root.optJSONArray("processedSms")
            if (smsArr != null) {
                for (i in 0 until smsArr.length()) {
                    val obj = smsArr.getJSONObject(i)
                    val hash = obj.optString("smsHash", "")
                    if (hash.isNotBlank()) {
                        smsList.add(
                            ProcessedSmsEntity(
                                smsHash = hash,
                                sender = obj.optString("sender", "BANK-SMS"),
                                body = obj.optString("body", ""),
                                dateMillis = obj.optLong("dateMillis", System.currentTimeMillis()),
                                parsedAmount = obj.optDouble("parsedAmount", 0.0),
                                detectedType = try { TransactionType.valueOf(obj.optString("detectedType", "EXPENSE")) } catch (_: Exception) { TransactionType.EXPENSE },
                                detectedMethod = try { PaymentMethod.valueOf(obj.optString("detectedMethod", "UPI")) } catch (_: Exception) { PaymentMethod.UPI },
                                detectedMerchant = obj.optString("detectedMerchant", ""),
                                detectedBankName = if (obj.has("detectedBankName") && !obj.isNull("detectedBankName")) obj.optString("detectedBankName") else null,
                                detectedCardLast4 = if (obj.has("detectedCardLast4") && !obj.isNull("detectedCardLast4")) obj.optString("detectedCardLast4") else null,
                                isAdded = obj.optBoolean("isAdded", false),
                                isDismissed = obj.optBoolean("isDismissed", false),
                                linkedTransactionId = if (obj.has("linkedTransactionId") && !obj.isNull("linkedTransactionId")) obj.optLong("linkedTransactionId") else null
                            )
                        )
                    }
                }
            }

            val prefsObj = root.optJSONObject("appPreferences")
            val prefs = prefsObj?.let {
                AppBackupPreferences(
                    currencySymbol = it.optString("currencySymbol", "₹"),
                    appLockEnabled = it.optBoolean("appLockEnabled", true),
                    lockOnBackgroundEnabled = it.optBoolean("lockOnBackgroundEnabled", true),
                    maskBalancesEnabled = it.optBoolean("maskBalancesEnabled", true)
                )
            }

            UserDataSnapshot(
                transactions = txList,
                bankAccounts = bankList,
                creditCards = cardList,
                recurringItems = recList,
                borrowedItems = borrowedList,
                budgets = budgetList,
                customCategories = customCatList,
                processedSms = smsList,
                appPreferences = prefs
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun restoreBackupFromUri(context: Context, uri: Uri): UserDataSnapshot? {
        return try {
            val contentResolver = context.contentResolver
            val inputStream: InputStream? = contentResolver.openInputStream(uri)
            if (inputStream != null) {
                val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
                val jsonStr = reader.readText()
                reader.close()
                inputStream.close()
                parseBackupJson(jsonStr)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun launchGoogleDriveBackup(context: Context, backupFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                backupFile
            )

            val driveIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Money Tracker Google Drive Backup")
                putExtra(Intent.EXTRA_TEXT, "Money Tracker Google Drive Backup File: ${backupFile.name}")
                setPackage("com.google.android.apps.docs")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            if (driveIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(driveIntent)
            } else {
                val genericIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Money Tracker Backup")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val fallbackChooser = Intent.createChooser(genericIntent, "Save Backup to Google Drive")
                fallbackChooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallbackChooser)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
