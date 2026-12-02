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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.moneytracker.app.model.BudgetEntity
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.CustomCategoryEntity
import com.moneytracker.app.notification.BudgetProgressInfo
import com.moneytracker.app.notification.BudgetStatusState
import com.moneytracker.app.ui.DashboardUiState
import com.moneytracker.app.ui.components.AddCategoryDialog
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
fun BudgetsScreen(
    state: DashboardUiState,
    currencySymbol: String,
    isBalanceRevealed: Boolean,
    onRequestRevealBalance: () -> Unit,
    onSaveBudget: (Category?, String?, Double, Int) -> Unit,
    onAddCustomCategory: (name: String, emoji: String, colorHex: Long) -> Unit = { _, _, _ -> },
    onDeleteBudget: (BudgetEntity) -> Unit,
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onSelectMonthOffset: (Int) -> Unit = {},
    onSelectCustomRange: (Long, Long) -> Unit = { _, _ -> },
    onSelectAllTime: () -> Unit = {}
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    var showAddBudgetDialog by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var deletingBudget by remember { mutableStateOf<BudgetEntity?>(null) }

    val almostOrOverCount = state.budgetAlertCount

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
                Column {
                    Text(
                        text = "Spending Limits & Alerts",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Monthly Budgets",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = {
                        editingBudget = null
                        showAddBudgetDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Set Budget", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Date Filter Bar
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
                    .padding(bottom = 14.dp)
            )
        }

        // Alert Banner when any budget is almost complete or exceeded
        if (almostOrOverCount > 0) {
            item {
                val hasOver = state.budgetProgressList.any { it.state == BudgetStatusState.EXCEEDED }
                val bannerColor = if (hasOver) ExpenseRed else WarningAmber
                val bgTint = if (hasOver) Color(0xFF281317) else Color(0xFF271F11)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgTint)
                        .border(1.dp, bannerColor.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Budget Alert",
                            tint = bannerColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = if (hasOver) "$almostOrOverCount Budget Alert(s) — Limit Exceeded" else "$almostOrOverCount Budget Almost Complete",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Notifications automatically fire when spending reaches your alert threshold.",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        if (state.budgetProgressList.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = PrimaryNeon,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No Budgets Configured Yet",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Set an Overall Monthly Budget or Category Limits (like Food or Shopping). You'll be notified automatically when a budget is almost complete (e.g. 80%).",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 17.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showAddBudgetDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Create First Budget", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(state.budgetProgressList, key = { it.budget.id }) { info ->
                BudgetProgressCard(
                    info = info,
                    currencySymbol = currencySymbol,
                    isBalanceRevealed = isBalanceRevealed,
                    onRequestRevealBalance = onRequestRevealBalance,
                    formatter = formatter,
                    onEdit = {
                        editingBudget = info.budget
                        showAddBudgetDialog = true
                    },
                    onDelete = { deletingBudget = info.budget },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
        }
    }

    if (showAddBudgetDialog) {
        AddOrEditBudgetDialog(
            existing = editingBudget,
            customCategories = state.customCategories.filter { it.isExpenseCategory },
            currencySymbol = currencySymbol,
            onAddCustomCategory = onAddCustomCategory,
            onDismiss = {
                showAddBudgetDialog = false
                editingBudget = null
            },
            onSave = { category, customKey, limit, threshold ->
                onSaveBudget(category, customKey, limit, threshold)
                showAddBudgetDialog = false
                editingBudget = null
            }
        )
    }

    deletingBudget?.let { b ->
        AlertDialog(
            onDismissRequest = { deletingBudget = null },
            containerColor = SurfaceElevated,
            title = { Text("Delete Budget?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text("Remove budget for ${b.displayName}?", color = Color(0xFFCBD5E1))
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBudget(b)
                        deletingBudget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBudget = null }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
        )
    }
}

@Composable
private fun BudgetProgressCard(
    info: BudgetProgressInfo,
    currencySymbol: String,
    isBalanceRevealed: Boolean,
    onRequestRevealBalance: () -> Unit,
    formatter: NumberFormat,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val budget = info.budget
    val statusColor = when (info.state) {
        BudgetStatusState.EXCEEDED -> ExpenseRed
        BudgetStatusState.ALMOST_COMPLETE -> WarningAmber
        BudgetStatusState.SAFE -> IncomeGreen
    }
    val statusLabel = when (info.state) {
        BudgetStatusState.EXCEEDED -> "EXCEEDED (${info.percentUsed}%)"
        BudgetStatusState.ALMOST_COMPLETE -> "ALMOST COMPLETE (${info.percentUsed}%)"
        BudgetStatusState.SAFE -> "ON TRACK (${info.percentUsed}%)"
    }
    val cardBorder = when (info.state) {
        BudgetStatusState.EXCEEDED -> ExpenseRed.copy(alpha = 0.7f)
        BudgetStatusState.ALMOST_COMPLETE -> WarningAmber.copy(alpha = 0.7f)
        BudgetStatusState.SAFE -> BorderDark
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceElevated)
            .border(1.2.dp, cardBorder, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(statusColor.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(budget.displayEmoji, fontSize = 18.sp)
                }
                Column {
                    Text(
                        text = budget.displayName,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Alert at ${budget.alertThresholdPercent}% used",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ExpenseRed, modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LinearProgressIndicator(
            progress = { info.progressRatio },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape),
            color = statusColor,
            trackColor = Color(0xFF232D3B)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isBalanceRevealed) { onRequestRevealBalance() },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isBalanceRevealed) {
                    "Spent: $currencySymbol${formatter.format(info.spentAmount.toLong())} / $currencySymbol${formatter.format(budget.monthlyLimit.toLong())}"
                } else {
                    "Spent: $currencySymbol•••••• / $currencySymbol••••••"
                },
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            Box(
                modifier = Modifier
                    .background(statusColor.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (info.state == BudgetStatusState.SAFE) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AddOrEditBudgetDialog(
    existing: BudgetEntity?,
    customCategories: List<CustomCategoryEntity> = emptyList(),
    currencySymbol: String,
    onAddCustomCategory: (name: String, emoji: String, colorHex: Long) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit,
    onSave: (Category?, String?, Double, Int) -> Unit
) {
    var isOverall by remember { mutableStateOf(existing?.isOverall ?: true) }
    var selectedCategory by remember { mutableStateOf(existing?.categoryEnum ?: Category.FOOD) }
    var selectedCustomKey by remember {
        mutableStateOf(if (existing?.isCustomCategory == true) existing.categoryName else null)
    }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var limitInput by remember {
        mutableStateOf(existing?.monthlyLimit?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: "")
    }
    var alertThreshold by remember { mutableIntStateOf(existing?.alertThresholdPercent ?: 80) }
    var formError by remember { mutableStateOf(false) }

    val expenseCategories = Category.values().filter { it.isExpenseCategory }
    val thresholds = listOf(70, 75, 80, 85, 90)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text(
                text = if (existing == null) "Set Monthly Budget" else "Edit Budget",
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
                Text("Budget Scope", color = Color(0xFF94A3B8), fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isOverall,
                        onClick = { isOverall = true },
                        label = { Text("🎯 Overall Month") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = !isOverall,
                        onClick = { isOverall = false },
                        label = { Text("📂 By Category") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.White
                        )
                    )
                }

                if (!isOverall) {
                    Text("Select Category", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(expenseCategories) { cat ->
                            FilterChip(
                                selected = selectedCustomKey == null && selectedCategory == cat,
                                onClick = {
                                    selectedCustomKey = null
                                    selectedCategory = cat
                                },
                                label = { Text("${cat.emoji} ${cat.displayName}", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryNeon,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        items(customCategories, key = { "budget_custom_${it.id}_${it.name}" }) { customCat ->
                            val key = BudgetEntity.customKey(customCat.name, customCat.emoji)
                            FilterChip(
                                selected = selectedCustomKey == key,
                                onClick = { selectedCustomKey = key },
                                label = { Text("${customCat.emoji} ${customCat.name}", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryNeon,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showAddCategoryDialog = true },
                                label = { Text("+ Add Category", color = PrimaryNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { limitInput = it; formError = false },
                    label = { Text("Monthly Limit ($currencySymbol) *") },
                    placeholder = { Text("e.g. 25000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = formError && (limitInput.replace(",", "").toDoubleOrNull() ?: 0.0) <= 0,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Text("Notify When Budget Reaches (Almost Complete):", color = Color(0xFF94A3B8), fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(thresholds) { pct ->
                        FilterChip(
                            selected = alertThreshold == pct,
                            onClick = { alertThreshold = pct },
                            label = { Text("$pct%") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarningAmber,
                                selectedLabelColor = Color.Black
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedLimit = limitInput.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                    if (parsedLimit <= 0) {
                        formError = true
                        return@Button
                    }
                    onSave(
                        if (isOverall || selectedCustomKey != null) null else selectedCategory,
                        if (isOverall) null else selectedCustomKey,
                        parsedLimit,
                        alertThreshold
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Text("Save Budget", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            defaultIsExpense = true,
            allowTypeToggle = false,
            titleText = "Add Expense Category",
            onDismiss = { showAddCategoryDialog = false },
            onSave = { name, emoji, colorHex, _ ->
                onAddCustomCategory(name, emoji, colorHex)
                selectedCustomKey = BudgetEntity.customKey(name, emoji)
            }
        )
    }
}
