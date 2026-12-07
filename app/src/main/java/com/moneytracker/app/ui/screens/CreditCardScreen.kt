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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import com.moneytracker.app.model.BankAccountType
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.ui.DashboardUiState
import com.moneytracker.app.ui.components.AddAccountDialog
import com.moneytracker.app.ui.components.CreditCardVisual
import com.moneytracker.app.ui.components.DateFilterBar
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import com.moneytracker.app.ui.theme.WarningAmber
import java.text.NumberFormat
import java.util.Locale

@Composable
fun CreditCardScreen(
    state: DashboardUiState,
    currencySymbol: String,
    isBalanceRevealed: Boolean = true,
    onToggleRevealBalance: () -> Unit = {},
    onSettleCard: (CreditCardEntity, Double, BankAccountEntity?) -> Unit,
    onAddNewCard: (CreditCardEntity) -> Unit,
    onAddNewBank: (name: String, last4: String, type: BankAccountType, balance: Double) -> Unit = { _, _, _, _ -> },
    onUpdateBank: (BankAccountEntity) -> Unit = {},
    onDeleteBank: (BankAccountEntity) -> Unit = {},
    onDeleteCard: (CreditCardEntity) -> Unit = {},
    onSelfTransfer: () -> Unit = {},
    onEditTransaction: (TransactionEntity) -> Unit = {},
    onDeleteTransaction: (TransactionEntity) -> Unit = {},
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onSelectMonthOffset: (Int) -> Unit = {},
    onSelectCustomRange: (Long, Long) -> Unit = { _, _ -> },
    onSelectAllTime: () -> Unit = {}
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    var accountScope by remember { mutableIntStateOf(0) } // 0 = All, 1 = Banks, 2 = Credit Cards
    var selectedFilterCardId by remember { mutableStateOf<Long?>(null) }
    var settlingCard by remember { mutableStateOf<CreditCardEntity?>(null) }
    var settleAmountInput by remember { mutableStateOf("") }
    var settleBankId by remember { mutableStateOf<Long?>(null) }
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var editingBank by remember { mutableStateOf<BankAccountEntity?>(null) }
    var deletingBank by remember { mutableStateOf<BankAccountEntity?>(null) }
    var deletingCard by remember { mutableStateOf<CreditCardEntity?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val totalCcSpend = state.monthlyCreditCardSpend
    val totalOutstanding = state.cardOutstandingMap.values.sum()
    val totalLimit = state.creditCards.sumOf { it.creditLimit }.let { if (it <= 0) 1.0 else it }
    val overallUtilization = ((totalOutstanding / totalLimit) * 100).toInt()

    val ccTransactions = remember(state.periodTransactions, selectedFilterCardId) {
        state.periodTransactions.filter {
            (it.paymentMethod == PaymentMethod.CREDIT_CARD || it.creditCardId != null) &&
                (selectedFilterCardId == null || it.creditCardId == selectedFilterCardId)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceDark),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Banks & Credit Cards",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Accounts Hub",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onToggleRevealBalance,
                        modifier = Modifier
                            .size(38.dp)
                            .background(SurfaceElevated, CircleShape)
                            .border(1.dp, BorderDark, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isBalanceRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle Balance Visibility",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Button(
                        onClick = { showAddAccountDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Bank / Card", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Date Range Selector
        item {
            DateFilterBar(
                currentFilter = state.dateFilter,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onSelectMonthOffset = onSelectMonthOffset,
                onSelectCustomRange = onSelectCustomRange,
                onSelectAllTime = onSelectAllTime,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp)
            )
        }

        // Scope Toggle: All / Banks / Credit Cards
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to "All (${state.bankAccounts.size + state.creditCards.size})",
                    1 to "🏦 Banks (${state.bankAccounts.size})",
                    2 to "💳 Cards (${state.creditCards.size})"
                ).forEach { (idx, label) ->
                    FilterChip(
                        selected = accountScope == idx,
                        onClick = { accountScope = idx },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // BANK ACCOUNTS SECTION
        if (accountScope == 0 || accountScope == 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bank Accounts (${state.bankAccounts.size})",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (state.bankAccounts.size >= 2) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(PrimaryNeon.copy(alpha = 0.16f))
                                .border(1.dp, PrimaryNeon.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .clickable { onSelfTransfer() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "⇄ Self Transfer",
                                color = PrimaryNeon,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (state.bankCashFlows.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                            .clickable { showAddAccountDialog = true }
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No bank accounts yet. Tap '+ Add Bank / Card' to connect one.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(state.bankCashFlows, key = { "bank_${it.bank.id}" }) { flow ->
                    val bank = flow.bank
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, BorderDark, RoundedCornerShape(18.dp))
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(IncomeGreen.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalance,
                                        contentDescription = null,
                                        tint = IncomeGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = bank.bankName,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${bank.accountType.displayName} ${if (bank.accountNumberLast4.isNotBlank()) "• xx" + bank.accountNumberLast4 else ""}",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isBalanceRevealed) {
                                        "$currencySymbol${formatter.format(flow.currentBalance.toLong())}"
                                    } else {
                                        "$currencySymbol••••••"
                                    },
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = if (!isBalanceRevealed) Modifier.clickable { onToggleRevealBalance() } else Modifier
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(onClick = { editingBank = bank }, modifier = Modifier.size(28.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Bank",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                IconButton(onClick = { deletingBank = bank }, modifier = Modifier.size(28.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Bank",
                                        tint = Color(0xFF64748B),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = BorderDark, thickness = 0.5.dp)
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isBalanceRevealed) "In: +$currencySymbol${formatter.format(flow.totalInflow.toLong())}" else "In: +$currencySymbol••••",
                                color = IncomeGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (isBalanceRevealed) "Out: -$currencySymbol${formatter.format(flow.totalOutflow.toLong())}" else "Out: -$currencySymbol••••",
                                color = ExpenseRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // CREDIT CARDS SECTION
        if (accountScope == 0 || accountScope == 2) {
            item {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Credit Cards (${state.creditCards.size})",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )

                // Aggregate Summary Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
                        .clickable(enabled = !isBalanceRevealed) { onToggleRevealBalance() }
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "CREDIT CARD SPEND (${state.dateFilter.label.uppercase()})",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isBalanceRevealed) "$currencySymbol${formatter.format(totalCcSpend.toLong())}" else "$currencySymbol••••••",
                                    color = Color.White,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            val isSafe = overallUtilization <= 30
                            val statusClr = if (isSafe) IncomeGreen else WarningAmber
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(statusClr.copy(alpha = 0.15f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        imageVector = if (isSafe) Icons.Default.CheckCircle else Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = statusClr,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$overallUtilization% used",
                                        color = statusClr,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isBalanceRevealed) "Unpaid Due: $currencySymbol${formatter.format(totalOutstanding.toLong())}" else "Unpaid Due: $currencySymbol••••••",
                                color = Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (isBalanceRevealed) "Avail: $currencySymbol${formatter.format((totalLimit - totalOutstanding).coerceAtLeast(0.0).toLong())}" else "Avail: $currencySymbol••••••",
                                color = IncomeGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (state.creditCards.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                            .clickable { showAddAccountDialog = true }
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No credit cards added yet. Tap '+ Add Bank / Card' above.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(state.creditCards, key = { "card_${it.id}" }) { card ->
                    val cardSpend = state.cardSpendMap[card.id] ?: 0.0
                    val cardOutstanding = state.cardOutstandingMap[card.id] ?: cardSpend
                    CreditCardVisual(
                        card = card,
                        currentSpend = cardSpend,
                        outstandingBalance = cardOutstanding,
                        isBalanceRevealed = isBalanceRevealed,
                        onRequestReveal = onToggleRevealBalance,
                        onPayClick = {
                            settlingCard = card
                            settleBankId = state.bankAccounts.firstOrNull()?.id
                            val defaultPay = if (cardOutstanding > 0) cardOutstanding else cardSpend
                            settleAmountInput = defaultPay.toBigDecimal().stripTrailingZeros().toPlainString()
                        },
                        onDeleteClick = { deletingCard = it },
                        currencySymbol = currencySymbol,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
            }

            // Card Transactions
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Card Transactions (${state.dateFilter.label})",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedFilterCardId == null,
                            onClick = { selectedFilterCardId = null },
                            label = { Text("All Cards") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryNeon,
                                selectedLabelColor = Color.White
                            )
                        )
                    }

                    items(state.creditCards) { card ->
                        FilterChip(
                            selected = selectedFilterCardId == card.id,
                            onClick = { selectedFilterCardId = card.id },
                            label = { Text("${card.cardName} (••${card.last4Digits})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryNeon,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (ccTransactions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No card transactions found for ${state.dateFilter.label}.",
                            color = Color(0xFF64748B),
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(ccTransactions, key = { "tx_${it.id}" }) { tx ->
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
    }

    // Unified Add Bank / Credit Card Dialog
    if (showAddAccountDialog) {
        AddAccountDialog(
            initialMode = if (accountScope == 2) 1 else 0,
            onDismiss = { showAddAccountDialog = false },
            onSaveBank = { name, last4, type, balance ->
                onAddNewBank(name, last4, type, balance)
            },
            onSaveCard = { card ->
                onAddNewCard(card)
            }
        )
    }

    // Edit Bank Account Dialog
    editingBank?.let { bank ->
        AddAccountDialog(
            initialMode = 0,
            editingBank = bank,
            onDismiss = { editingBank = null },
            onSaveBank = { _, _, _, _ -> },
            onUpdateBank = { updated ->
                onUpdateBank(updated)
                editingBank = null
            },
            onSaveCard = {}
        )
    }

    // Settle Bill Dialog
    settlingCard?.let { card ->
        AlertDialog(
            onDismissRequest = { settlingCard = null },
            containerColor = SurfaceElevated,
            title = {
                Text("Settle Bill for ${card.cardName}", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        text = "Enter amount to pay ending in •••• ${card.last4Digits}:",
                        color = Color(0xFF94A3B8),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = settleAmountInput,
                        onValueChange = { settleAmountInput = it },
                        label = { Text("Payment Amount ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    if (state.bankAccounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Pay From Bank Account:", color = IncomeGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.bankAccounts) { bank ->
                                FilterChip(
                                    selected = settleBankId == bank.id,
                                    onClick = { settleBankId = if (settleBankId == bank.id) null else bank.id },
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
                        val amt = settleAmountInput.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            val chosenBank = state.bankAccounts.find { it.id == settleBankId }
                            onSettleCard(card, amt, chosenBank)
                        }
                        settlingCard = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
                ) {
                    Text("Confirm Payment", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { settlingCard = null }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    // Delete Bank Confirmation
    deletingBank?.let { bank ->
        AlertDialog(
            onDismissRequest = { deletingBank = null },
            containerColor = SurfaceElevated,
            title = { Text("Delete Bank Account?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Remove ${bank.bankName}? Historical transactions stay in your ledger.", color = Color(0xFFCBD5E1)) },
            confirmButton = {
                Button(
                    onClick = { onDeleteBank(bank); deletingBank = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) { Text("Delete", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { deletingBank = null }) { Text("Cancel", color = Color(0xFF94A3B8)) } }
        )
    }

    // Delete Card Confirmation
    deletingCard?.let { card ->
        AlertDialog(
            onDismissRequest = { deletingCard = null },
            containerColor = SurfaceElevated,
            title = { Text("Delete Credit Card?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Remove ${card.cardName} (••${card.last4Digits})?", color = Color(0xFFCBD5E1)) },
            confirmButton = {
                Button(
                    onClick = { onDeleteCard(card); deletingCard = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) { Text("Delete", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { deletingCard = null }) { Text("Cancel", color = Color(0xFF94A3B8)) } }
        )
    }

    // Delete Transaction Confirmation
    deletingTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTx = null },
            containerColor = SurfaceElevated,
            title = { Text("Delete Transaction?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Delete \"${tx.title}\" ($currencySymbol${formatter.format(tx.amount.toLong())})? Card spend and linked bank balances will update automatically.",
                    color = Color(0xFFCBD5E1)
                )
            },
            confirmButton = {
                Button(
                    onClick = { onDeleteTransaction(tx); deletingTx = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) { Text("Delete", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { deletingTx = null }) { Text("Cancel", color = Color(0xFF94A3B8)) } }
        )
    }
}
