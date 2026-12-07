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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.model.Category
import com.moneytracker.app.model.PaymentMethod
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.ui.DashboardUiState
import com.moneytracker.app.ui.components.AnimatedDonutChart
import com.moneytracker.app.ui.components.DateFilterBar
import com.moneytracker.app.ui.components.SpendingBarChart
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun AnalyticsScreen(
    state: DashboardUiState,
    currencySymbol: String,
    isBalanceRevealed: Boolean = true,
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onSelectMonthOffset: (Int) -> Unit = {},
    onSelectCustomRange: (Long, Long) -> Unit = { _, _ -> },
    onSelectAllTime: () -> Unit = {},
    onSelectBankFilter: (Long?) -> Unit = {},
    onEditTransaction: (TransactionEntity) -> Unit = {}
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    val txDateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    var selectedCategoryKey by remember { mutableStateOf<String?>(null) }

    fun maskableAmount(amount: Double): String {
        return if (isBalanceRevealed) "$currencySymbol${formatter.format(amount.toLong())}" else "$currencySymbol••••••"
    }

    val transactionsByCategoryKey = remember(state.periodTransactions) {
        state.periodTransactions
            .filter { it.type == TransactionType.EXPENSE }
            .sortedByDescending { it.dateMillis }
            .groupBy { tx ->
                val customName = tx.customCategoryName?.takeIf { it.isNotBlank() }
                if (customName != null) "CUSTOM:${customName.lowercase()}" else "ENUM:${tx.category.name}"
            }
    }

    var expandedCategoryKeys by remember(state.categoryAnalytics) {
        mutableStateOf(state.categoryAnalytics.map { it.key }.toSet())
    }
    val allExpanded = state.categoryAnalytics.isNotEmpty() &&
        expandedCategoryKeys.size >= state.categoryAnalytics.size

    val totalExpense = state.monthlyExpense
    val totalIncome = state.monthlyIncome
    val savingsRate = remember(totalIncome, totalExpense) {
        if (totalIncome > 0) (((totalIncome - totalExpense) / totalIncome) * 100).toInt().coerceIn(0, 100) else 0
    }
    val spanDays = remember(state.dateFilter) {
        val diff = ((state.dateFilter.endMillis - state.dateFilter.startMillis) / 86_400_000L).toInt()
        diff.coerceIn(1, 365)
    }

    val diffFromPrev = state.monthlyExpense - state.previousPeriodExpense
    val diffPercent = if (state.previousPeriodExpense > 0) {
        ((abs(diffFromPrev) / state.previousPeriodExpense) * 100).toInt()
    } else 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceDark),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Top Header + Date Range Filter
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Spending Intelligence",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Visual Analytics",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                DateFilterBar(
                    currentFilter = state.dateFilter,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onSelectMonthOffset = onSelectMonthOffset,
                    onSelectCustomRange = onSelectCustomRange,
                    onSelectAllTime = onSelectAllTime
                )

                if (state.bankAccounts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = state.selectedBankId == null,
                                onClick = { onSelectBankFilter(null) },
                                label = { Text("All Banks", fontSize = 11.sp) },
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
                                    selectedContainerColor = IncomeGreen,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        // Quick Income vs Expense Hero Summary Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, IncomeGreen.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = IncomeGreen, modifier = Modifier.size(14.dp))
                            Text("Period Inflow", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = maskableAmount(totalIncome),
                            color = IncomeGreen,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, ExpenseRed.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(14.dp))
                            Text("Period Outflow", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = maskableAmount(totalExpense),
                            color = ExpenseRed,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // Financial Health & Savings Card
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(22.dp))
                    .padding(18.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Savings Efficiency (${state.dateFilter.label})", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            Text(
                                text = "$savingsRate% Saved",
                                color = if (savingsRate >= 20) IncomeGreen else Color(0xFFF59E0B),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (state.previousPeriodExpense > 0) {
                            val isLower = diffFromPrev <= 0
                            Box(
                                modifier = Modifier
                                    .background((if (isLower) IncomeGreen else ExpenseRed).copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        imageVector = if (isLower) Icons.AutoMirrored.Filled.TrendingDown else Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = if (isLower) IncomeGreen else ExpenseRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$diffPercent% ${if (isLower) "less" else "more"}",
                                        color = if (isLower) IncomeGreen else ExpenseRed,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LinearProgressIndicator(
                        progress = { (savingsRate / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = IncomeGreen,
                        trackColor = Color(0xFF334155)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val surplus = totalIncome - totalExpense
                        Text(
                            text = "Net Surplus: ${if (surplus < 0 && isBalanceRevealed) "-" else ""}${maskableAmount(abs(surplus))}",
                            color = if (surplus >= 0) Color.White else ExpenseRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Avg: ${maskableAmount(totalExpense / spanDays)} / day",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Category Breakdown Donut Chart (Tap legend to inspect slice!)
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(22.dp))
                    .padding(20.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Category Distribution",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap any category to highlight or toggle its transactions",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (state.categoryAnalytics.isNotEmpty()) {
                                Text(
                                    text = if (allExpanded) "Collapse" else "Expand All",
                                    color = PrimaryNeon,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable {
                                        expandedCategoryKeys = if (allExpanded) {
                                            emptySet()
                                        } else {
                                            state.categoryAnalytics.map { it.key }.toSet()
                                        }
                                    }
                                )
                            }
                            if (selectedCategoryKey != null) {
                                Text(
                                    text = "Reset",
                                    color = PrimaryNeon,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { selectedCategoryKey = null }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    AnimatedDonutChart(
                        slices = state.categoryBreakdown,
                        centerAmount = state.monthlyExpense,
                        currencySymbol = currencySymbol,
                        analyticsSlices = state.categoryAnalytics,
                        selectedCategoryKey = selectedCategoryKey
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    if (state.categoryAnalytics.isEmpty()) {
                        Text(
                            text = "No expenses logged for ${state.dateFilter.label}.",
                            color = Color(0xFF64748B),
                            fontSize = 13.sp
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.categoryAnalytics.forEach { cat ->
                                val percent = if (totalExpense > 0) ((cat.totalAmount / totalExpense) * 100).toInt() else 0
                                val isSelected = selectedCategoryKey == cat.key
                                val isExpanded = expandedCategoryKeys.contains(cat.key)
                                val catTransactions = transactionsByCategoryKey[cat.key].orEmpty()

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isSelected) Color(cat.colorHex).copy(alpha = 0.14f)
                                            else SurfaceDark.copy(alpha = 0.72f)
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) Color(cat.colorHex).copy(alpha = 0.6f) else BorderDark,
                                            RoundedCornerShape(14.dp)
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedCategoryKey = if (isSelected) null else cat.key
                                                expandedCategoryKeys = if (isExpanded) {
                                                    expandedCategoryKeys - cat.key
                                                } else {
                                                    expandedCategoryKeys + cat.key
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .background(Color(cat.colorHex), CircleShape)
                                            )
                                            Column {
                                                Text(
                                                    text = "${cat.emoji} ${cat.displayName}",
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSelected || isExpanded) FontWeight.Bold else FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${catTransactions.size} transaction${if (catTransactions.size == 1) "" else "s"}",
                                                    color = Color(0xFF94A3B8),
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "$percent%",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = maskableAmount(cat.totalAmount),
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = if (isExpanded) "Collapse" else "Expand",
                                                tint = Color(0xFF94A3B8),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    if (isExpanded && catTransactions.isNotEmpty()) {
                                        HorizontalDivider(color = BorderDark.copy(alpha = 0.7f), thickness = 0.5.dp)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            catTransactions.forEach { tx ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(SurfaceElevated)
                                                        .clickable { onEditTransaction(tx) }
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = tx.title,
                                                            color = Color.White,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = buildString {
                                                                append(txDateFormat.format(Date(tx.dateMillis)))
                                                                append(" • ")
                                                                append(tx.paymentMethod.displayName)
                                                                if (!tx.bankName.isNullOrBlank()) {
                                                                    append(" (${tx.bankName})")
                                                                }
                                                            },
                                                            color = Color(0xFF94A3B8),
                                                            fontSize = 10.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (tx.note.isNotBlank()) {
                                                            Text(
                                                                text = tx.note,
                                                                color = Color(0xFF64748B),
                                                                fontSize = 10.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "-${maskableAmount(tx.amount)}",
                                                        color = ExpenseRed,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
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
            }
        }

        // Payment Method Rail Share
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderDark, RoundedCornerShape(22.dp))
                    .padding(18.dp)
            ) {
                Column {
                    Text(
                        text = "Payment Method Share",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Credit Card vs UPI vs Debit vs Cash in ${state.dateFilter.label}",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    val totalMethodSpend = state.paymentBreakdown.sumOf { it.totalAmount }.let { if (it <= 0) 1.0 else it }

                    if (state.paymentBreakdown.isEmpty()) {
                        Text("No payment method activity in this period.", color = Color(0xFF64748B), fontSize = 13.sp)
                    } else {
                        state.paymentBreakdown.forEach { methodSpend ->
                            val percent = ((methodSpend.totalAmount / totalMethodSpend) * 100).toInt()
                            val methodColor = when (methodSpend.paymentMethod) {
                                PaymentMethod.CREDIT_CARD -> PrimaryNeon
                                PaymentMethod.UPI -> IncomeGreen
                                PaymentMethod.DEBIT_CARD -> Color(0xFF94A3B8)
                                PaymentMethod.CASH -> Color(0xFFF59E0B)
                                PaymentMethod.NET_BANKING -> Color(0xFF64748B)
                            }

                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${methodSpend.paymentMethod.icon} ${methodSpend.paymentMethod.displayName}",
                                        color = Color.White,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "$percent% • $currencySymbol${formatter.format(methodSpend.totalAmount.toLong())}",
                                        color = methodColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (percent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = methodColor,
                                    trackColor = Color(0xFF334155)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6-Month Income vs Expense Trend Bar Chart
        item {
            Spacer(modifier = Modifier.height(20.dp))
            SpendingBarChart(
                data = state.trendData,
                currencySymbol = currencySymbol,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}
