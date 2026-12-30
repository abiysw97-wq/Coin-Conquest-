package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.BudgetHealthStatus
import com.example.ui.theme.JetBrainsMono
import com.example.util.CurrencyUtils
import kotlin.math.roundToInt

/**
 * Resolves the budget progress indicator color:
 * - <70%  -> Green (healthy)
 * - 70–99% -> Amber (warning)
 * - 100%+ -> Coral / Red (over budget)
 */
fun budgetStatusColor(
    status: BudgetHealthStatus,
    isDark: Boolean,
    onHeroSurface: Boolean = false
): Color = when (status) {
    BudgetHealthStatus.HEALTHY -> when {
        onHeroSurface -> Color(0xFF4ADE80)
        isDark -> Color(0xFF4ADE80)
        else -> Color(0xFF15803D)
    }
    BudgetHealthStatus.WARNING -> when {
        onHeroSurface -> Color(0xFFFBBF24)
        isDark -> Color(0xFFFBBF24)
        else -> Color(0xFFD97706)
    }
    BudgetHealthStatus.OVER_BUDGET -> when {
        onHeroSurface -> Color(0xFFF87171)
        isDark -> Color(0xFFF87171)
        else -> Color(0xFFDC4C41)
    }
}

@Composable
fun BudgetHealthBar(
    spent: Double,
    budget: Double,
    currency: String,
    status: BudgetHealthStatus,
    isDark: Boolean,
    onHeroSurface: Boolean,
    modifier: Modifier = Modifier,
    labelPrefix: String = "Monthly budget",
    barHeight: Dp = 7.dp,
    showStatusCaption: Boolean = onHeroSurface
) {
    val ratio = if (budget > 0.0) (spent / budget).toFloat().coerceAtLeast(0f) else 0f
    val animatedFill by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320),
        label = "budget_bar_fill"
    )
    val pct = (ratio * 100f).roundToInt()
    val barColor = budgetStatusColor(status, isDark = isDark, onHeroSurface = onHeroSurface)
    val trackColor = if (onHeroSurface) {
        Color.White.copy(alpha = 0.20f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val primaryTextColor = if (onHeroSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (onHeroSurface) {
        Color.White.copy(alpha = 0.80f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val remaining = budget - spent
    val statusCaption = if (remaining >= 0.0) {
        androidx.compose.ui.res.stringResource(
            com.example.R.string.label_budget_left,
            CurrencyUtils.formatAmount(remaining, currency)
        )
    } else {
        androidx.compose.ui.res.stringResource(
            com.example.R.string.label_budget_over,
            CurrencyUtils.formatAmount(-remaining, currency)
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val amountSummary = "${CurrencyUtils.formatAmount(spent, currency)} / ${CurrencyUtils.formatAmount(budget, currency)}"
            Text(
                text = if (labelPrefix.isBlank()) amountSummary else "$labelPrefix • $amountSummary",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = secondaryTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = barColor.copy(alpha = if (onHeroSurface) 0.22f else 0.14f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (onHeroSurface) Color.White else barColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(999.dp))
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFill)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor)
            )
        }

        if (showStatusCaption) {
            Text(
                text = statusCaption,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (status == BudgetHealthStatus.OVER_BUDGET) FontWeight.SemiBold else FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = when {
                    onHeroSurface && status == BudgetHealthStatus.OVER_BUDGET -> Color(0xFFFFD1CE)
                    onHeroSurface -> primaryTextColor.copy(alpha = 0.85f)
                    status == BudgetHealthStatus.OVER_BUDGET -> barColor
                    else -> secondaryTextColor
                }
            )
        }
    }
}
