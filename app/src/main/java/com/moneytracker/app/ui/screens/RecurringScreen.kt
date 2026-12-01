package com.moneytracker.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.RecurringFrequency
import com.moneytracker.app.model.RecurringItemEntity
import com.moneytracker.app.model.RecurringType
import com.moneytracker.app.ui.DashboardUiState
import com.moneytracker.app.ui.components.LoanProgressCard
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import com.moneytracker.app.ui.theme.WarningAmber
import com.moneytracker.app.util.RecurringPaymentState
import com.moneytracker.app.util.RecurringScheduleHelper
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecurringScreen(
    state: DashboardUiState,
    currencySymbol: String,
    onRecordLoanPayment: (RecurringItemEntity, BankAccountEntity?) -> Unit,
    onAddRecurringItem: (RecurringItemEntity) -> Unit,
    onUpdateRecurringItem: (RecurringItemEntity) -> Unit = {},
    onDeleteRecurringItem: (RecurringItemEntity) -> Unit = {}
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }

    var editingItem by remember { mutableStateOf<RecurringItemEntity?>(null) }
    var deletingItem by remember { mutableStateOf<RecurringItemEntity?>(null) }

    val activeItems = state.upcomingRecurring
    val allItems = state.allRecurringItems.ifEmpty { activeItems }

    val fixedInflow = activeItems.filter { it.recurringType.isCredit }.sumOf { it.amount }
    val fixedOutflow = activeItems.filter { !it.recurringType.isCredit }.sumOf { it.amount }
    val fixedSurplus = fixedInflow - fixedOutflow

    val overdueItems = remember(activeItems) {
        activeItems.filter { RecurringScheduleHelper.getStatus(it).state == RecurringPaymentState.OVERDUE }
    }

    val filteredItems = when (selectedTab) {
        1 -> activeItems.filter { it.isLoan } // Loans & EMIs
        2 -> activeItems.filter { !it.isLoan && !it.recurringType.isCredit } // Subscriptions & Bills
        3 -> activeItems.filter { it.recurringType.isCredit } // Credits / Salary
        4 -> allItems.filter { !it.isActive } // Completed
        else -> activeItems
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceDark),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Top Header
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
                        text = "Salary, Loans & Subscriptions",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Recurring Cashflows",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                ElevatedButton(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.elevatedButtonColors(
                        containerColor = PrimaryNeon,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Overdue Warning Banner (if any month passed without Paid)
        if (overdueItems.isNotEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF331117))
                        .border(1.dp, ExpenseRed.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Overdue Alert",
                            tint = ExpenseRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "${overdueItems.size} Overdue Payment${if (overdueItems.size > 1) "s" else ""}",
                                color = Color(0xFFFCA5A5),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Due month/date passed without marking Paid. Tap 'Mark Paid' below to settle.",
                                color = Color(0xFFFECACA),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Cashflow Summary Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(22.dp))
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        text = "NET MONTHLY COMMITTED SURPLUS",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "$currencySymbol${formatter.format(fixedSurplus.toLong())}",
                        color = if (fixedSurplus >= 0) IncomeGreen else ExpenseRed,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Fixed Inflow (Salary)", color = Color(0xFF94A3B8), fontSize = 11.sp)
                            Text(
                                "+$currencySymbol${formatter.format(fixedInflow.toLong())}",
                                color = IncomeGreen,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text("Fixed Outflow (Loans + Bills)", color = Color(0xFF94A3B8), fontSize = 11.sp)
                            Text(
                                "-$currencySymbol${formatter.format(fixedOutflow.toLong())}",
                                color = ExpenseRed,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Tabs Row: All, Loans & EMIs, Bills, Salary, Done
        item {
            Spacer(modifier = Modifier.height(16.dp))
            val tabs = listOf("All", "Loans", "Bills", "Salary", "Done")
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = PrimaryNeon,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = PrimaryNeon
                    )
                },
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTab == index) Color.White else Color(0xFF94A3B8)
                            )
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (filteredItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (selectedTab == 4) "No completed items yet" else "No recurring items found",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap '+ New' above to track loans, EMIs, bills, subscriptions, or salary.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredItems, key = { it.id }) { item ->
                val linkedBank = state.bankAccounts.find { it.id == item.linkedBankAccountId }
                if (item.isLoan) {
                    LoanProgressCard(
                        loan = item,
                        currencySymbol = currencySymbol,
                        onPayEmiClick = { onRecordLoanPayment(it, linkedBank) },
                        onEditClick = { editingItem = it },
                        onDeleteClick = { deletingItem = it },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                } else {
                    RecurringGeneralRow(
                        item = item,
                        currencySymbol = currencySymbol,
                        onPayClick = { onRecordLoanPayment(it, linkedBank) },
                        onEditClick = { editingItem = it },
                        onDeleteClick = { deletingItem = it },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    // Add Recurring Item Dialog
    if (showAddDialog) {
        AddOrEditRecurringDialog(
            existingItem = null,
            bankAccounts = state.bankAccounts,
            creditCards = state.creditCards,
            currencySymbol = currencySymbol,
            onDismiss = { showAddDialog = false },
            onSave = { entity ->
                onAddRecurringItem(entity)
                showAddDialog = false
            }
        )
    }

    // Edit Dialog
    editingItem?.let { item ->
        AddOrEditRecurringDialog(
            existingItem = item,
            bankAccounts = state.bankAccounts,
            creditCards = state.creditCards,
            currencySymbol = currencySymbol,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                onUpdateRecurringItem(updated)
                editingItem = null
            }
        )
    }

    // Delete Confirmation Dialog
    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            containerColor = Color(0xFF1E293B),
            title = {
                Text(
                    text = if (item.isLoan) "Delete Loan?" else "Delete Recurring Item?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete \"${item.title}\"? Historical transactions will remain in your ledger.",
                    color = Color(0xFFCBD5E1)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRecurringItem(item)
                        deletingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
        )
    }
}

@Composable
private fun AddOrEditRecurringDialog(
    existingItem: RecurringItemEntity?,
    bankAccounts: List<BankAccountEntity>,
    creditCards: List<CreditCardEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (RecurringItemEntity) -> Unit
) {
    var title by remember { mutableStateOf(existingItem?.title ?: "") }
    var amount by remember { mutableStateOf(existingItem?.amount?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: "") }
    var dueDay by remember { mutableStateOf((existingItem?.dueDayOfMonth ?: 5).toString()) }
    var selectedType by remember { mutableStateOf(existingItem?.recurringType ?: RecurringType.PERSONAL_LOAN_EMI) }
    var hasEndDuration by remember { mutableStateOf(existingItem?.hasEndDuration ?: true) }
    var monthsLeftInput by remember {
        mutableStateOf(
            if (existingItem != null) existingItem.monthsLeftIncludingCurrent.coerceAtLeast(1).toString()
            else "12"
        )
    }
    var alreadyPaidThisMonth by remember { mutableStateOf(false) }
    var selectedMethod by remember { mutableStateOf(existingItem?.defaultPaymentMethod ?: PaymentMethod.UPI) }
    var selectedBankId by remember { mutableStateOf(existingItem?.linkedBankAccountId ?: bankAccounts.firstOrNull()?.id) }
    var selectedCardId by remember { mutableStateOf(existingItem?.linkedCreditCardId ?: creditCards.firstOrNull()?.id) }
    var interestRate by remember { mutableStateOf((existingItem?.interestRatePercent ?: 9.5).toString()) }
    var formError by remember { mutableStateOf(false) }

    val isLoanType = selectedType == RecurringType.HOME_LOAN_EMI ||
        selectedType == RecurringType.CAR_LOAN_EMI ||
        selectedType == RecurringType.PERSONAL_LOAN_EMI

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E293B),
        title = {
            Text(
                text = if (existingItem == null) "Add Recurring Payment / Loan" else "Edit Recurring Item",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Type", color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RecurringType.values()) { rType ->
                        FilterChip(
                            selected = selectedType == rType,
                            onClick = {
                                selectedType = rType
                                if (rType.isCredit) {
                                    hasEndDuration = false
                                }
                            },
                            label = { Text(rType.displayName, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (rType.isCredit) IncomeGreen else PrimaryNeon,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; formError = false },
                    label = { Text("Title (e.g. Home EMI, Rent, Salary) *") },
                    isError = formError && title.isBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it; formError = false },
                        label = { Text("Amount ($currencySymbol) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = formError && (amount.replace(",", "").toDoubleOrNull() ?: 0.0) <= 0,
                        modifier = Modifier.weight(1.3f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueDay,
                        onValueChange = { if (it.length <= 2) dueDay = it },
                        label = { Text("Due Day (1-31)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                // Months Left (including current month) toggle & input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fixed Duration (Months Left)",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (hasEndDuration) "Tracks remaining months & progress" else "Ongoing every month indefinitely",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = hasEndDuration,
                        onCheckedChange = { hasEndDuration = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = PrimaryNeon)
                    )
                }

                if (hasEndDuration) {
                    OutlinedTextField(
                        value = monthsLeftInput,
                        onValueChange = { monthsLeftInput = it.filter { ch -> ch.isDigit() }; formError = false },
                        label = { Text("Months Left (incl. current month) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = formError && (monthsLeftInput.toIntOrNull() ?: 0) <= 0,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                if (isLoanType) {
                    OutlinedTextField(
                        value = interestRate,
                        onValueChange = { interestRate = it },
                        label = { Text("Interest Rate % (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                if (existingItem == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Already paid this month?",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "If ON, first due date starts next month",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = alreadyPaidThisMonth,
                            onCheckedChange = { alreadyPaidThisMonth = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = IncomeGreen)
                        )
                    }
                }

                // Payment Method & Linked Account
                Text("Payment Method", color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentMethod.values()) { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text("${method.icon} ${method.displayName}", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryNeon,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                if (selectedMethod == PaymentMethod.CREDIT_CARD && creditCards.isNotEmpty()) {
                    Text("Linked Credit Card", color = Color(0xFFA5B4FC), fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(creditCards) { card ->
                            FilterChip(
                                selected = selectedCardId == card.id,
                                onClick = { selectedCardId = card.id },
                                label = { Text("${card.cardName} ••${card.last4Digits}", fontSize = 11.sp) }
                            )
                        }
                    }
                } else if (bankAccounts.isNotEmpty() && selectedMethod != PaymentMethod.CREDIT_CARD) {
                    Text("Linked Bank Account", color = Color(0xFF34D399), fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(bankAccounts) { bank ->
                            FilterChip(
                                selected = selectedBankId == bank.id,
                                onClick = { selectedBankId = bank.id },
                                label = { Text(bank.bankName, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedAmount = amount.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                    val parsedDay = dueDay.toIntOrNull()?.coerceIn(1, 31) ?: 1
                    val parsedMonthsLeft = monthsLeftInput.toIntOrNull() ?: 0
                    val parsedInterest = interestRate.toDoubleOrNull() ?: 0.0

                    if (title.isBlank() || parsedAmount <= 0 || (hasEndDuration && parsedMonthsLeft <= 0)) {
                        formError = true
                        return@Button
                    }

                    val paidCount = existingItem?.paidTenureMonths ?: 0
                    val totalTenure = if (hasEndDuration) paidCount + parsedMonthsLeft else 0
                    val nextDue = if (existingItem == null) {
                        RecurringScheduleHelper.computeInitialNextDueDate(
                            dueDayOfMonth = parsedDay,
                            alreadyPaidThisMonth = alreadyPaidThisMonth
                        )
                    } else if (existingItem.dueDayOfMonth != parsedDay) {
                        RecurringScheduleHelper.computeInitialNextDueDate(
                            dueDayOfMonth = parsedDay,
                            nowMillis = existingItem.nextDueDateMillis,
                            alreadyPaidThisMonth = false
                        )
                    } else {
                        existingItem.nextDueDateMillis
                    }

                    val entity = (existingItem ?: RecurringItemEntity(
                        title = title.trim(),
                        amount = parsedAmount,
                        recurringType = selectedType,
                        dueDayOfMonth = parsedDay
                    )).copy(
                        title = title.trim(),
                        amount = parsedAmount,
                        recurringType = selectedType,
                        frequency = RecurringFrequency.MONTHLY,
                        dueDayOfMonth = parsedDay,
                        defaultPaymentMethod = selectedMethod,
                        linkedCreditCardId = if (selectedMethod == PaymentMethod.CREDIT_CARD) selectedCardId else null,
                        linkedBankAccountId = if (selectedMethod != PaymentMethod.CREDIT_CARD) selectedBankId else null,
                        isLoan = isLoanType,
                        hasEndDuration = hasEndDuration,
                        totalTenureMonths = totalTenure,
                        paidTenureMonths = paidCount,
                        interestRatePercent = parsedInterest,
                        nextDueDateMillis = nextDue,
                        isActive = if (hasEndDuration) paidCount < totalTenure else true
                    )
                    onSave(entity)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Text("Save", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )
}

@Composable
fun RecurringGeneralRow(
    item: RecurringItemEntity,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    onPayClick: ((RecurringItemEntity) -> Unit)? = null,
    onEditClick: ((RecurringItemEntity) -> Unit)? = null,
    onDeleteClick: ((RecurringItemEntity) -> Unit)? = null
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val isCredit = item.recurringType.isCredit

    val statusInfo = remember(item) { RecurringScheduleHelper.getStatus(item) }
    val isOverdue = statusInfo.state == RecurringPaymentState.OVERDUE
    val isPaidThisMonth = statusInfo.state == RecurringPaymentState.PAID_THIS_MONTH
    val isCompleted = statusInfo.state == RecurringPaymentState.COMPLETED
    val isDueSoon = statusInfo.state == RecurringPaymentState.DUE_TODAY || statusInfo.state == RecurringPaymentState.DUE_SOON

    val cardBgColor = when {
        isOverdue -> Color(0xFF2B1218)
        isPaidThisMonth || isCompleted -> Color(0xFF0E2922)
        isDueSoon -> Color(0xFF281F10)
        else -> SurfaceElevated
    }
    val cardBorderColor = when {
        isOverdue -> ExpenseRed.copy(alpha = 0.85f)
        isPaidThisMonth || isCompleted -> IncomeGreen.copy(alpha = 0.7f)
        isDueSoon -> WarningAmber.copy(alpha = 0.75f)
        else -> BorderDark
    }
    val badgeColor = when {
        isOverdue -> ExpenseRed
        isPaidThisMonth || isCompleted -> IncomeGreen
        isDueSoon -> WarningAmber
        else -> PrimaryNeon
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBgColor)
            .border(1.5.dp, cardBorderColor, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                        .size(40.dp)
                        .background(
                            (if (isOverdue) ExpenseRed else if (isCredit) IncomeGreen else PrimaryNeon).copy(alpha = 0.16f),
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (isCredit) "💰" else if (isOverdue) "⚠️" else "🔄", fontSize = 18.sp)
                }

                Column {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${statusInfo.detailText} • Due ${dateFormat.format(Date(item.nextDueDateMillis))}",
                        color = if (isOverdue) Color(0xFFFCA5A5) else Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${if (isCredit) "+" else "-"}$currencySymbol${formatter.format(item.amount.toLong())}",
                    color = if (isCredit) IncomeGreen else if (isOverdue) Color(0xFFFCA5A5) else Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )

                if (onEditClick != null) {
                    IconButton(onClick = { onEditClick(item) }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                if (onDeleteClick != null) {
                    IconButton(onClick = { onDeleteClick(item) }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = ExpenseRed,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        if (item.hasEndDuration && item.totalTenureMonths > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            val progress = (item.paidTenureMonths.toFloat() / item.totalTenureMonths.toFloat()).coerceIn(0f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${item.monthsLeftIncludingCurrent} months left (incl. current unpaid)",
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${item.paidTenureMonths}/${item.totalTenureMonths} Paid",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (isOverdue) ExpenseRed else IncomeGreen,
                trackColor = Color(0xFF334155)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .background(badgeColor.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPaidThisMonth || isCompleted) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = IncomeGreen, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text = "${statusInfo.badgeText} • ${item.defaultPaymentMethod.displayName}",
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (onPayClick != null && !isCompleted) {
                val btnColor = when {
                    isOverdue -> ExpenseRed
                    isPaidThisMonth -> Color(0xFF065F46)
                    isCredit -> IncomeGreen
                    else -> PrimaryNeon
                }
                val btnLabel = when {
                    isCredit && isPaidThisMonth -> "✓ Credited"
                    isCredit -> "Mark Received"
                    isOverdue -> "Pay Overdue"
                    isPaidThisMonth -> "✓ Paid"
                    else -> "Mark Paid"
                }

                Button(
                    onClick = { onPayClick(item) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = btnColor),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(btnLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}
