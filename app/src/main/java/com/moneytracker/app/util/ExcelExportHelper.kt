package com.moneytracker.app.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.BorrowedItemEntity
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.model.RecurringItemEntity
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExcelExportHelper {

    fun exportToExcel(
        context: Context,
        transactions: List<TransactionEntity>,
        bankAccounts: List<BankAccountEntity>,
        creditCards: List<CreditCardEntity>,
        recurringItems: List<RecurringItemEntity>,
        borrowedItems: List<BorrowedItemEntity>
    ): File? {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val dateOnlyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val fileDateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        val timestamp = fileDateFormat.format(Date())
        val fileName = "MoneyTracker_Report_$timestamp.csv"

        val file = File(context.cacheDir, fileName)
        val sb = StringBuilder()

        // Write UTF-8 Byte Order Mark (BOM) so Microsoft Excel opens Unicode flawlessly
        sb.append('\uFEFF')

        // -------------------------------------------------------------
        // SECTION 1: EXECUTIVE DASHBOARD & FINANCIAL OVERVIEW
        // -------------------------------------------------------------
        sb.append("========================================================================\n")
        sb.append("MONEY TRACKER - EXECUTIVE FINANCIAL DASHBOARD REPORT\n")
        sb.append("Generated on: ").append(dateFormat.format(Date())).append("\n")
        sb.append("========================================================================\n\n")

        val totalIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val netCashFlow = totalIncome - totalExpense
        val totalBankBalance = bankAccounts.sumOf { bank ->
            val inflow = transactions.filter { it.bankAccountId == bank.id && it.type == TransactionType.INCOME }.sumOf { it.amount }
            val outflow = transactions.filter { it.bankAccountId == bank.id && (it.type == TransactionType.EXPENSE || it.type == TransactionType.TRANSFER) }.sumOf { it.amount }
            bank.initialBalance + inflow - outflow
        }
        val totalCardDebt = creditCards.sumOf { card ->
            val charged = transactions.filter { it.creditCardId == card.id && it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            val settled = transactions.filter { it.creditCardId == card.id && it.type == TransactionType.TRANSFER }.sumOf { it.amount }
            (charged - settled).coerceAtLeast(0.0)
        }
        val totalMoneyLentPending = borrowedItems.filter { !it.isSettled }.sumOf { it.remainingAmount }
        val totalMonthlyRecurring = recurringItems.filter { it.isActive }.sumOf { it.amount }

        sb.append("EXECUTIVE SUMMARY METRICS,VALUE (INR)\n")
        sb.append("Total Income Logged,").append("%.2f".format(totalIncome)).append("\n")
        sb.append("Total Expenses Logged,").append("%.2f".format(totalExpense)).append("\n")
        sb.append("Net Cash Flow (Savings),").append("%.2f".format(netCashFlow)).append("\n")
        sb.append("Total Bank & Liquid Wealth,").append("%.2f".format(totalBankBalance)).append("\n")
        sb.append("Active Credit Card Spend,").append("%.2f".format(totalCardDebt)).append("\n")
        sb.append("Money Lent (Pending Receivables),").append("%.2f".format(totalMoneyLentPending)).append("\n")
        sb.append("Active Monthly Recurring / EMIs,").append("%.2f".format(totalMonthlyRecurring)).append("\n\n")

        // -------------------------------------------------------------
        // SECTION 2: BANK ACCOUNTS & CASH FLOW ANALYSIS
        // -------------------------------------------------------------
        sb.append("========================================================================\n")
        sb.append("BANK ACCOUNTS & CASH FLOW BREAKDOWN\n")
        sb.append("========================================================================\n")
        sb.append("Bank Name,Account Type,Last 4 Digits,Opening Balance,Total Inflow (+),Total Outflow (-),Net Flow,Current Balance\n")

        if (bankAccounts.isEmpty()) {
            sb.append("Default Wallet,Liquid Cash,-,0.00,")
                .append("%.2f".format(totalIncome)).append(",")
                .append("%.2f".format(totalExpense)).append(",")
                .append("%.2f".format(netCashFlow)).append(",")
                .append("%.2f".format(netCashFlow)).append("\n")
        } else {
            bankAccounts.forEach { bank ->
                val inflow = transactions.filter { it.bankAccountId == bank.id && it.type == TransactionType.INCOME }.sumOf { it.amount }
                val outflow = transactions.filter { it.bankAccountId == bank.id && (it.type == TransactionType.EXPENSE || it.type == TransactionType.TRANSFER) }.sumOf { it.amount }
                val netFlow = inflow - outflow
                val currentBal = bank.initialBalance + netFlow
                sb.append(escapeCsv(bank.bankName)).append(",")
                    .append(escapeCsv(bank.accountType.displayName)).append(",")
                    .append(if (bank.accountNumberLast4.isNotBlank()) "xx" + bank.accountNumberLast4 else "-").append(",")
                    .append("%.2f".format(bank.initialBalance)).append(",")
                    .append("%.2f".format(inflow)).append(",")
                    .append("%.2f".format(outflow)).append(",")
                    .append("%.2f".format(netFlow)).append(",")
                    .append("%.2f".format(currentBal)).append("\n")
            }
        }
        sb.append("\n")

        // -------------------------------------------------------------
        // SECTION 3: CATEGORY SPENDING BREAKDOWN
        // -------------------------------------------------------------
        sb.append("========================================================================\n")
        sb.append("CATEGORY SPENDING BREAKDOWN\n")
        sb.append("========================================================================\n")
        sb.append("Category,Transactions Count,Total Amount Spent (INR),Percentage of Total Expense\n")

        val expensesByCategory = transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.category }

        expensesByCategory.forEach { (cat, list) ->
            val sum = list.sumOf { it.amount }
            val pct = if (totalExpense > 0) (sum / totalExpense) * 100 else 0.0
            sb.append(escapeCsv(cat.displayName)).append(",")
                .append(list.size).append(",")
                .append("%.2f".format(sum)).append(",")
                .append("%.1f%%".format(pct)).append("\n")
        }
        sb.append("\n")

        // -------------------------------------------------------------
        // SECTION 4: DETAILED TRANSACTIONS REGISTER
        // -------------------------------------------------------------
        sb.append("========================================================================\n")
        sb.append("DETAILED TRANSACTIONS REGISTER\n")
        sb.append("========================================================================\n")
        sb.append("Date,Merchant / Title,Type,Category,Amount (INR),Payment Method,Bank / Card,Notes\n")

        transactions.sortedByDescending { it.dateMillis }.forEach { tx ->
            val bankOrCard = tx.bankName ?: creditCards.find { it.id == tx.creditCardId }?.cardName ?: "-"
            sb.append(dateFormat.format(Date(tx.dateMillis))).append(",")
                .append(escapeCsv(tx.title)).append(",")
                .append(tx.type.name).append(",")
                .append(escapeCsv(tx.category.displayName)).append(",")
                .append("%.2f".format(tx.amount)).append(",")
                .append(escapeCsv(tx.paymentMethod.displayName)).append(",")
                .append(escapeCsv(bankOrCard)).append(",")
                .append(escapeCsv(tx.note)).append("\n")
        }
        sb.append("\n")

        // -------------------------------------------------------------
        // SECTION 5: RECURRING BILLS, SUBSCRIPTIONS & LOAN EMIS
        // -------------------------------------------------------------
        sb.append("========================================================================\n")
        sb.append("RECURRING BILLS, SUBSCRIPTIONS & ACTIVE LOANS REGISTER\n")
        sb.append("========================================================================\n")
        sb.append("Title,Type,Is Loan EMI,Amount (INR),Frequency,Due Day of Month,Next Due Date,Tenure (Paid/Total),Interest Rate,Status\n")

        if (recurringItems.isEmpty()) {
            sb.append("No Recurring Bills or Loans,-,-,0.00,-,-,-,-,-,-\n")
        } else {
            recurringItems.forEach { rec ->
                val nextDue = dateOnlyFormat.format(Date(rec.nextDueDateMillis))
                val tenureStr = if (rec.isLoan) "${rec.paidTenureMonths}/${rec.totalTenureMonths} Mos" else "-"
                val interestStr = if (rec.isLoan) "${rec.interestRatePercent}%" else "-"
                sb.append(escapeCsv(rec.title)).append(",")
                    .append(escapeCsv(rec.recurringType.displayName)).append(",")
                    .append(if (rec.isLoan) "YES" else "NO").append(",")
                    .append("%.2f".format(rec.amount)).append(",")
                    .append(escapeCsv(rec.frequency.displayName)).append(",")
                    .append(rec.dueDayOfMonth).append(",")
                    .append(nextDue).append(",")
                    .append(tenureStr).append(",")
                    .append(interestStr).append(",")
                    .append(if (rec.isActive) "ACTIVE" else "PAUSED").append("\n")
            }
        }
        sb.append("\n")

        // -------------------------------------------------------------
        // SECTION 6: MONEY LENT & SPLITS
        // -------------------------------------------------------------
        sb.append("========================================================================\n")
        sb.append("MONEY LENT, BORROWED & SPLITS REGISTER\n")
        sb.append("========================================================================\n")
        sb.append("Borrower Name,Lent Date,Lent Via,Total Lent (INR),Amount Received (INR),Pending Amount (INR),How To Receive,Expected Due Date,Split Count,Split Details,Notes,Status\n")

        if (borrowedItems.isEmpty()) {
            sb.append("No Lent Items Recorded,-,-,0.00,0.00,0.00,-,-,-,-,-,-\n")
        } else {
            borrowedItems.forEach { item ->
                val lentDateStr = dateOnlyFormat.format(Date(item.dateMillis))
                val lentVia = if (!item.lentBankName.isNullOrBlank()) "${item.lentMethod} (${item.lentBankName})" else item.lentMethod
                val dueDateStr = dateOnlyFormat.format(Date(item.dueDateMillis))
                sb.append(escapeCsv(item.personName)).append(",")
                    .append(lentDateStr).append(",")
                    .append(escapeCsv(lentVia)).append(",")
                    .append("%.2f".format(item.totalAmount)).append(",")
                    .append("%.2f".format(item.amountReceived)).append(",")
                    .append("%.2f".format(item.remainingAmount)).append(",")
                    .append(escapeCsv(item.receiveMethod)).append(",")
                    .append(dueDateStr).append(",")
                    .append(item.splitCount).append(",")
                    .append(escapeCsv(item.splitDetails)).append(",")
                    .append(escapeCsv(item.notes)).append(",")
                    .append(if (item.isSettled) "SETTLED" else "PENDING").append("\n")
            }
        }

        return try {
            FileOutputStream(file).use { fos ->
                fos.write(sb.toString().toByteArray(Charsets.UTF_8))
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun shareExportFile(context: Context, file: File) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Money Tracker Financial Report")
                putExtra(Intent.EXTRA_TEXT, "Here is the exported Financial Excel & Dashboard report from Money Tracker.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Open / Share Report in Excel or Google Sheets")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }
}
