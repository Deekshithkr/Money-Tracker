package com.moneytracker.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.model.RecurringItemEntity
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceElevated
import com.moneytracker.app.ui.theme.WarningAmber
import com.moneytracker.app.util.RecurringPaymentState
import com.moneytracker.app.util.RecurringScheduleHelper
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LoanProgressCard(
    loan: RecurringItemEntity,
    onPayEmiClick: (RecurringItemEntity) -> Unit,
    modifier: Modifier = Modifier,
    currencySymbol: String = "₹",
    onEditClick: ((RecurringItemEntity) -> Unit)? = null,
    onDeleteClick: ((RecurringItemEntity) -> Unit)? = null
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val statusInfo = remember(loan) { RecurringScheduleHelper.getStatus(loan) }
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
        else -> Color(0xFF3B82F6)
    }

    val monthsLeft = loan.monthsLeftIncludingCurrent
    val progress = remember(loan.paidTenureMonths, loan.totalTenureMonths, loan.hasEndDuration) {
        if (loan.hasEndDuration && loan.totalTenureMonths > 0) {
            (loan.paidTenureMonths.toFloat() / loan.totalTenureMonths.toFloat()).coerceIn(0f, 1f)
        } else 0f
    }

    val totalPaidApprox = loan.paidTenureMonths * loan.amount
    val remainingApprox = if (loan.hasEndDuration && loan.totalTenureMonths > 0) {
        monthsLeft * loan.amount
    } else 0.0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBgColor)
            .border(1.5.dp, cardBorderColor, RoundedCornerShape(20.dp))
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
                        .background(badgeColor.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                ) {
                    Text("🏦", fontSize = 18.sp)
                }
                Column {
                    Text(
                        text = loan.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${statusInfo.detailText} • Due ${dateFormat.format(Date(loan.nextDueDateMillis))}",
                        color = if (isOverdue) Color(0xFFFCA5A5) else Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = if (isOverdue) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .background(badgeColor.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isOverdue) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                        } else if (isPaidThisMonth || isCompleted) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = IncomeGreen, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Text(
                            text = statusInfo.badgeText,
                            color = badgeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (onEditClick != null) {
                    IconButton(onClick = { onEditClick(loan) }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                if (onDeleteClick != null) {
                    IconButton(onClick = { onDeleteClick(loan) }, modifier = Modifier.size(28.dp)) {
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

        if (loan.hasEndDuration && loan.totalTenureMonths > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$monthsLeft months left (incl. current unpaid)",
                    color = if (isOverdue) Color(0xFFFCA5A5) else Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${loan.paidTenureMonths}/${loan.totalTenureMonths} Paid",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape),
                color = if (isOverdue) ExpenseRed else IncomeGreen,
                trackColor = Color(0xFF334155)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // EMI Stats Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Monthly EMI", color = Color(0xFF94A3B8), fontSize = 11.sp)
                Text(
                    text = "$currencySymbol${formatter.format(loan.amount.toLong())}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Paid So Far", color = Color(0xFF94A3B8), fontSize = 11.sp)
                Text(
                    text = "$currencySymbol${formatter.format(totalPaidApprox.toLong())}",
                    color = IncomeGreen,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text("Remaining", color = Color(0xFF94A3B8), fontSize = 11.sp)
                Text(
                    text = if (loan.hasEndDuration) "$currencySymbol${formatter.format(remainingApprox.toLong())}" else "Ongoing",
                    color = Color(0xFFF87171),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (!isCompleted) {
            Spacer(modifier = Modifier.height(12.dp))

            val buttonColor = when {
                isOverdue -> ExpenseRed
                isPaidThisMonth -> Color(0xFF065F46)
                else -> PrimaryNeon
            }
            val buttonLabel = when {
                isOverdue -> "Mark Overdue EMI Paid"
                isPaidThisMonth -> "✓ Paid This Month (Pay Next)"
                else -> "Mark Paid (${loan.defaultPaymentMethod.displayName})"
            }

            Button(
                onClick = { onPayEmiClick(loan) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = buttonLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
