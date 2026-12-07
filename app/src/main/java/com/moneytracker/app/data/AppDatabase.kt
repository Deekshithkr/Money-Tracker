package com.moneytracker.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.BorrowedItemEntity
import com.moneytracker.app.model.BudgetEntity
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.model.CustomCategoryEntity
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.model.RecurringItemEntity
import com.moneytracker.app.model.TransactionEntity
import kotlinx.coroutines.CoroutineScope

@Database(
    entities = [
        TransactionEntity::class,
        CreditCardEntity::class,
        RecurringItemEntity::class,
        BorrowedItemEntity::class,
        BankAccountEntity::class,
        ProcessedSmsEntity::class,
        BudgetEntity::class,
        CustomCategoryEntity::class
    ],
    version = 8,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun creditCardDao(): CreditCardDao
    abstract fun recurringDao(): RecurringDao
    abstract fun borrowedDao(): BorrowedDao
    abstract fun bankAccountDao(): BankAccountDao
    abstract fun processedSmsDao(): ProcessedSmsDao
    abstract fun budgetDao(): BudgetDao
    abstract fun customCategoryDao(): CustomCategoryDao

    suspend fun clearAllData() {
        transactionDao().deleteAll()
        creditCardDao().deleteAll()
        recurringDao().deleteAll()
        borrowedDao().deleteAll()
        bankAccountDao().deleteAll()
        processedSmsDao().deleteAll()
        budgetDao().deleteAll()
        customCategoryDao().deleteAll()
    }

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS borrowed_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        personName TEXT NOT NULL,
                        totalAmount REAL NOT NULL,
                        amountReceived REAL NOT NULL,
                        receiveMethod TEXT NOT NULL,
                        dueDateMillis INTEGER NOT NULL,
                        isSplit INTEGER NOT NULL,
                        splitCount INTEGER NOT NULL,
                        splitDetails TEXT NOT NULL,
                        isSettled INTEGER NOT NULL,
                        dateMillis INTEGER NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN bankAccountId INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN bankName TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bank_accounts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        bankName TEXT NOT NULL,
                        accountHolder TEXT NOT NULL,
                        accountNumberLast4 TEXT NOT NULL,
                        accountType TEXT NOT NULL,
                        initialBalance REAL NOT NULL,
                        colorHex TEXT NOT NULL,
                        isPrimary INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN borrowedItemId INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN smsHash TEXT")
                db.execSQL("ALTER TABLE recurring_items ADD COLUMN linkedBankAccountId INTEGER")
                db.execSQL("ALTER TABLE recurring_items ADD COLUMN hasEndDuration INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE recurring_items ADD COLUMN lastPaidMillis INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS processed_sms (
                        smsHash TEXT NOT NULL PRIMARY KEY,
                        sender TEXT NOT NULL,
                        body TEXT NOT NULL,
                        dateMillis INTEGER NOT NULL,
                        parsedAmount REAL NOT NULL,
                        detectedType TEXT NOT NULL,
                        detectedMethod TEXT NOT NULL,
                        detectedMerchant TEXT NOT NULL,
                        detectedBankName TEXT,
                        detectedCardLast4 TEXT,
                        isAdded INTEGER NOT NULL,
                        isDismissed INTEGER NOT NULL,
                        linkedTransactionId INTEGER
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS budgets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        categoryName TEXT NOT NULL,
                        monthlyLimit REAL NOT NULL,
                        alertThresholdPercent INTEGER NOT NULL,
                        lastNotifiedKey TEXT,
                        isActive INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE borrowed_items ADD COLUMN lentMethod TEXT NOT NULL DEFAULT 'UPI'")
                db.execSQL("ALTER TABLE borrowed_items ADD COLUMN lentBankAccountId INTEGER")
                db.execSQL("ALTER TABLE borrowed_items ADD COLUMN lentBankName TEXT")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN customCategoryName TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN customCategoryEmoji TEXT")
                db.execSQL("ALTER TABLE recurring_items ADD COLUMN customCategoryName TEXT")
                db.execSQL("ALTER TABLE recurring_items ADD COLUMN customCategoryEmoji TEXT")
                db.execSQL("ALTER TABLE borrowed_items ADD COLUMN splitMode TEXT NOT NULL DEFAULT 'FULL_PAID'")
                db.execSQL("ALTER TABLE borrowed_items ADD COLUMN myShareAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        emoji TEXT NOT NULL,
                        colorHex INTEGER NOT NULL,
                        isExpenseCategory INTEGER NOT NULL,
                        isForRecurring INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN toBankAccountId INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN toBankName TEXT")
            }
        }

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "money_tracker_database"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
