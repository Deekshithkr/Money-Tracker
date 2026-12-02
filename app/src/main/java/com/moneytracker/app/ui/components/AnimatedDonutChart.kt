package com.moneytracker.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.data.CategorySpend
import com.moneytracker.app.model.Category
import com.moneytracker.app.ui.CategoryAnalyticsItem
import java.text.NumberFormat
import java.util.Locale

@Composable
fun AnimatedDonutChart(
    slices: List<CategorySpend>,
    modifier: Modifier = Modifier,
    chartSize: Dp = 200.dp,
    strokeWidth: Dp = 28.dp,
    centerTitle: String = "Total Spend",
    centerAmount: Double = 0.0,
    selectedCategory: Category? = null,
    currencySymbol: String = "₹",
    analyticsSlices: List<CategoryAnalyticsItem>? = null,
    selectedCategoryKey: String? = null
) {
    val resolvedSlices: List<CategoryAnalyticsItem> = remember(slices, analyticsSlices) {
        analyticsSlices ?: slices.map {
            CategoryAnalyticsItem(
                key = "ENUM:${it.category.name}",
                displayName = it.category.displayName,
                emoji = it.category.emoji,
                colorHex = it.category.colorHex,
                totalAmount = it.totalAmount,
                builtInCategory = it.category
            )
        }
    }
    val total = remember(resolvedSlices) {
        val sum = resolvedSlices.sumOf { it.totalAmount }
        if (sum <= 0.0) 1.0 else sum
    }

    val animationProgress = remember { Animatable(0f) }

    LaunchedEffect(resolvedSlices) {
        animationProgress.snapTo(0f)
        animationProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing)
        )
    }

    val activeKey = selectedCategoryKey ?: selectedCategory?.let { "ENUM:${it.name}" }
    val highlighted = resolvedSlices.find { it.key == activeKey }
    val displayTitle = highlighted?.displayName ?: centerTitle
    val displayAmount = highlighted?.totalAmount ?: centerAmount

    Box(
        modifier = modifier.size(chartSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(chartSize)) {
            val strokePx = strokeWidth.toPx()
            val canvasSize = size.minDimension - strokePx
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val arcSize = Size(canvasSize, canvasSize)

            // Background ring
            drawArc(
                color = Color(0xFF1E293B),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            var currentAngle = -90f
            resolvedSlices.forEach { slice ->
                val sweep = ((slice.totalAmount / total) * 360f * animationProgress.value).toFloat()
                if (sweep > 0.5f) {
                    val isDimmed = activeKey != null && slice.key != activeKey
                    val isFocused = activeKey != null && slice.key == activeKey
                    drawArc(
                        color = Color(slice.colorHex).copy(alpha = if (isDimmed) 0.3f else 1f),
                        startAngle = currentAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = if (isFocused) strokePx + 6.dp.toPx() else strokePx,
                            cap = StrokeCap.Round
                        )
                    )
                }
                currentAngle += sweep
            }
        }

        // Center Text
        val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = displayTitle,
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8),
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "$currencySymbol${formatter.format(displayAmount.toLong())}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
