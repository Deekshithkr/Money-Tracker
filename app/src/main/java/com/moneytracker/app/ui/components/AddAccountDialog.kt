package com.moneytracker.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.model.BankAccountType
import com.moneytracker.app.model.CreditCardEntity
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.PrimaryNeon

@Composable
fun AddAccountDialog(
    initialMode: Int = 0, // 0 = Bank Account, 1 = Credit Card
    editingBank: BankAccountEntity? = null,
    onDismiss: () -> Unit,
    onSaveBank: (name: String, last4: String, type: BankAccountType, balance: Double) -> Unit,
    onUpdateBank: (BankAccountEntity) -> Unit = {},
    onSaveCard: (CreditCardEntity) -> Unit
) {
    val isEditingBank = editingBank != null
    var mode by remember(editingBank) { mutableIntStateOf(if (isEditingBank) 0 else initialMode) }

    // Bank fields
    var bankName by remember(editingBank) { mutableStateOf(editingBank?.bankName ?: "") }
    var accountHolder by remember(editingBank) { mutableStateOf(editingBank?.accountHolder ?: "") }
    var bankLast4 by remember(editingBank) { mutableStateOf(editingBank?.accountNumberLast4 ?: "") }
    var openingBalance by remember(editingBank) {
        mutableStateOf(
            editingBank?.initialBalance?.let {
                if (it == 0.0) "0" else it.toBigDecimal().stripTrailingZeros().toPlainString()
            } ?: ""
        )
    }
    var selectedBankType by remember(editingBank) { mutableStateOf(editingBank?.accountType ?: BankAccountType.SAVINGS) }
    var isPrimaryBank by remember(editingBank) { mutableStateOf(editingBank?.isPrimary ?: false) }

    // Card fields
    var cardName by remember { mutableStateOf("") }
    var cardBankName by remember { mutableStateOf("") }
    var cardLast4 by remember { mutableStateOf("") }
    var creditLimit by remember { mutableStateOf("") }
    var billingDay by remember { mutableStateOf("15") }
    var dueDay by remember { mutableStateOf("5") }
    var selectedNetwork by remember { mutableStateOf("VISA") }

    var formError by remember { mutableStateOf(false) }

    val presetBanks = listOf("HDFC Bank", "ICICI Bank", "SBI", "Axis Bank", "Kotak")
    val networks = listOf("VISA", "MASTERCARD", "RUPAY", "AMEX")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161E29),
        title = {
            Text(
                text = when {
                    isEditingBank -> "Edit Bank Account"
                    mode == 0 -> "Add Bank Account"
                    else -> "Add Credit Card"
                },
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
                // Single unified switcher for Bank vs Credit Card (hidden when editing an existing bank)
                if (!isEditingBank) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = mode == 0,
                            onClick = { mode = 0; formError = false },
                            label = { Text("🏦 Bank Account") },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryNeon,
                                selectedLabelColor = Color.White
                            )
                        )
                        FilterChip(
                            selected = mode == 1,
                            onClick = { mode = 1; formError = false },
                            label = { Text("💳 Credit Card") },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryNeon,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                if (mode == 0) {
                    Text("Popular Banks:", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(presetBanks) { preset ->
                            FilterChip(
                                selected = bankName == preset,
                                onClick = { bankName = preset; formError = false },
                                label = { Text(preset, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryNeon,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it; formError = false },
                        label = {
                            Row {
                                Text("Bank Name")
                                Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                            }
                        },
                        placeholder = { Text("e.g. HDFC Bank, SBI") },
                        isError = formError && bankName.isBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bankLast4,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) bankLast4 = it },
                            label = { Text("Last 4 Digits") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = openingBalance,
                            onValueChange = { openingBalance = it },
                            label = { Text("Opening Bal (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1.3f),
                            singleLine = true
                        )
                    }

                    Text("Account Type:", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BankAccountType.values()) { type ->
                            FilterChip(
                                selected = selectedBankType == type,
                                onClick = { selectedBankType = type },
                                label = { Text(type.displayName, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryNeon,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    if (isEditingBank) {
                        OutlinedTextField(
                            value = accountHolder,
                            onValueChange = { accountHolder = it },
                            label = { Text("Account Holder (optional)") },
                            placeholder = { Text("e.g. Deekshith") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Primary Bank Account", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                            Switch(
                                checked = isPrimaryBank,
                                onCheckedChange = { isPrimaryBank = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = PrimaryNeon)
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = cardName,
                        onValueChange = { cardName = it; formError = false },
                        label = {
                            Row {
                                Text("Card Name")
                                Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                            }
                        },
                        placeholder = { Text("e.g. Regalia Gold, Amazon Pay") },
                        isError = formError && cardName.isBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = cardBankName,
                        onValueChange = { cardBankName = it; formError = false },
                        label = {
                            Row {
                                Text("Issuing Bank")
                                Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                            }
                        },
                        placeholder = { Text("e.g. HDFC Bank, ICICI Bank") },
                        isError = formError && cardBankName.isBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cardLast4,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) cardLast4 = it },
                            label = {
                                Row {
                                    Text("Last 4")
                                    Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                                }
                            },
                            placeholder = { Text("4892") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = formError && cardLast4.length < 4,
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = creditLimit,
                            onValueChange = { creditLimit = it; formError = false },
                            label = {
                                Row {
                                    Text("Limit")
                                    Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                                }
                            },
                            placeholder = { Text("200000") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            isError = formError && (creditLimit.replace(",", "").toDoubleOrNull() ?: 0.0) <= 0,
                            modifier = Modifier.weight(1.4f),
                            singleLine = true
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = billingDay,
                            onValueChange = { if (it.length <= 2) billingDay = it.filter { c -> c.isDigit() } },
                            label = { Text("Statement Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = dueDay,
                            onValueChange = { if (it.length <= 2) dueDay = it.filter { c -> c.isDigit() } },
                            label = { Text("Due Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Text("Network:", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(networks) { net ->
                            FilterChip(
                                selected = selectedNetwork == net,
                                onClick = { selectedNetwork = net },
                                label = { Text(net, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryNeon,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (mode == 0) {
                        if (bankName.isBlank()) {
                            formError = true
                            return@Button
                        }
                        val bal = openingBalance.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                        if (editingBank != null) {
                            onUpdateBank(
                                editingBank.copy(
                                    bankName = bankName.trim(),
                                    accountHolder = accountHolder.trim(),
                                    accountNumberLast4 = bankLast4.trim(),
                                    accountType = selectedBankType,
                                    initialBalance = bal,
                                    isPrimary = isPrimaryBank
                                )
                            )
                        } else {
                            onSaveBank(bankName.trim(), bankLast4.trim(), selectedBankType, bal)
                        }
                    } else {
                        val parsedLimit = creditLimit.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                        if (cardName.isBlank() || cardBankName.isBlank() || cardLast4.length < 4 || parsedLimit <= 0) {
                            formError = true
                            return@Button
                        }
                        val bDay = (billingDay.toIntOrNull() ?: 15).coerceIn(1, 31)
                        val dDay = (dueDay.toIntOrNull() ?: 5).coerceIn(1, 31)
                        onSaveCard(
                            CreditCardEntity(
                                cardName = cardName.trim(),
                                bankName = cardBankName.trim(),
                                last4Digits = cardLast4.trim(),
                                creditLimit = parsedLimit,
                                billingCycleDay = bDay,
                                paymentDueDay = dDay,
                                cardGradientStart = 0xFF161E29,
                                cardGradientEnd = 0xFF1F2A3A,
                                network = selectedNetwork
                            )
                        )
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Text(
                    text = when {
                        isEditingBank -> "Save Changes"
                        mode == 0 -> "Save Bank"
                        else -> "Save Card"
                    },
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )
}
