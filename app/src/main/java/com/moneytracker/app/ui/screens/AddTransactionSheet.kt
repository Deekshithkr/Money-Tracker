package com.moneytracker.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import com.moneytracker.app.util.SmsTransactionParser
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    creditCards: List<CreditCardEntity>,
    bankAccounts: List<BankAccountEntity> = emptyList(),
    currencySymbol: String = "₹",
    defaultType: TransactionType = TransactionType.EXPENSE,
    editingTransaction: TransactionEntity? = null,
    prefillSms: ProcessedSmsEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amount: Double,
        type: TransactionType,
        category: Category,
        paymentMethod: PaymentMethod,
        creditCardId: Long?,
        bankAccountId: Long?,
        bankName: String?,
        note: String,
        dateMillis: Long,
        smsHash: String?
    ) -> Unit
) {
    val initialType = editingTransaction?.type ?: prefillSms?.detectedType ?: defaultType
    val initialAmount = when {
        editingTransaction != null -> editingTransaction.amount.toBigDecimal().stripTrailingZeros().toPlainString()
        prefillSms != null -> prefillSms.parsedAmount.toBigDecimal().stripTrailingZeros().toPlainString()
        else -> ""
    }
    val initialTitle = editingTransaction?.title ?: prefillSms?.detectedMerchant ?: ""
    val initialCategory = when {
        editingTransaction != null -> editingTransaction.category
        prefillSms != null -> SmsTransactionParser.guessCategory(prefillSms.detectedMerchant, prefillSms.body, prefillSms.detectedType)
        initialType == TransactionType.INCOME -> Category.SALARY
        else -> Category.FOOD
    }
    val initialMethod = editingTransaction?.paymentMethod ?: prefillSms?.detectedMethod ?: PaymentMethod.UPI

    val matchedCardId = remember(creditCards, editingTransaction, prefillSms) {
        editingTransaction?.creditCardId ?: prefillSms?.let { sms ->
            creditCards.find { card ->
                (!sms.detectedCardLast4.isNullOrBlank() && card.last4Digits == sms.detectedCardLast4) ||
                    (!sms.detectedBankName.isNullOrBlank() && card.bankName.contains(sms.detectedBankName.split(" ").first(), ignoreCase = true))
            }?.id
        } ?: creditCards.firstOrNull()?.id
    }

    val matchedBankId = remember(bankAccounts, editingTransaction, prefillSms) {
        editingTransaction?.bankAccountId ?: prefillSms?.let { sms ->
            bankAccounts.find { bank ->
                (!sms.detectedCardLast4.isNullOrBlank() && bank.accountNumberLast4 == sms.detectedCardLast4) ||
                    (!sms.detectedBankName.isNullOrBlank() && bank.bankName.contains(sms.detectedBankName.split(" ").first(), ignoreCase = true))
            }?.id
        } ?: bankAccounts.firstOrNull()?.id
    }

    var type by remember { mutableStateOf(initialType) }
    var title by remember { mutableStateOf(initialTitle) }
    var amount by remember { mutableStateOf(initialAmount) }
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var selectedPaymentMethod by remember { mutableStateOf(initialMethod) }
    var selectedCreditCardId by remember { mutableStateOf(matchedCardId) }
    var selectedBankAccountId by remember { mutableStateOf(matchedBankId) }
    var note by remember {
        mutableStateOf(
            editingTransaction?.note ?: prefillSms?.let { "SMS (${it.sender}): ${it.body.take(80)}" } ?: ""
        )
    }
    var selectedDateMillis by remember {
        mutableLongStateOf(editingTransaction?.dateMillis ?: prefillSms?.dateMillis ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }

    val parsedAmt = amount.replace(",", "").trim().toDoubleOrNull() ?: 0.0
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val dateOptions = listOf(
        0 to "Today",
        1 to "Yesterday",
        2 to "2 Days Ago",
        7 to "1 Week Ago"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = when {
                    editingTransaction != null -> "Edit Transaction"
                    prefillSms != null -> "Verify & Add from Message"
                    else -> "Log New Transaction"
                },
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            if (prefillSms != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, PrimaryNeon.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = prefillSms.body,
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Debit (Expense) / Credit (Income) Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(14.dp))
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (type == TransactionType.EXPENSE) ExpenseRed else Color.Transparent)
                        .clickable {
                            type = TransactionType.EXPENSE
                            if (!selectedCategory.isExpenseCategory) selectedCategory = Category.FOOD
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Debit (Expense)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (type == TransactionType.INCOME) IncomeGreen else Color.Transparent)
                        .clickable {
                            type = TransactionType.INCOME
                            if (selectedCategory.isExpenseCategory) selectedCategory = Category.SALARY
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Credit (Income)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Amount Input (Mandatory *)
            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = it
                    if (showError) showError = false
                },
                label = {
                    Row {
                        Text("Amount ($currencySymbol)")
                        Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                    }
                },
                placeholder = { Text("0.00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = showError && parsedAmt <= 0,
                supportingText = if (showError && parsedAmt <= 0) {
                    { Text("Amount must be greater than 0", color = ExpenseRed) }
                } else null,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Title / Merchant (Mandatory *)
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (showError) showError = false
                },
                label = {
                    Row {
                        Text("Title / Merchant (e.g. Starbucks, Rent)")
                        Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                    }
                },
                placeholder = { Text("Enter title") },
                isError = showError && title.isBlank(),
                supportingText = if (showError && title.isBlank()) {
                    { Text("Title is required", color = ExpenseRed) }
                } else null,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Date Picker / Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Date: ${dateFormat.format(Date(selectedDateMillis))}",
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                TextButton(onClick = { showDatePicker = true }) {
                    Text("Pick Calendar Date", fontSize = 12.sp, color = PrimaryNeon, fontWeight = FontWeight.Bold)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dateOptions) { (days, label) ->
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -days) }
                    val isSameDay = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(cal.time) ==
                        SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date(selectedDateMillis))
                    FilterChip(
                        selected = isSameDay,
                        onClick = { selectedDateMillis = cal.timeInMillis },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon.copy(alpha = 0.4f),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Category Picker
            Text(
                text = "Category *",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))

            val availableCategories = Category.values().filter {
                if (type == TransactionType.INCOME) !it.isExpenseCategory || it == Category.OTHER else it.isExpenseCategory
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableCategories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text("${cat.emoji} ${cat.displayName}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(cat.colorHex).copy(alpha = 0.35f),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Payment Method Selector
            Text(
                text = "Payment Method *",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PaymentMethod.values()) { method ->
                    FilterChip(
                        selected = selectedPaymentMethod == method,
                        onClick = { selectedPaymentMethod = method },
                        label = { Text("${method.icon} ${method.displayName}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Credit Card Selector
            if (selectedPaymentMethod == PaymentMethod.CREDIT_CARD) {
                Spacer(modifier = Modifier.height(10.dp))
                if (creditCards.isNotEmpty()) {
                    Text(
                        text = "Select Credit Card",
                        color = Color(0xFFA5B4FC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(creditCards) { card ->
                            FilterChip(
                                selected = selectedCreditCardId == card.id,
                                onClick = { selectedCreditCardId = card.id },
                                label = { Text("${card.cardName} (••${card.last4Digits})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(card.cardGradientStart),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Tip: Add your cards in the Cards tab to track per-card utilization.",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
            }

            // Linked Bank Account Selector
            if (bankAccounts.isNotEmpty() && selectedPaymentMethod != PaymentMethod.CREDIT_CARD) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Link Bank Account (Updates Cash Flow)",
                    color = Color(0xFF34D399),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(bankAccounts) { bank ->
                        FilterChip(
                            selected = selectedBankAccountId == bank.id,
                            onClick = {
                                selectedBankAccountId = if (selectedBankAccountId == bank.id) null else bank.id
                            },
                            label = {
                                Text("${bank.bankName} ${if (bank.accountNumberLast4.isNotBlank()) "(••${bank.accountNumberLast4})" else ""}")
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF10B981),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Optional Note
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note / Tag (optional)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Save Button
            Button(
                onClick = {
                    if (title.isNotBlank() && parsedAmt > 0) {
                        val chosenBank = bankAccounts.find { it.id == selectedBankAccountId }
                        onSave(
                            title.trim(),
                            parsedAmt,
                            type,
                            selectedCategory,
                            selectedPaymentMethod,
                            if (selectedPaymentMethod == PaymentMethod.CREDIT_CARD) selectedCreditCardId else null,
                            if (selectedPaymentMethod != PaymentMethod.CREDIT_CARD) selectedBankAccountId else null,
                            if (selectedPaymentMethod != PaymentMethod.CREDIT_CARD) chosenBank?.bankName else null,
                            note.trim(),
                            selectedDateMillis,
                            prefillSms?.smsHash ?: editingTransaction?.smsHash
                        )
                        onDismiss()
                    } else {
                        showError = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (type == TransactionType.EXPENSE) ExpenseRed else IncomeGreen
                )
            ) {
                Text(
                    text = when {
                        editingTransaction != null -> "Save Changes"
                        prefillSms != null -> "Add Transaction"
                        else -> "Save Transaction"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            // Preserve time-of-day on picked date
                            val pickedCal = Calendar.getInstance().apply { timeInMillis = picked }
                            val nowCal = Calendar.getInstance()
                            pickedCal.set(Calendar.HOUR_OF_DAY, nowCal.get(Calendar.HOUR_OF_DAY))
                            pickedCal.set(Calendar.MINUTE, nowCal.get(Calendar.MINUTE))
                            selectedDateMillis = pickedCal.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
