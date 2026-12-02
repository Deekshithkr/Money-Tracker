package com.moneytracker.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.notification.BudgetStatusState
import com.moneytracker.app.ui.components.DateFilterBar
import com.moneytracker.app.util.RecurringPaymentState
import com.moneytracker.app.util.RecurringScheduleHelper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.model.BorrowedItemEntity
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.ui.DashboardUiState
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import com.moneytracker.app.ui.theme.WarningAmber
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    currencySymbol: String,
    onNavigateToCards: () -> Unit,
    onNavigateToRecurring: () -> Unit,
    onNavigateToMessages: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    isBalanceRevealed: Boolean = true,
    onToggleRevealBalance: () -> Unit = {},
    onQuickAddExpense: () -> Unit,
    onQuickAddIncome: () -> Unit,
    onAddBorrowed: () -> Unit = {},
    onReceiveRepayment: (BorrowedItemEntity, Double, PaymentMethod, BankAccountEntity?, String) -> Unit = { _, _, _, _, _ -> },
    onOpenSettings: () -> Unit = {},
    onExportExcel: () -> Unit = {},
    onSelectBankFilter: (Long?) -> Unit = {},
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onSelectMonthOffset: (Int) -> Unit = {},
    onSelectCustomRange: (Long, Long) -> Unit = { _, _ -> },
    onSelectAllTime: () -> Unit = {},
    onEditTransaction: (TransactionEntity) -> Unit = {},
    onDeleteTransaction: (TransactionEntity) -> Unit = {},
    onEditBorrowedItem: (BorrowedItemEntity) -> Unit = {},
    onDeleteBorrowedItem: (BorrowedItemEntity) -> Unit = {}
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    val dueDateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    fun maskableAmount(amount: Double): String {
        return if (isBalanceRevealed) "$currencySymbol${formatter.format(amount.toLong())}" else "$currencySymbol••••••"
    }

    var receivingItem by remember { mutableStateOf<BorrowedItemEntity?>(null) }
    var receiveAmountInput by remember { mutableStateOf("") }
    var receiveMethod by remember { mutableStateOf(PaymentMethod.UPI) }
    var receiveBankId by remember { mutableStateOf<Long?>(null) }
    var receiveNote by remember { mutableStateOf("") }

    // Transaction Delete Dialog State
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    // Lent / Borrowed Filter, Details, Edit & Delete Dialog States
    var lentFilterTab by remember { mutableIntStateOf(0) } // 0 = All, 1 = Waiting, 2 = Received Back
    var viewingLentDetails by remember { mutableStateOf<BorrowedItemEntity?>(null) }
    var editingBorrowed by remember { mutableStateOf<BorrowedItemEntity?>(null) }
    var deletingBorrowed by remember { mutableStateOf<BorrowedItemEntity?>(null) }

    val filteredLentItems = remember(state.borrowedItems, lentFilterTab) {
        when (lentFilterTab) {
            1 -> state.borrowedItems.filter { !it.isSettled }
            2 -> state.borrowedItems.filter { it.isSettled }
            else -> state.borrowedItems
        }
    }

    val activeBank = remember(state.selectedBankId, state.bankAccounts) {
        state.bankAccounts.find { it.id == state.selectedBankId }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceDark),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Top App Bar Greeting
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total Wealth & Tracking",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Financial Overview",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateToHistory,
                        modifier = Modifier
                            .size(40.dp)
                            .background(SurfaceElevated, CircleShape)
                            .border(1.dp, BorderDark, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = "History",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = onNavigateToMessages,
                            modifier = Modifier
                                .size(40.dp)
                                .background(SurfaceElevated, CircleShape)
                                .border(1.dp, BorderDark, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MarkEmailUnread,
                                contentDescription = "New Messages",
                                tint = PrimaryNeon,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        if (state.pendingSmsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                                    .background(ExpenseRed, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${state.pendingSmsCount.coerceAtMost(9)}",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onExportExcel,
                        modifier = Modifier
                            .size(40.dp)
                            .background(SurfaceElevated, CircleShape)
                            .border(1.dp, BorderDark, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = "Export to Excel",
                            tint = IncomeGreen,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(40.dp)
                            .background(SurfaceElevated, CircleShape)
                            .border(1.dp, BorderDark, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Net Balance Master Card (Clean Slate + Emerald Accent with Privacy Masking)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = if (activeBank != null) {
                                listOf(Color(0xFF0E201C), Color(0xFF132A24))
                            } else {
                                listOf(Color(0xFF131A24), SurfaceElevated)
                            }
                        )
                    )
                    .border(
                        1.dp,
                        if (activeBank != null) PrimaryNeon.copy(alpha = 0.55f) else BorderDark,
                        RoundedCornerShape(24.dp)
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (activeBank != null) "NET BALANCE (${activeBank.bankName.uppercase()})" else "NET DISPOSABLE BALANCE",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (activeBank != null) {
                                Text(
                                    text = "All: ${maskableAmount(state.combinedBalance)}",
                                    color = PrimaryNeon,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(PrimaryNeon.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("COMBINED", color = PrimaryNeon, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                                    .clickable { onToggleRevealBalance() }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isBalanceRevealed) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (isBalanceRevealed) "Mask balance" else "Reveal balance",
                                    tint = if (isBalanceRevealed) PrimaryNeon else Color(0xFF94A3B8),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isBalanceRevealed) "Hide" else "Unlock",
                                    color = if (isBalanceRevealed) PrimaryNeon else Color(0xFFCBD5E1),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = maskableAmount(state.totalBalance),
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.clickable {
                            if (!isBalanceRevealed) onToggleRevealBalance()
                        }
                    )

                    if (!isBalanceRevealed) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tap balance or Unlock to verify Thumb / PIN",
                            color = Color(0xFF64748B),
                            fontSize = 11.sp,
                            modifier = Modifier.clickable { onToggleRevealBalance() }
                        )
                    }

                    // Individual Bank Separation Pills
                    if (state.bankCashFlows.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.bankCashFlows) { flow ->
                                val isSelected = state.selectedBankId == flow.bank.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) PrimaryNeon else SurfaceDark)
                                        .border(1.dp, if (isSelected) PrimaryNeon else BorderDark, RoundedCornerShape(12.dp))
                                        .clickable {
                                            onSelectBankFilter(if (isSelected) null else flow.bank.id)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "${flow.bank.bankName}: ${maskableAmount(flow.currentBalance)}",
                                        color = if (isSelected) Color.White else Color(0xFFE2E8F0),
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Inflow vs Outflow Mini-Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Monthly Income
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(IncomeGreen.copy(alpha = 0.16f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = "Income",
                                    tint = IncomeGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column {
                                Text("Income", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                Text(
                                    maskableAmount(state.monthlyIncome),
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Monthly Expense
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(ExpenseRed.copy(alpha = 0.16f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = "Expense",
                                    tint = ExpenseRed,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column {
                                Text("Expenses", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                Text(
                                    maskableAmount(state.monthlyExpense),
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Date Range / Month Filter Bar
        item {
            Spacer(modifier = Modifier.height(14.dp))
            DateFilterBar(
                currentFilter = state.dateFilter,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onSelectMonthOffset = onSelectMonthOffset,
                onSelectCustomRange = onSelectCustomRange,
                onSelectAllTime = onSelectAllTime,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Quick 1-Click New Messages, Budget Warning & Overdue Recurring Alert Strip
        if (state.pendingSmsCount > 0 || state.overdueRecurringCount > 0 || state.budgetAlertCount > 0) {
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.pendingSmsCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceElevated)
                                .border(1.dp, PrimaryNeon.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .clickable { onNavigateToMessages() }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.MarkEmailUnread, contentDescription = null, tint = PrimaryNeon, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${state.pendingSmsCount} New Bank Message${if (state.pendingSmsCount > 1) "s" else ""} Ready",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text("Review & Add →", color = PrimaryNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (state.budgetAlertCount > 0) {
                        val hasExceededBudget = state.budgetProgressList.any { it.state == BudgetStatusState.EXCEEDED }
                        val alertClr = if (hasExceededBudget) ExpenseRed else WarningAmber
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (hasExceededBudget) Color(0xFF281217) else Color(0xFF261D0D))
                                .border(1.dp, alertClr.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                .clickable { onNavigateToBudgets() }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = alertClr, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (hasExceededBudget) "${state.budgetAlertCount} Budget${if (state.budgetAlertCount > 1) "s" else ""} Almost Complete / Exceeded"
                                    else "${state.budgetAlertCount} Budget${if (state.budgetAlertCount > 1) "s" else ""} Almost Complete",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text("View Budgets →", color = alertClr, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (state.overdueRecurringCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF281217))
                                .border(1.dp, ExpenseRed.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                .clickable { onNavigateToRecurring() }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${state.overdueRecurringCount} Overdue Loan / Bill Payment${if (state.overdueRecurringCount > 1) "s" else ""}",
                                    color = Color(0xFFFCA5A5),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text("Pay Now →", color = ExpenseRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Bank Accounts Filter Strip
        if (state.bankAccounts.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Bank Filter",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Bank Filter:",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(8.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = state.selectedBankId == null,
                                onClick = { onSelectBankFilter(null) },
                                label = { Text("Combined All", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryNeon,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }

                        items(state.bankAccounts) { bank ->
                            FilterChip(
                                selected = state.selectedBankId == bank.id,
                                onClick = {
                                    onSelectBankFilter(if (state.selectedBankId == bank.id) null else bank.id)
                                },
                                label = { Text(bank.bankName, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF10B981),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        // Credit Card Spend Glance
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
                    .clickable { onNavigateToCards() }
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(PrimaryNeon.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CreditCard,
                                    contentDescription = "Credit Cards",
                                    tint = PrimaryNeon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Credit Card Spend This Month",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${state.creditCards.size} cards tracked",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "View Details",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val totalLimit = state.creditCards.sumOf { it.creditLimit }.let { if (it <= 0) 1.0 else it }
                    val ccPercent = ((state.monthlyCreditCardSpend / totalLimit) * 100).toInt()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = maskableAmount(state.monthlyCreditCardSpend),
                            color = PrimaryNeon,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Utilization: $ccPercent%",
                            color = if (ccPercent <= 30) IncomeGreen else WarningAmber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val progressFloat = (state.monthlyCreditCardSpend / totalLimit).coerceIn(0.0, 1.0).toFloat()
                    LinearProgressIndicator(
                        progress = { progressFloat },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = PrimaryNeon,
                        trackColor = Color(0xFF334155)
                    )
                }
            }
        }

        // Monthly Budgets Glance Card
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
                    .clickable { onNavigateToBudgets() }
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(PrimaryNeon.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = "Budgets",
                                    tint = PrimaryNeon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Monthly Budgets",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (state.budgetProgressList.isEmpty()) {
                                        "Set monthly or category spending alerts"
                                    } else {
                                        "${state.budgetProgressList.size} budget${if (state.budgetProgressList.size > 1) "s" else ""} active"
                                    },
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Text(
                            text = if (state.budgetProgressList.isEmpty()) "Set Limit →" else "Manage →",
                            color = PrimaryNeon,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val topBudget = state.budgetProgressList.maxByOrNull { it.percentUsed }
                    if (topBudget != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val barColor = when (topBudget.state) {
                            BudgetStatusState.EXCEEDED -> ExpenseRed
                            BudgetStatusState.ALMOST_COMPLETE -> WarningAmber
                            BudgetStatusState.SAFE -> PrimaryNeon
                        }
                        val label = topBudget.budget.displayName
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$label (${topBudget.percentUsed}%)",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${maskableAmount(topBudget.spentAmount)} / ${maskableAmount(topBudget.budget.monthlyLimit)}",
                                color = barColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (topBudget.percentUsed / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = barColor,
                            trackColor = BorderDark
                        )
                    }
                }
            }
        }

        // Bank Accounts & Cash Flow Section
        item {
            Spacer(modifier = Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(PrimaryNeon.copy(alpha = 0.2f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = "Banks",
                                    tint = PrimaryNeon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Bank Cash Flow & Accounts",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${state.bankAccounts.size} banks connected • tap to filter",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        TextButton(onClick = onNavigateToCards) {
                            Text(
                                text = if (state.bankAccounts.isEmpty()) "+ Add" else "Manage",
                                color = PrimaryNeon,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (state.bankCashFlows.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.bankCashFlows) { flow ->
                                val bank = flow.bank
                                val isSelected = state.selectedBankId == bank.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSelected) PrimaryNeon.copy(alpha = 0.14f) else SurfaceDark)
                                        .border(
                                            1.dp,
                                            if (isSelected) PrimaryNeon else BorderDark,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            onSelectBankFilter(if (isSelected) null else bank.id)
                                        }
                                        .padding(12.dp)
                                        .width(170.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = bank.bankName,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${bank.accountType.displayName} ${if (bank.accountNumberLast4.isNotBlank()) "••" + bank.accountNumberLast4 else ""}",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 10.sp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Bal: ${maskableAmount(flow.currentBalance)}",
                                            color = PrimaryNeon,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (isBalanceRevealed) "+$currencySymbol${formatter.format(flow.totalInflow.toLong())}" else "+$currencySymbol••••",
                                                color = IncomeGreen,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = if (isBalanceRevealed) "-$currencySymbol${formatter.format(flow.totalOutflow.toLong())}" else "-$currencySymbol••••",
                                                color = ExpenseRed,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElevatedButton(
                    onClick = onQuickAddExpense,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.elevatedButtonColors(
                        containerColor = ExpenseRed.copy(alpha = 0.2f),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Expense", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                ElevatedButton(
                    onClick = onQuickAddIncome,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.elevatedButtonColors(
                        containerColor = IncomeGreen.copy(alpha = 0.2f),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = IncomeGreen, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Income", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                ElevatedButton(
                    onClick = onAddBorrowed,
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.elevatedButtonColors(
                        containerColor = PrimaryNeon.copy(alpha = 0.25f),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.CallSplit, contentDescription = null, tint = PrimaryNeon, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lend Money", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Section: Money Lent (Waiting to Receive Back)
        item {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Money Lent (Waiting Back)",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (state.pendingLentCount > 0) {
                            "${state.pendingLentCount} pending • Waiting: ${maskableAmount(state.totalBorrowedPending)}"
                        } else {
                            "Waiting to receive: ${maskableAmount(state.totalBorrowedPending)}"
                        },
                        color = if (state.overdueLentCount > 0) WarningAmber else PrimaryNeon,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                TextButton(onClick = onAddBorrowed) {
                    Text("+ Lend Money", color = PrimaryNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (state.borrowedItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                // Summary Breakdown Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Waiting Back", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                Text(
                                    text = maskableAmount(state.totalBorrowedPending),
                                    color = if (state.totalBorrowedPending > 0) WarningAmber else IncomeGreen,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Total Lent", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                Text(
                                    text = maskableAmount(state.totalLentAmount),
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Got Back", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                Text(
                                    text = maskableAmount(state.totalLentReceived),
                                    color = IncomeGreen,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (state.overdueLentCount > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${state.overdueLentCount} repayment${if (state.overdueLentCount > 1) "s" else ""} overdue — tap a card for full details",
                                color = ExpenseRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                val waitingCount = state.borrowedItems.count { !it.isSettled }
                val settledCount = state.borrowedItems.count { it.isSettled }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        listOf(
                            0 to "All (${state.borrowedItems.size})",
                            1 to "Waiting ($waitingCount)",
                            2 to "Received ($settledCount)"
                        )
                    ) { (tabIdx, label) ->
                        FilterChip(
                            selected = lentFilterTab == tabIdx,
                            onClick = { lentFilterTab = tabIdx },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryNeon,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        if (state.borrowedItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                        .clickable { onAddBorrowed() }
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No money lent tracked yet",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap '+ Lend Money' to track money lent to friends and amounts you are waiting to get back.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else if (filteredLentItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (lentFilterTab == 1) "All lent amounts have been received back!" else "No settled lent records yet.",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            items(filteredLentItems, key = { "lent_${it.id}" }) { item ->
                val dayMillis = 24L * 60 * 60 * 1000
                val todayStart = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val dueDayStart = Calendar.getInstance().apply {
                    timeInMillis = item.dueDateMillis
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val dayDiff = ((dueDayStart - todayStart) / dayMillis).toInt()
                val statusText = when {
                    item.isSettled -> "Received Back"
                    dayDiff < 0 -> "Overdue ${abs(dayDiff)}d"
                    dayDiff == 0 -> "Due Today"
                    else -> "Waiting • ${dayDiff}d left"
                }
                val statusColor = when {
                    item.isSettled -> IncomeGreen
                    dayDiff < 0 -> ExpenseRed
                    else -> WarningAmber
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceElevated)
                        .border(
                            1.dp,
                            if (!item.isSettled && dayDiff < 0) ExpenseRed.copy(alpha = 0.55f) else BorderDark,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { viewingLentDetails = item }
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.personName,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (item.isSplit) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(PrimaryNeon.copy(alpha = 0.2f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "Split (${item.splitCount})",
                                            color = PrimaryNeon,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(statusColor.copy(alpha = 0.18f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = statusText,
                                        color = statusColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                IconButton(
                                    onClick = { editingBorrowed = item },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color(0xFF94A3B8), modifier = Modifier.size(15.dp))
                                }

                                IconButton(
                                    onClick = { deletingBorrowed = item },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444), modifier = Modifier.size(15.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val lentSource = if (!item.lentBankName.isNullOrBlank()) "${item.lentMethod} (${item.lentBankName})" else item.lentMethod
                        Text(
                            text = "Lent on ${dueDateFormat.format(Date(item.dateMillis))} via $lentSource",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                        Text(
                            text = "Expected back: ${dueDateFormat.format(Date(item.dueDateMillis))} • via ${item.receiveMethod}",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )

                        if (item.splitDetails.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Split: ${item.splitDetails}",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }

                        if (item.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Note: ${item.notes}",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                maxLines = 2
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Waiting Back", color = Color(0xFF64748B), fontSize = 10.sp)
                                Text(
                                    text = maskableAmount(item.remainingAmount),
                                    color = if (item.isSettled) IncomeGreen else WarningAmber,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Received", color = Color(0xFF64748B), fontSize = 10.sp)
                                Text(
                                    text = maskableAmount(item.amountReceived),
                                    color = IncomeGreen,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Total Lent", color = Color(0xFF64748B), fontSize = 10.sp)
                                Text(
                                    text = maskableAmount(item.totalAmount),
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        LinearProgressIndicator(
                            progress = { item.progressPercent },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = IncomeGreen,
                            trackColor = Color(0xFF334155)
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val historyCount = state.lentTransactionsMap[item.id]?.size ?: 0
                            TextButton(
                                onClick = { viewingLentDetails = item },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (historyCount > 0) "View Details ($historyCount) →" else "View Details →",
                                    color = PrimaryNeon,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (!item.isSettled) {
                                Button(
                                    onClick = {
                                        receivingItem = item
                                        receiveMethod = when (item.receiveMethod) {
                                            "Cash" -> PaymentMethod.CASH
                                            "Bank Transfer", "Net Banking" -> PaymentMethod.NET_BANKING
                                            else -> PaymentMethod.UPI
                                        }
                                        receiveBankId = item.lentBankAccountId ?: state.bankAccounts.firstOrNull()?.id
                                        receiveNote = ""
                                        receiveAmountInput = if (item.isSplit && item.splitCount > 0 && item.amountReceived == 0.0) {
                                            "%.2f".format(Locale.US, item.totalAmount / item.splitCount)
                                        } else {
                                            item.remainingAmount.toBigDecimal().stripTrailingZeros().toPlainString()
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Receive Payment", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Recurring Reminders
        if (state.upcomingRecurring.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recurring Dues & Salary",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Manage All",
                        color = PrimaryNeon,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onNavigateToRecurring() }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.upcomingRecurring.take(5)) { item ->
                        val isSalary = item.recurringType.isCredit
                        val recStatus = RecurringScheduleHelper.getStatus(item)
                        val isOverdue = recStatus.state == RecurringPaymentState.OVERDUE
                        val isPaid = recStatus.state == RecurringPaymentState.PAID_THIS_MONTH
                        val borderClr = when {
                            isOverdue -> ExpenseRed
                            isPaid -> IncomeGreen
                            else -> BorderDark
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isOverdue) Color(0xFF2B1218) else SurfaceElevated)
                                .border(1.2.dp, borderClr, RoundedCornerShape(16.dp))
                                .clickable { onNavigateToRecurring() }
                                .padding(14.dp)
                                .width(190.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = when {
                                            isOverdue -> "🔴 OVERDUE"
                                            isPaid -> "🟢 PAID"
                                            isSalary -> "🟢 Salary"
                                            else -> "🔄 Day ${item.dueDayOfMonth}"
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOverdue) ExpenseRed else if (isPaid || isSalary) IncomeGreen else Color(0xFF94A3B8)
                                    )
                                    if (item.hasEndDuration && item.totalTenureMonths > 0) {
                                        Text(
                                            text = "${item.monthsLeftIncludingCurrent}m left",
                                            fontSize = 10.sp,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$currencySymbol${formatter.format(item.amount.toLong())}",
                                    color = if (isSalary) IncomeGreen else if (isOverdue) Color(0xFFFCA5A5) else Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions Section
        item {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (activeBank != null) "Transactions (${activeBank.bankName})" else "Recent Transactions",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${state.recentTransactions.size} entries",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                    Text(
                        text = "See All →",
                        color = PrimaryNeon,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onNavigateToHistory() }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (state.recentTransactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No transactions logged yet",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap '+ Expense' or '+ Income' above to record your first transaction.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(state.recentTransactions, key = { it.id }) { tx ->
                TransactionItemRow(
                    tx = tx,
                    currencySymbol = currencySymbol,
                    onEdit = { onEditTransaction(tx) },
                    onDelete = { deletingTx = tx },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
        }
    }

    // Receive Payment Dialog
    receivingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { receivingItem = null },
            containerColor = Color(0xFF1E293B),
            title = { Text("Record Repayment", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "Enter amount received back from ${item.personName}:",
                        color = Color(0xFF94A3B8),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Waiting to receive: $currencySymbol${formatter.format(item.remainingAmount.toLong())} (of $currencySymbol${formatter.format(item.totalAmount.toLong())})",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = receiveAmountInput,
                        onValueChange = { receiveAmountInput = it },
                        label = { Text("Amount Received ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Received Via:", color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(PaymentMethod.UPI, PaymentMethod.CASH, PaymentMethod.NET_BANKING)) { method ->
                            FilterChip(
                                selected = receiveMethod == method,
                                onClick = { receiveMethod = method },
                                label = { Text("${method.icon} ${method.displayName}", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryNeon,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                    if (receiveMethod != PaymentMethod.CASH && state.bankAccounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Deposit to Bank Account:", color = Color(0xFF34D399), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.bankAccounts) { bank ->
                                FilterChip(
                                    selected = receiveBankId == bank.id,
                                    onClick = { receiveBankId = if (receiveBankId == bank.id) null else bank.id },
                                    label = { Text(bank.bankName, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = IncomeGreen,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = receiveNote,
                        onValueChange = { receiveNote = it },
                        label = { Text("Note (optional)") },
                        placeholder = { Text("e.g. Part 1 via GPay") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = receiveAmountInput.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                        if (parsed > 0) {
                            val chosenBank = if (receiveMethod != PaymentMethod.CASH) {
                                state.bankAccounts.find { it.id == receiveBankId }
                            } else null
                            onReceiveRepayment(item, parsed, receiveMethod, chosenBank, receiveNote.trim())
                        }
                        receivingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen)
                ) {
                    Text("Confirm Received")
                }
            },
            dismissButton = {
                TextButton(onClick = { receivingItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Transaction Dialog
    deletingTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTx = null },
            containerColor = Color(0xFF1E293B),
            title = { Text("Delete Transaction?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to delete \"${tx.title}\" (${if (tx.type == TransactionType.EXPENSE) "-" else "+"}$currencySymbol${formatter.format(tx.amount.toLong())})?",
                    color = Color(0xFFCBD5E1)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(tx)
                        deletingTx = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTx = null }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    // Lent Item Full Details Dialog
    viewingLentDetails?.let { item ->
        val linkedTxs = state.lentTransactionsMap[item.id].orEmpty()
        LentItemDetailsDialog(
            item = item,
            linkedTransactions = linkedTxs,
            currencySymbol = currencySymbol,
            isBalanceRevealed = isBalanceRevealed,
            onDismiss = { viewingLentDetails = null },
            onReceivePayment = {
                viewingLentDetails = null
                receivingItem = item
                receiveMethod = when (item.receiveMethod) {
                    "Cash" -> PaymentMethod.CASH
                    "Bank Transfer", "Net Banking" -> PaymentMethod.NET_BANKING
                    else -> PaymentMethod.UPI
                }
                receiveBankId = item.lentBankAccountId ?: state.bankAccounts.firstOrNull()?.id
                receiveNote = ""
                receiveAmountInput = item.remainingAmount.toBigDecimal().stripTrailingZeros().toPlainString()
            },
            onEdit = {
                viewingLentDetails = null
                editingBorrowed = item
            }
        )
    }

    // Edit Borrowed Item Dialog
    editingBorrowed?.let { item ->
        EditBorrowedDialog(
            item = item,
            onDismiss = { editingBorrowed = null },
            onSave = { updated ->
                onEditBorrowedItem(updated)
                editingBorrowed = null
            }
        )
    }

    // Delete Borrowed Item Dialog
    deletingBorrowed?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingBorrowed = null },
            containerColor = Color(0xFF1E293B),
            title = { Text("Delete Lent Record?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to delete the money lent record for ${item.personName}?",
                    color = Color(0xFFCBD5E1)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBorrowedItem(item)
                        deletingBorrowed = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBorrowed = null }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
        )
    }
}

@Composable
fun TransactionItemRow(
    tx: TransactionEntity,
    currencySymbol: String,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val isExpense = tx.type == TransactionType.EXPENSE
    val isTransfer = tx.type == TransactionType.TRANSFER
    val amountColor = when {
        isExpense -> ExpenseRed
        isTransfer -> Color(0xFF94A3B8)
        else -> IncomeGreen
    }
    val amountPrefix = when {
        isExpense -> "-"
        isTransfer -> "⇄"
        else -> "+"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(Color(tx.category.colorHex).copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(tx.category.emoji, fontSize = 20.sp)
            }

            Column {
                Text(
                    text = tx.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${tx.paymentMethod.icon} ${tx.paymentMethod.displayName}",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                    Text("•", color = Color(0xFF475569), fontSize = 10.sp)
                    Text(
                        text = dateFormat.format(Date(tx.dateMillis)),
                        color = Color(0xFF64748B),
                        fontSize = 11.sp
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "$amountPrefix$currencySymbol${formatter.format(tx.amount.toLong())}",
                color = amountColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            if (onEdit != null) {
                IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EditTransactionDialog(
    tx: TransactionEntity,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit
) {
    var title by remember { mutableStateOf(tx.title) }
    var amountStr by remember { mutableStateOf(tx.amount.toString()) }
    var note by remember { mutableStateOf(tx.note) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E293B),
        title = { Text("Edit Transaction", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = amountStr.toDoubleOrNull() ?: tx.amount
                    if (title.isNotBlank() && parsed > 0) {
                        onSave(tx.copy(title = title.trim(), amount = parsed, note = note.trim()))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Text("Save Changes", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBorrowedDialog(
    item: BorrowedItemEntity,
    onDismiss: () -> Unit,
    onSave: (BorrowedItemEntity) -> Unit
) {
    var personName by remember { mutableStateOf(item.personName) }
    var totalAmountStr by remember { mutableStateOf(item.totalAmount.toBigDecimal().stripTrailingZeros().toPlainString()) }
    var lentMethod by remember { mutableStateOf(item.lentMethod) }
    var receiveMethod by remember { mutableStateOf(item.receiveMethod) }
    var dueDateMillis by remember { mutableLongStateOf(item.dueDateMillis) }
    var notes by remember { mutableStateOf(item.notes) }
    var showDuePicker by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E293B),
        title = { Text("Edit Money Lent Record", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Person / Borrower Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = totalAmountStr,
                    onValueChange = { totalAmountStr = it },
                    label = { Text("Total Amount Lent") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lentMethod,
                    onValueChange = { lentMethod = it },
                    label = { Text("Lent Method (e.g. UPI, Cash)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = receiveMethod,
                    onValueChange = { receiveMethod = it },
                    label = { Text("Receive Method (e.g. UPI, Cash)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Due: ${dateFormat.format(Date(dueDateMillis))}",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp
                    )
                    TextButton(onClick = { showDuePicker = true }) {
                        Text("Change Due Date", color = PrimaryNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = totalAmountStr.replace(",", "").trim().toDoubleOrNull() ?: item.totalAmount
                    if (personName.isNotBlank() && parsed > 0) {
                        onSave(
                            item.copy(
                                personName = personName.trim(),
                                totalAmount = parsed,
                                lentMethod = lentMethod.trim().ifBlank { "UPI" },
                                receiveMethod = receiveMethod.trim().ifBlank { "UPI" },
                                dueDateMillis = dueDateMillis,
                                notes = notes.trim(),
                                isSettled = item.amountReceived >= parsed - 0.001
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Text("Save Changes", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )

    if (showDuePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dueDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDuePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { dueDateMillis = it }
                        showDuePicker = false
                    }
                ) { Text("Confirm", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDuePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
fun LentItemDetailsDialog(
    item: BorrowedItemEntity,
    linkedTransactions: List<TransactionEntity>,
    currencySymbol: String,
    isBalanceRevealed: Boolean,
    onDismiss: () -> Unit,
    onReceivePayment: () -> Unit,
    onEdit: () -> Unit
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val txDateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    fun fmt(amount: Double): String {
        return if (isBalanceRevealed) "$currencySymbol${formatter.format(amount.toLong())}" else "$currencySymbol••••••"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E293B),
        title = {
            Column {
                Text(item.personName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    text = if (item.isSettled) "Settled • Full amount received back" else "Waiting to receive ${fmt(item.remainingAmount)}",
                    color = if (item.isSettled) IncomeGreen else WarningAmber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceDark)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Total Lent", color = Color(0xFF94A3B8), fontSize = 10.sp)
                        Text(fmt(item.totalAmount), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Received", color = Color(0xFF94A3B8), fontSize = 10.sp)
                        Text(fmt(item.amountReceived), color = IncomeGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Waiting", color = Color(0xFF94A3B8), fontSize = 10.sp)
                        Text(
                            fmt(item.remainingAmount),
                            color = if (item.isSettled) IncomeGreen else WarningAmber,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val lentSource = if (!item.lentBankName.isNullOrBlank()) "${item.lentMethod} (${item.lentBankName})" else item.lentMethod
                    Text("• Lent On: ${dateFormat.format(Date(item.dateMillis))}", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Text("• Paid Using: $lentSource", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Text("• Expected Return: ${dateFormat.format(Date(item.dueDateMillis))}", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Text("• Return Method: ${item.receiveMethod}", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    if (item.isSplit) {
                        Text(
                            "• Split: ${item.splitCount} parts${if (item.splitDetails.isNotBlank()) " — ${item.splitDetails}" else ""}",
                            color = Color(0xFFCBD5E1),
                            fontSize = 12.sp
                        )
                    }
                    if (item.notes.isNotBlank()) {
                        Text("• Note: ${item.notes}", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    }
                }

                HorizontalDivider(color = BorderDark, thickness = 0.5.dp)

                Text(
                    text = "Repayment & Activity History (${linkedTransactions.size})",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                if (linkedTransactions.isEmpty()) {
                    Text(
                        text = "No linked outgoing or repayment entries recorded yet.",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                } else {
                    linkedTransactions.sortedByDescending { it.dateMillis }.forEach { tx ->
                        val isRepayment = tx.type == TransactionType.INCOME
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceDark)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${txDateFormat.format(Date(tx.dateMillis))} • ${tx.paymentMethod.displayName}${if (!tx.bankName.isNullOrBlank()) " (${tx.bankName})" else ""}",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 10.sp
                                )
                                if (tx.note.isNotBlank()) {
                                    Text(tx.note, color = Color(0xFF64748B), fontSize = 10.sp)
                                }
                            }
                            Text(
                                text = "${if (isRepayment) "+" else "-"}${fmt(tx.amount)}",
                                color = if (isRepayment) IncomeGreen else WarningAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onEdit) {
                    Text("Edit", color = PrimaryNeon)
                }
                if (!item.isSettled) {
                    Button(
                        onClick = onReceivePayment,
                        colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen)
                    ) {
                        Text("Receive", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
                    ) {
                        Text("Close", color = Color.White)
                    }
                }
            }
        },
        dismissButton = {
            if (!item.isSettled) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = Color(0xFF94A3B8))
                }
            }
        }
    )
}
