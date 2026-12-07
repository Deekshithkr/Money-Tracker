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
import com.moneytracker.app.model.CustomCategoryEntity
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.ui.components.AddCategoryDialog
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import com.moneytracker.app.ui.theme.WarningAmber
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
    customCategories: List<CustomCategoryEntity> = emptyList(),
    currencySymbol: String = "₹",
    defaultType: TransactionType = TransactionType.EXPENSE,
    editingTransaction: TransactionEntity? = null,
    prefillSms: ProcessedSmsEntity? = null,
    onLendMoneySelected: (() -> Unit)? = null,
    onAddCustomCategory: (name: String, emoji: String, colorHex: Long, isExpense: Boolean) -> Unit = { _, _, _, _ -> },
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
        smsHash: String?,
        newAccountTypeChoice: String?,
        newAccountName: String?,
        newAccountLast4: String?,
        newCardLimit: Double,
        customCategoryName: String?,
        customCategoryEmoji: String?,
        toBankAccountId: Long?,
        toBankName: String?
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

    val detectedBankLabel = prefillSms?.detectedBankName?.trim()?.takeIf { it.isNotBlank() }
    val detectedLast4 = prefillSms?.detectedCardLast4?.trim()?.takeIf { it.isNotBlank() }

    val smsMatchedCard = remember(creditCards, prefillSms) {
        prefillSms?.let {
            SmsTransactionParser.findMatchingCard(it.detectedBankName, it.detectedCardLast4, creditCards)
        }
    }
    val smsMatchedBank = remember(bankAccounts, prefillSms) {
        prefillSms?.let {
            SmsTransactionParser.findMatchingBank(it.detectedBankName, it.detectedCardLast4, bankAccounts)
        }
    }

    val isNewDetectedBank = prefillSms != null &&
        detectedBankLabel != null &&
        smsMatchedBank == null &&
        smsMatchedCard == null

    val matchedCardId = remember(creditCards, editingTransaction, smsMatchedCard) {
        editingTransaction?.creditCardId ?: smsMatchedCard?.id ?: creditCards.firstOrNull()?.id
    }

    val matchedBankId = remember(bankAccounts, editingTransaction, smsMatchedBank) {
        editingTransaction?.bankAccountId ?: smsMatchedBank?.id ?: bankAccounts.firstOrNull()?.id
    }

    var newAccountTypeChoice by remember {
        mutableStateOf(
            if (isNewDetectedBank) {
                if (initialMethod == PaymentMethod.CREDIT_CARD) "CARD" else "BANK"
            } else null
        )
    }
    var newAccountName by remember { mutableStateOf(detectedBankLabel ?: "") }
    var newAccountLast4 by remember { mutableStateOf(detectedLast4 ?: "") }
    var newCardLimitText by remember { mutableStateOf("100000") }

    var type by remember { mutableStateOf(initialType) }
    var title by remember { mutableStateOf(initialTitle) }
    var amount by remember { mutableStateOf(initialAmount) }
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var selectedCustomCategoryName by remember { mutableStateOf(editingTransaction?.customCategoryName) }
    var selectedCustomCategoryEmoji by remember { mutableStateOf(editingTransaction?.customCategoryEmoji) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var selectedPaymentMethod by remember { mutableStateOf(initialMethod) }
    var selectedCreditCardId by remember { mutableStateOf(matchedCardId) }
    var selectedBankAccountId by remember { mutableStateOf(matchedBankId) }
    var selectedToBankAccountId by remember {
        mutableStateOf(
            if (editingTransaction != null) editingTransaction.toBankAccountId
            else bankAccounts.firstOrNull { it.id != matchedBankId }?.id
        )
    }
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
                    type == TransactionType.TRANSFER -> "Bank Self Transfer"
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

                if (isNewDetectedBank) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "New Issuer Detected: ${detectedBankLabel.orEmpty()}",
                            color = WarningAmber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Confirm if this is a Bank Account or Credit Card (Credit Bank) to save and auto-link future SMS:",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "BANK" to "Bank Account",
                                "CARD" to "Credit Card",
                                null to "Skip"
                            ).forEach { (choiceKey, choiceLabel) ->
                                val isSelected = newAccountTypeChoice == choiceKey
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        newAccountTypeChoice = choiceKey
                                        when (choiceKey) {
                                            "CARD" -> selectedPaymentMethod = PaymentMethod.CREDIT_CARD
                                            "BANK" -> if (selectedPaymentMethod == PaymentMethod.CREDIT_CARD) {
                                                selectedPaymentMethod = PaymentMethod.UPI
                                            }
                                        }
                                    },
                                    label = { Text(choiceLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (choiceKey == null) Color(0xFF475569) else PrimaryNeon,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        if (newAccountTypeChoice != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newAccountName,
                                    onValueChange = { newAccountName = it },
                                    label = { Text(if (newAccountTypeChoice == "CARD") "Card / Bank Name" else "Bank Name", fontSize = 11.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.4f)
                                )
                                OutlinedTextField(
                                    value = newAccountLast4,
                                    onValueChange = { if (it.length <= 4) newAccountLast4 = it.filter(Char::isDigit) },
                                    label = { Text("Last 4", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(0.7f)
                                )
                            }
                            if (newAccountTypeChoice == "CARD") {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = newCardLimitText,
                                    onValueChange = { newCardLimitText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text("Credit Limit ($currencySymbol)", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Debit (Expense) / Credit (Income) / Self Transfer / Lend Money Toggle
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
                            selectedCustomCategoryName = null
                            selectedCustomCategoryEmoji = null
                            if (!selectedCategory.isExpenseCategory) selectedCategory = Category.FOOD
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Debit",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (type == TransactionType.INCOME) IncomeGreen else Color.Transparent)
                        .clickable {
                            type = TransactionType.INCOME
                            selectedCustomCategoryName = null
                            selectedCustomCategoryEmoji = null
                            if (selectedCategory.isExpenseCategory) selectedCategory = Category.SALARY
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Credit",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1.25f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (type == TransactionType.TRANSFER) PrimaryNeon else Color.Transparent)
                        .clickable {
                            type = TransactionType.TRANSFER
                            selectedCustomCategoryName = null
                            selectedCustomCategoryEmoji = null
                            selectedCategory = Category.OTHER
                            if (selectedPaymentMethod == PaymentMethod.CREDIT_CARD) {
                                selectedPaymentMethod = PaymentMethod.UPI
                            }
                            if (selectedBankAccountId == null) {
                                selectedBankAccountId = bankAccounts.firstOrNull()?.id
                            }
                            if (selectedToBankAccountId == null || selectedToBankAccountId == selectedBankAccountId) {
                                selectedToBankAccountId = bankAccounts.firstOrNull { it.id != selectedBankAccountId }?.id
                            }
                            showError = false
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⇄ Transfer",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }

                if (editingTransaction == null && prefillSms == null && onLendMoneySelected != null) {
                    Box(
                        modifier = Modifier
                            .weight(0.95f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onLendMoneySelected() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Lend",
                            color = PrimaryNeon,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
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

            val isSelfTransferMode = type == TransactionType.TRANSFER

            // Title / Merchant (Mandatory for Debit/Credit, Optional for Self Transfer)
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (showError) showError = false
                },
                label = {
                    Row {
                        Text(
                            if (isSelfTransferMode) "Transfer Label (optional — auto-fills From → To)"
                            else "Title / Merchant (e.g. Starbucks, Rent)"
                        )
                        if (!isSelfTransferMode) {
                            Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                placeholder = {
                    Text(if (isSelfTransferMode) "e.g. Monthly Savings Transfer" else "Enter title")
                },
                isError = showError && !isSelfTransferMode && title.isBlank(),
                supportingText = if (showError && !isSelfTransferMode && title.isBlank()) {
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

            if (!isSelfTransferMode) {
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
                val matchingCustomCategories = customCategories.filter {
                    it.isExpenseCategory == (type != TransactionType.INCOME)
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableCategories) { cat ->
                        FilterChip(
                            selected = selectedCustomCategoryName == null && selectedCategory == cat,
                            onClick = {
                                selectedCustomCategoryName = null
                                selectedCustomCategoryEmoji = null
                                selectedCategory = cat
                            },
                            label = { Text("${cat.emoji} ${cat.displayName}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(cat.colorHex).copy(alpha = 0.35f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }

                    items(matchingCustomCategories, key = { "custom_cat_${it.id}_${it.name}" }) { customCat ->
                        val isSelected = selectedCustomCategoryName.equals(customCat.name, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCustomCategoryName = customCat.name
                                selectedCustomCategoryEmoji = customCat.emoji
                                selectedCategory = Category.OTHER
                            },
                            label = { Text("${customCat.emoji} ${customCat.name}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(customCat.colorHex).copy(alpha = 0.35f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }

                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showAddCategoryDialog = true },
                            label = { Text("+ Add Category", color = PrimaryNeon, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Payment Method Selector
            Text(
                text = if (isSelfTransferMode) "Transfer Mode *" else "Payment Method *",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))

            val availableMethods = remember(isSelfTransferMode) {
                if (isSelfTransferMode) {
                    PaymentMethod.values().filter { it != PaymentMethod.CREDIT_CARD }
                } else {
                    PaymentMethod.values().toList()
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableMethods) { method ->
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

            // Bank-to-Bank Self Transfer From & To Selectors
            if (isSelfTransferMode) {
                Spacer(modifier = Modifier.height(12.dp))
                if (bankAccounts.size < 2) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Add at least 2 Bank Accounts",
                            color = WarningAmber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Go to Accounts tab -> Add Bank / Card to create a source and destination bank account before logging a Self Transfer.",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                } else {
                    Text(
                        text = "From Bank Account *",
                        color = ExpenseRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bankAccounts) { bank ->
                            FilterChip(
                                selected = selectedBankAccountId == bank.id,
                                onClick = {
                                    selectedBankAccountId = bank.id
                                    if (selectedToBankAccountId == bank.id) {
                                        selectedToBankAccountId = bankAccounts.firstOrNull { it.id != bank.id }?.id
                                    }
                                    if (showError) showError = false
                                },
                                label = {
                                    Text("${bank.bankName} ${if (bank.accountNumberLast4.isNotBlank()) "(••${bank.accountNumberLast4})" else ""}")
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ExpenseRed,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "To Bank Account *",
                            color = IncomeGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = {
                                val oldFrom = selectedBankAccountId
                                val oldTo = selectedToBankAccountId
                                if (oldFrom != null && oldTo != null && oldFrom != oldTo) {
                                    selectedBankAccountId = oldTo
                                    selectedToBankAccountId = oldFrom
                                }
                            }
                        ) {
                            Text("⇄ Swap From / To", color = PrimaryNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bankAccounts) { bank ->
                            val isSameAsSource = selectedBankAccountId == bank.id
                            FilterChip(
                                selected = selectedToBankAccountId == bank.id && !isSameAsSource,
                                enabled = !isSameAsSource,
                                onClick = {
                                    selectedToBankAccountId = bank.id
                                    if (showError) showError = false
                                },
                                label = {
                                    Text("${bank.bankName} ${if (bank.accountNumberLast4.isNotBlank()) "(••${bank.accountNumberLast4})" else ""}")
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IncomeGreen,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    val fromBankObj = bankAccounts.find { it.id == selectedBankAccountId }
                    val toBankObj = bankAccounts.find { it.id == selectedToBankAccountId }
                    if (fromBankObj != null && toBankObj != null && fromBankObj.id != toBankObj.id) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(PrimaryNeon.copy(alpha = 0.14f))
                                .border(1.dp, PrimaryNeon.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "⇄ ${fromBankObj.bankName}  →  ${toBankObj.bankName} (Balance-neutral overall; zero income/expense impact)",
                                color = Color(0xFFE2E8F0),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else if (showError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Select two different bank accounts for From and To.",
                            color = ExpenseRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Credit Card Selector
            if (!isSelfTransferMode && selectedPaymentMethod == PaymentMethod.CREDIT_CARD) {
                Spacer(modifier = Modifier.height(10.dp))
                if (newAccountTypeChoice == "CARD" && newAccountName.isNotBlank()) {
                    Text(
                        text = "New Credit Card '${newAccountName.trim()}' will be added and linked automatically.",
                        color = PrimaryNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (creditCards.isNotEmpty()) {
                    Text(
                        text = "Select Credit Card",
                        color = PrimaryNeon,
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
                                    selectedContainerColor = PrimaryNeon,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Tip: Add cards in Accounts to track per-card utilization.",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
            }

            // Linked Bank Account Selector (for regular Debit / Credit)
            if (!isSelfTransferMode && selectedPaymentMethod != PaymentMethod.CREDIT_CARD) {
                if (newAccountTypeChoice == "BANK" && newAccountName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "New Bank Account '${newAccountName.trim()}' will be added and linked automatically.",
                        color = IncomeGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (bankAccounts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Link Bank Account (Updates Cash Flow)",
                        color = IncomeGreen,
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
                                    selectedContainerColor = IncomeGreen,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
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
                    val effectiveNewChoice = if (newAccountTypeChoice != null && newAccountName.isNotBlank()) newAccountTypeChoice else null
                    val chosenBank = if (effectiveNewChoice == null) bankAccounts.find { it.id == selectedBankAccountId } else null
                    val chosenToBank = if (isSelfTransferMode) bankAccounts.find { it.id == selectedToBankAccountId } else null
                    val isTransferValid = !isSelfTransferMode ||
                        (chosenBank != null && chosenToBank != null && chosenBank.id != chosenToBank.id)
                    val hasTitleOrTransfer = if (isSelfTransferMode) true else title.isNotBlank()

                    if (hasTitleOrTransfer && parsedAmt > 0 && isTransferValid) {
                        val finalTitle = if (isSelfTransferMode && title.isBlank()) {
                            "Transfer: ${chosenBank!!.bankName} → ${chosenToBank!!.bankName}"
                        } else {
                            title.trim()
                        }
                        val parsedLimit = newCardLimitText.trim().toDoubleOrNull() ?: 100000.0
                        onSave(
                            finalTitle,
                            parsedAmt,
                            type,
                            if (isSelfTransferMode) Category.OTHER else selectedCategory,
                            selectedPaymentMethod,
                            if (!isSelfTransferMode && selectedPaymentMethod == PaymentMethod.CREDIT_CARD && effectiveNewChoice == null) selectedCreditCardId else null,
                            if (isSelfTransferMode) chosenBank!!.id else if (selectedPaymentMethod != PaymentMethod.CREDIT_CARD && effectiveNewChoice == null) selectedBankAccountId else null,
                            if (isSelfTransferMode) chosenBank!!.bankName else if (selectedPaymentMethod != PaymentMethod.CREDIT_CARD && effectiveNewChoice == null) chosenBank?.bankName else null,
                            note.trim(),
                            selectedDateMillis,
                            prefillSms?.smsHash ?: editingTransaction?.smsHash,
                            if (isSelfTransferMode) null else effectiveNewChoice,
                            if (!isSelfTransferMode && effectiveNewChoice != null) newAccountName.trim() else null,
                            if (!isSelfTransferMode && effectiveNewChoice != null) newAccountLast4.trim() else null,
                            parsedLimit,
                            if (isSelfTransferMode) null else selectedCustomCategoryName,
                            if (isSelfTransferMode) null else selectedCustomCategoryEmoji,
                            if (isSelfTransferMode) chosenToBank!!.id else null,
                            if (isSelfTransferMode) chosenToBank!!.bankName else null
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
                    containerColor = when (type) {
                        TransactionType.EXPENSE -> ExpenseRed
                        TransactionType.INCOME -> IncomeGreen
                        TransactionType.TRANSFER -> PrimaryNeon
                    }
                )
            ) {
                Text(
                    text = when {
                        editingTransaction != null -> "Save Changes"
                        prefillSms != null -> "Add Transaction"
                        isSelfTransferMode -> "Transfer Funds"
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

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            defaultIsExpense = type != TransactionType.INCOME,
            allowTypeToggle = false,
            titleText = if (type == TransactionType.INCOME) "Add Income Category" else "Add Expense Category",
            onDismiss = { showAddCategoryDialog = false },
            onSave = { name, emoji, colorHex, isExpense ->
                onAddCustomCategory(name, emoji, colorHex, isExpense)
                selectedCustomCategoryName = name
                selectedCustomCategoryEmoji = emoji
                selectedCategory = Category.OTHER
            }
        )
    }
}
