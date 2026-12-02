package com.moneytracker.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateListOf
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
import com.moneytracker.app.model.BorrowedItemEntity
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import com.moneytracker.app.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class SplitOptionMode(val code: String, val label: String) {
    FULL_PAID("FULL_PAID", "Full Paid"),
    EQUAL("EQUAL", "Divided Equally"),
    MANUAL("MANUAL", "Manual Divide"),
    PERCENTAGE("PERCENTAGE", "By %"),
    SHARES("SHARES", "By Shares (1x, 2x)")
}

private data class SplitParticipantInput(
    val id: Int,
    val name: String,
    val valueText: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBorrowedSheet(
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    bankAccounts: List<BankAccountEntity> = emptyList(),
    currencySymbol: String = "₹",
    onDismiss: () -> Unit,
    onSave: (
        items: List<BorrowedItemEntity>,
        myShareAmount: Double,
        lentMethod: String,
        lentBankAccountId: Long?,
        lentBankName: String?,
        lentDateMillis: Long,
        recordOutgoingTransaction: Boolean,
        splitNote: String
    ) -> Unit
) {
    var splitMode by remember { mutableStateOf(SplitOptionMode.FULL_PAID) }
    var personName by remember { mutableStateOf("") }
    var groupTitle by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }

    // Split participants state
    var nextParticipantId by remember { mutableIntStateOf(3) }
    val participants = remember {
        mutableStateListOf(
            SplitParticipantInput(1, "", ""),
            SplitParticipantInput(2, "", "")
        )
    }
    var includeMyShare by remember { mutableStateOf(false) }
    var myShareInput by remember { mutableStateOf("") }
    var trackEachPersonSeparately by remember { mutableStateOf(true) }
    var totalConfirmed by remember { mutableStateOf(false) }

    // Payment & Return fields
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
    var notes by remember { mutableStateOf("") }

    var showLentDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val methods = listOf("UPI", "Cash", "Bank Transfer", "Net Banking")
    val dueOptions = listOf(3 to "3 Days", 7 to "1 Week", 15 to "15 Days", 30 to "1 Month")
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val parsedAmount = amount.replace(",", "").trim().toDoubleOrNull() ?: 0.0

    // Compute resolved shares per participant + myShare
    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    val participantShares: List<Pair<String, Double>> = when (splitMode) {
        SplitOptionMode.FULL_PAID -> {
            val label = personName.trim().ifBlank { "Borrower" }
            if (parsedAmount > 0) listOf(label to round2(parsedAmount)) else emptyList()
        }
        SplitOptionMode.EQUAL -> {
            val totalPeople = participants.size + if (includeMyShare) 1 else 0
            if (parsedAmount > 0 && totalPeople > 0) {
                val each = round2(parsedAmount / totalPeople)
                participants.mapIndexed { idx, p ->
                    val pName = p.name.trim().ifBlank { "Friend ${idx + 1}" }
                    pName to each
                }
            } else {
                participants.mapIndexed { idx, p ->
                    (p.name.trim().ifBlank { "Friend ${idx + 1}" }) to 0.0
                }
            }
        }
        SplitOptionMode.MANUAL -> {
            participants.mapIndexed { idx, p ->
                val pName = p.name.trim().ifBlank { "Friend ${idx + 1}" }
                val amt = (p.valueText.replace(",", "").trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                pName to round2(amt)
            }
        }
        SplitOptionMode.PERCENTAGE -> {
            participants.mapIndexed { idx, p ->
                val pName = p.name.trim().ifBlank { "Friend ${idx + 1}" }
                val pct = (p.valueText.replace(",", "").trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                pName to round2(parsedAmount * pct / 100.0)
            }
        }
        SplitOptionMode.SHARES -> {
            val myWeight = if (includeMyShare) {
                (myShareInput.replace(",", "").trim().toDoubleOrNull() ?: 1.0).coerceAtLeast(0.0)
            } else 0.0
            val pWeights = participants.map {
                (it.valueText.replace(",", "").trim().toDoubleOrNull() ?: 1.0).coerceAtLeast(0.0)
            }
            val totalWeight = myWeight + pWeights.sum()
            participants.mapIndexed { idx, p ->
                val pName = p.name.trim().ifBlank { "Friend ${idx + 1}" }
                val shareAmt = if (totalWeight > 0 && parsedAmount > 0) {
                    round2(parsedAmount * (pWeights[idx] / totalWeight))
                } else 0.0
                pName to shareAmt
            }
        }
    }

    val computedMyShare: Double = when (splitMode) {
        SplitOptionMode.FULL_PAID -> 0.0
        SplitOptionMode.EQUAL -> {
            val totalPeople = participants.size + if (includeMyShare) 1 else 0
            if (includeMyShare && parsedAmount > 0 && totalPeople > 0) round2(parsedAmount / totalPeople) else 0.0
        }
        SplitOptionMode.MANUAL -> {
            if (includeMyShare) round2((myShareInput.replace(",", "").trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)) else 0.0
        }
        SplitOptionMode.PERCENTAGE -> {
            if (includeMyShare) {
                val pct = (myShareInput.replace(",", "").trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                round2(parsedAmount * pct / 100.0)
            } else 0.0
        }
        SplitOptionMode.SHARES -> {
            if (includeMyShare) {
                val myWeight = (myShareInput.replace(",", "").trim().toDoubleOrNull() ?: 1.0).coerceAtLeast(0.0)
                val pWeightsSum = participants.sumOf {
                    (it.valueText.replace(",", "").trim().toDoubleOrNull() ?: 1.0).coerceAtLeast(0.0)
                }
                val totalWeight = myWeight + pWeightsSum
                if (totalWeight > 0 && parsedAmount > 0) round2(parsedAmount * (myWeight / totalWeight)) else 0.0
            } else 0.0
        }
    }

    val manualAssignedSum = round2(
        participants.sumOf { (it.valueText.replace(",", "").trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) } +
            if (includeMyShare) (myShareInput.replace(",", "").trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) else 0.0
    )
    val isManualExact = parsedAmount > 0 && abs(manualAssignedSum - parsedAmount) <= 0.05
    val isPctExact = parsedAmount > 0 && abs(manualAssignedSum - 100.0) <= 0.1
    val requiresManualConfirm = splitMode == SplitOptionMode.MANUAL || splitMode == SplitOptionMode.PERCENTAGE
    val totalLentToOthers = round2(participantShares.sumOf { it.second })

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
                        text = "Lend Money & Split Bill",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Full paid, equal split, manual divide, % or share ratio",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Split Mode Selector
            Text(
                text = "Split Mode *",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SplitOptionMode.values()) { modeOption ->
                    FilterChip(
                        selected = splitMode == modeOption,
                        onClick = {
                            splitMode = modeOption
                            totalConfirmed = false
                            errorMessage = null
                        },
                        label = { Text(modeOption.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Total Amount Input
            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = it
                    totalConfirmed = false
                    errorMessage = null
                },
                label = {
                    Row {
                        Text(if (splitMode == SplitOptionMode.FULL_PAID) "Amount Lent ($currencySymbol)" else "Total Bill / Split Amount ($currencySymbol)")
                        Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                    }
                },
                placeholder = { Text("0.00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (splitMode == SplitOptionMode.FULL_PAID) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = {
                        personName = it
                        errorMessage = null
                    },
                    label = {
                        Row {
                            Text("Person / Borrower Name")
                            Text(" *", color = ExpenseRed, fontWeight = FontWeight.Bold)
                        }
                    },
                    placeholder = { Text("e.g. Rahul, Alex") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true
                )
            } else {
                // Split Builder Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Split Participants (${participants.size}${if (includeMyShare) " + You" else ""})",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = {
                                    participants.add(SplitParticipantInput(nextParticipantId++, "", ""))
                                    totalConfirmed = false
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = PrimaryNeon, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Add Person", color = PrimaryNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Include My Share Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Include My Share", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Check if you were also part of this expense",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = includeMyShare,
                                onCheckedChange = {
                                    includeMyShare = it
                                    totalConfirmed = false
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = PrimaryNeon)
                            )
                        }

                        if (includeMyShare && splitMode != SplitOptionMode.EQUAL) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("My Share", color = PrimaryNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                OutlinedTextField(
                                    value = myShareInput,
                                    onValueChange = { myShareInput = it; totalConfirmed = false; errorMessage = null },
                                    label = {
                                        Text(
                                            when (splitMode) {
                                                SplitOptionMode.MANUAL -> "My Amt ($currencySymbol)"
                                                SplitOptionMode.PERCENTAGE -> "My %"
                                                else -> "Shares (e.g. 1)"
                                            },
                                            fontSize = 11.sp
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }

                        // Friends rows
                        participants.forEachIndexed { idx, p ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = p.name,
                                    onValueChange = { newName ->
                                        participants[idx] = p.copy(name = newName)
                                        errorMessage = null
                                    },
                                    label = { Text("Person ${idx + 1}", fontSize = 11.sp) },
                                    placeholder = { Text("Friend ${idx + 1}") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.2f)
                                )

                                if (splitMode != SplitOptionMode.EQUAL) {
                                    OutlinedTextField(
                                        value = p.valueText,
                                        onValueChange = { newVal ->
                                            participants[idx] = p.copy(valueText = newVal)
                                            totalConfirmed = false
                                            errorMessage = null
                                        },
                                        label = {
                                            Text(
                                                when (splitMode) {
                                                    SplitOptionMode.MANUAL -> "Amt ($currencySymbol)"
                                                    SplitOptionMode.PERCENTAGE -> "%"
                                                    else -> "Share (x)"
                                                },
                                                fontSize = 11.sp
                                            )
                                        },
                                        placeholder = { Text(if (splitMode == SplitOptionMode.SHARES) "1" else "0") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    val eqAmt = participantShares.getOrNull(idx)?.second ?: 0.0
                                    Text(
                                        text = "$currencySymbol${"%.2f".format(Locale.US, eqAmt)}",
                                        color = IncomeGreen,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                }

                                if (requiresManualConfirm && parsedAmount > 0) {
                                    val target = if (splitMode == SplitOptionMode.MANUAL) parsedAmount else 100.0
                                    val currentVal = p.valueText.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                                    val othersVal = manualAssignedSum - currentVal
                                    val fillVal = (target - othersVal).coerceAtLeast(0.0)
                                    TextButton(
                                        onClick = {
                                            participants[idx] = p.copy(
                                                valueText = round2(fillVal).toBigDecimal().stripTrailingZeros().toPlainString()
                                            )
                                            totalConfirmed = false
                                            errorMessage = null
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("Fill", color = PrimaryNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (participants.size > 1) {
                                    IconButton(
                                        onClick = {
                                            participants.removeAt(idx)
                                            totalConfirmed = false
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = ExpenseRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        // Confirm Total Status Bar for Manual / Percentage Divide
                        if (requiresManualConfirm) {
                            val isExact = if (splitMode == SplitOptionMode.MANUAL) isManualExact else isPctExact
                            val statusColor = if (isExact) IncomeGreen else WarningAmber
                            val summaryLabel = if (splitMode == SplitOptionMode.MANUAL) {
                                val diff = round2(parsedAmount - manualAssignedSum)
                                if (isExact) {
                                    "Assigned $currencySymbol${"%.2f".format(Locale.US, manualAssignedSum)} / $currencySymbol${"%.2f".format(Locale.US, parsedAmount)} (Matches!)"
                                } else if (diff > 0) {
                                    "Assigned $currencySymbol${"%.2f".format(Locale.US, manualAssignedSum)} • Remaining: $currencySymbol${"%.2f".format(Locale.US, diff)}"
                                } else {
                                    "Over-assigned by $currencySymbol${"%.2f".format(Locale.US, abs(diff))}"
                                }
                            } else {
                                val diff = round2(100.0 - manualAssignedSum)
                                if (isExact) {
                                    "Assigned ${"%.1f".format(Locale.US, manualAssignedSum)}% / 100% (Matches!)"
                                } else if (diff > 0) {
                                    "Assigned ${"%.1f".format(Locale.US, manualAssignedSum)}% • Remaining: ${"%.1f".format(Locale.US, diff)}%"
                                } else {
                                    "Over 100% by ${"%.1f".format(Locale.US, abs(diff))}%"
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceDark)
                                    .border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Text(summaryLabel, color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = totalConfirmed && isExact,
                                        onCheckedChange = { checked ->
                                            if (isExact) {
                                                totalConfirmed = checked
                                                errorMessage = null
                                            } else {
                                                errorMessage = "Please match the full total before confirming."
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = IncomeGreen)
                                    )
                                    Text(
                                        text = "Confirm Total matches split breakdown",
                                        color = if (isExact) Color.White else Color(0xFF64748B),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Separate trackers vs Single group tracker
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Track Each Person Separately", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (trackEachPersonSeparately) "Creates individual record per person to settle independently"
                                    else "Saves as one combined group split record",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = trackEachPersonSeparately,
                                onCheckedChange = { trackEachPersonSeparately = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = PrimaryNeon)
                            )
                        }

                        if (!trackEachPersonSeparately) {
                            OutlinedTextField(
                                value = groupTitle,
                                onValueChange = { groupTitle = it },
                                label = { Text("Group Label (optional)") },
                                placeholder = { Text("e.g. Goa Trip, Team Dinner") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Live Split Preview Summary
            if (parsedAmount > 0 && splitMode != SplitOptionMode.FULL_PAID) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PrimaryNeon.copy(alpha = 0.1f))
                        .border(1.dp, PrimaryNeon.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Waiting back from others:", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                            Text(
                                text = "$currencySymbol${"%.2f".format(Locale.US, totalLentToOthers)}",
                                color = IncomeGreen,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (computedMyShare > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Your personal share:", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                Text(
                                    text = "$currencySymbol${"%.2f".format(Locale.US, computedMyShare)}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        participantShares.forEach { (pName, pAmt) ->
                            Text(
                                text = "• $pName: $currencySymbol${"%.2f".format(Locale.US, pAmt)}",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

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
                text = "Paid Using (How You Paid)",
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
                        text = "Deducts paid amount from selected bank now until repaid",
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

            Text(
                text = "Expected Return Method *",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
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

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Reason / Note (optional)") },
                placeholder = { Text("e.g. Trip dinner, Medical help, Rent share") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = err, color = ExpenseRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (parsedAmount <= 0) {
                        errorMessage = "Please enter an amount greater than 0."
                        return@Button
                    }
                    if (splitMode == SplitOptionMode.FULL_PAID && personName.isBlank()) {
                        errorMessage = "Please enter the borrower / person name."
                        return@Button
                    }
                    if (splitMode == SplitOptionMode.MANUAL && (!isManualExact || !totalConfirmed)) {
                        errorMessage = "Assigned amounts must equal total and 'Confirm Total' must be checked."
                        return@Button
                    }
                    if (splitMode == SplitOptionMode.PERCENTAGE && (!isPctExact || !totalConfirmed)) {
                        errorMessage = "Assigned percentages must equal 100% and 'Confirm Total' must be checked."
                        return@Button
                    }
                    if (splitMode != SplitOptionMode.FULL_PAID && totalLentToOthers <= 0.0) {
                        errorMessage = "At least one other person must owe more than 0."
                        return@Button
                    }

                    val chosenBank = if (lentMethod != "Cash") bankAccounts.find { it.id == selectedBankId } else null
                    val breakdownText = participantShares.joinToString(", ") { (n, a) ->
                        "$n: $currencySymbol${"%.2f".format(Locale.US, a)}"
                    } + if (computedMyShare > 0) " (My share: $currencySymbol${"%.2f".format(Locale.US, computedMyShare)})" else ""

                    val entitiesToSave = if (splitMode == SplitOptionMode.FULL_PAID) {
                        listOf(
                            BorrowedItemEntity(
                                personName = personName.trim(),
                                totalAmount = parsedAmount,
                                receiveMethod = selectedReceiveMethod,
                                dueDateMillis = dueDateMillis,
                                isSplit = false,
                                splitCount = 1,
                                splitDetails = "",
                                dateMillis = lentDateMillis,
                                notes = notes.trim(),
                                lentMethod = lentMethod,
                                lentBankAccountId = chosenBank?.id,
                                lentBankName = chosenBank?.bankName,
                                splitMode = splitMode.code,
                                myShareAmount = 0.0
                            )
                        )
                    } else if (trackEachPersonSeparately) {
                        participantShares.filter { it.second > 0.0 }.map { (pName, pAmt) ->
                            BorrowedItemEntity(
                                personName = pName,
                                totalAmount = pAmt,
                                receiveMethod = selectedReceiveMethod,
                                dueDateMillis = dueDateMillis,
                                isSplit = true,
                                splitCount = participantShares.size + if (includeMyShare) 1 else 0,
                                splitDetails = "${splitMode.label}: $breakdownText",
                                dateMillis = lentDateMillis,
                                notes = notes.trim(),
                                lentMethod = lentMethod,
                                lentBankAccountId = chosenBank?.id,
                                lentBankName = chosenBank?.bankName,
                                splitMode = splitMode.code,
                                myShareAmount = computedMyShare
                            )
                        }
                    } else {
                        val combinedName = groupTitle.trim().ifBlank {
                            participantShares.joinToString(", ") { it.first }
                        }
                        listOf(
                            BorrowedItemEntity(
                                personName = combinedName,
                                totalAmount = totalLentToOthers,
                                receiveMethod = selectedReceiveMethod,
                                dueDateMillis = dueDateMillis,
                                isSplit = true,
                                splitCount = participantShares.size + if (includeMyShare) 1 else 0,
                                splitDetails = "${splitMode.label}: $breakdownText",
                                dateMillis = lentDateMillis,
                                notes = notes.trim(),
                                lentMethod = lentMethod,
                                lentBankAccountId = chosenBank?.id,
                                lentBankName = chosenBank?.bankName,
                                splitMode = splitMode.code,
                                myShareAmount = computedMyShare
                            )
                        )
                    }

                    onSave(
                        entitiesToSave,
                        computedMyShare,
                        lentMethod,
                        chosenBank?.id,
                        chosenBank?.bankName,
                        lentDateMillis,
                        recordOutgoingTransaction,
                        notes.trim().ifBlank { groupTitle.trim() }
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (splitMode == SplitOptionMode.FULL_PAID) "Save Lend Record" else "Save Split & Lend",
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
                ) { Text("Confirm", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showLentDatePicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = pickerState) }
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
                ) { Text("Confirm", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = pickerState) }
    }
}
