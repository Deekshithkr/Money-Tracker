package com.moneytracker.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBorrowedSheet(
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    bankAccounts: List<BankAccountEntity> = emptyList(),
    currencySymbol: String = "₹",
    onDismiss: () -> Unit,
    onSave: (
        personName: String,
        totalAmount: Double,
        receiveMethod: String,
        dueDateMillis: Long,
        isSplit: Boolean,
        splitCount: Int,
        splitDetails: String,
        notes: String,
        lentMethod: String,
        lentBankAccountId: Long?,
        lentBankName: String?,
        lentDateMillis: Long,
        recordOutgoingTransaction: Boolean
    ) -> Unit
) {
    var personName by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var lentMethod by remember { mutableStateOf("UPI") }
    var selectedBankId by remember(bankAccounts) { mutableStateOf(bankAccounts.firstOrNull()?.id) }
    var recordOutgoingTransaction by remember { mutableStateOf(true) }
    var selectedReceiveMethod by remember { mutableStateOf("UPI") }
    var lentDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dueDateMillis by remember {
        mutableLongStateOf(
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 7) }.timeInMillis
        )
    }
    var selectedDuePresetDays by remember { mutableIntStateOf(7) }
    var isSplit by remember { mutableStateOf(false) }
    var splitCount by remember { mutableIntStateOf(2) }
    var customSplitDetails by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    var showLentDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }

    val methods = listOf("UPI", "Cash", "Bank Transfer", "Net Banking")
    val dueOptions = listOf(3 to "3 Days", 7 to "1 Week", 15 to "15 Days", 30 to "1 Month")
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val parsedAmount = amount.replace(",", "").trim().toDoubleOrNull() ?: 0.0
    val splitAmountEach = if (isSplit && splitCount > 0 && parsedAmount > 0) {
        parsedAmount / splitCount
    } else 0.0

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(PrimaryNeon.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.CallSplit,
                        contentDescription = null,
                        tint = PrimaryNeon,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Lend Money & Track Returns",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Record money given to someone and track repayments back",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Person / Borrower Name (Mandatory)
            OutlinedTextField(
                value = personName,
                onValueChange = {
                    personName = it
                    if (showError) showError = false
                },
                label = {
                    Row {
                        Text("Person / Borrower Name")
                        Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                    }
                },
                placeholder = { Text("e.g. Rahul, Dinner Group, Alex") },
                isError = showError && personName.isBlank(),
                supportingText = if (showError && personName.isBlank()) {
                    { Text("Person name is required", color = ExpenseRed) }
                } else null,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Total Amount (Mandatory)
            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = it
                    if (showError) showError = false
                },
                label = {
                    Row {
                        Text("Amount Lent ($currencySymbol)")
                        Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                    }
                },
                placeholder = { Text("0.00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = showError && parsedAmount <= 0,
                supportingText = if (showError && parsedAmount <= 0) {
                    { Text("Amount must be greater than 0", color = ExpenseRed) }
                } else null,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Date Lent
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
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Lent On: ${dateFormat.format(Date(lentDateMillis))}",
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = { showLentDatePicker = true }) {
                    Text("Change Date", fontSize = 12.sp, color = PrimaryNeon, fontWeight = FontWeight.Bold)
                }
            }

            // Paid Using (Lent Method)
            Text(
                text = "Paid Using (How You Lent)",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(methods) { method ->
                    FilterChip(
                        selected = lentMethod == method,
                        onClick = { lentMethod = method },
                        label = { Text(method) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Paid From Bank Account
            if (lentMethod != "Cash" && bankAccounts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Paid From Bank Account",
                    color = IncomeGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(bankAccounts) { bank ->
                        FilterChip(
                            selected = selectedBankId == bank.id,
                            onClick = {
                                selectedBankId = if (selectedBankId == bank.id) null else bank.id
                            },
                            label = {
                                Text("${bank.bankName}${if (bank.accountNumberLast4.isNotBlank()) " (••${bank.accountNumberLast4})" else ""}")
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IncomeGreen,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Deduct from Bank & Log Transaction toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Log Outgoing & Update Bank Balance",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Deducts from selected bank now until repaid",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = recordOutgoingTransaction,
                    onCheckedChange = { recordOutgoingTransaction = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = PrimaryNeon)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Expected Date to Receive Back
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    Text(
                        text = "Expected Return: ${dateFormat.format(Date(dueDateMillis))}",
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                TextButton(onClick = { showDueDatePicker = true }) {
                    Text("Pick Date", fontSize = 12.sp, color = PrimaryNeon, fontWeight = FontWeight.Bold)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dueOptions) { (days, label) ->
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = lentDateMillis
                        add(Calendar.DAY_OF_YEAR, days)
                    }
                    FilterChip(
                        selected = selectedDuePresetDays == days,
                        onClick = {
                            selectedDuePresetDays = days
                            dueDateMillis = cal.timeInMillis
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // How you will receive it back (Method)
            Row {
                Text(
                    text = "Expected Return Method",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(methods) { method ->
                    FilterChip(
                        selected = selectedReceiveMethod == method,
                        onClick = { selectedReceiveMethod = method },
                        label = { Text(method) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Split Toggle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Split with multiple people / parts?",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Split bill or multiple installments",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }

                        Switch(
                            checked = isSplit,
                            onCheckedChange = { isSplit = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = PrimaryNeon)
                        )
                    }

                    if (isSplit) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Number of splits / parts:",
                                color = Color(0xFFCBD5E1),
                                fontSize = 13.sp
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (splitCount > 2) splitCount-- },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .background(SurfaceDark, CircleShape)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }

                                Text(
                                    text = "$splitCount",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )

                                IconButton(
                                    onClick = { if (splitCount < 10) splitCount++ },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .background(SurfaceDark, CircleShape)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        if (splitAmountEach > 0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "↳ Each share: $currencySymbol${"%.2f".format(Locale.US, splitAmountEach)} ($splitCount parts)",
                                color = IncomeGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customSplitDetails,
                            onValueChange = { customSplitDetails = it },
                            label = { Text("Split notes / names (optional)") },
                            placeholder = { Text("e.g. Person A: 500, Person B: 500") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            singleLine = true
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Optional Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Reason / Note (optional)") },
                placeholder = { Text("e.g. Trip dinner, Medical help, Rent share") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Save Button
            Button(
                onClick = {
                    if (personName.isNotBlank() && parsedAmount > 0) {
                        val splitSummary = if (isSplit) {
                            if (customSplitDetails.isNotBlank()) customSplitDetails
                            else "$splitCount parts ($currencySymbol${"%.2f".format(Locale.US, splitAmountEach)} each)"
                        } else ""
                        val chosenBank = if (lentMethod != "Cash") bankAccounts.find { it.id == selectedBankId } else null

                        onSave(
                            personName.trim(),
                            parsedAmount,
                            selectedReceiveMethod,
                            dueDateMillis,
                            isSplit,
                            splitCount,
                            splitSummary,
                            notes.trim(),
                            lentMethod,
                            chosenBank?.id,
                            chosenBank?.bankName,
                            lentDateMillis,
                            recordOutgoingTransaction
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
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Text(
                    text = "Save Lend Record",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showLentDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = lentDateMillis)
        DatePickerDialog(
            onDismissRequest = { showLentDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { picked ->
                            lentDateMillis = picked
                            if (selectedDuePresetDays > 0) {
                                dueDateMillis = Calendar.getInstance().apply {
                                    timeInMillis = picked
                                    add(Calendar.DAY_OF_YEAR, selectedDuePresetDays)
                                }.timeInMillis
                            }
                        }
                        showLentDatePicker = false
                    }
                ) {
                    Text("Confirm", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLentDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDueDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dueDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { picked ->
                            dueDateMillis = picked
                            selectedDuePresetDays = -1
                        }
                        showDueDatePicker = false
                    }
                ) {
                    Text("Confirm", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
