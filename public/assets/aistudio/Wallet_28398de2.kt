package com.example.data.model

import androidx.compose.ui.graphics.Color
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallets")
data class Wallet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val pocketId: String,
    val name: String,
    val monthlyBudget: Double? = null,
    val colorHex: String = WalletColorPalette.DEFAULT_HEX
)

data class WalletSummary(
    val wallet: Wallet,
    val currency: String,
    val periodSpent: Double,
    val periodPercentage: Float,
    val monthlySpent: Double
) {
    val hasBudget: Boolean get() = (wallet.monthlyBudget ?: 0.0) > 0.0
    val budgetAmount: Double get() = wallet.monthlyBudget?.takeIf { it > 0.0 } ?: 0.0
    val budgetRatio: Float
        get() = if (hasBudget) (monthlySpent / budgetAmount).toFloat().coerceAtLeast(0f) else 0f
    val budgetStatus: BudgetHealthStatus
        get() = when {
            budgetRatio >= 1f -> BudgetHealthStatus.OVER_BUDGET
            budgetRatio >= 0.70f -> BudgetHealthStatus.WARNING
            else -> BudgetHealthStatus.HEALTHY
        }
}

object WalletColorPalette {
    const val DEFAULT_HEX = "#0F6A50"

    val swatches: List<Pair<String, String>> = listOf(
        "#0F6A50" to "Emerald",
        "#2B5EA7" to "Cobalt",
        "#1D6E73" to "Teal",
        "#C26B27" to "Amber",
        "#B94A3E" to "Coral",
        "#7A468E" to "Plum",
        "#9A7B16" to "Gold",
        "#4B5B63" to "Slate"
    )

    fun parseColor(hex: String?): Color {
        val cleaned = hex?.trim().orEmpty().ifBlank { DEFAULT_HEX }
        return try {
            Color(android.graphics.Color.parseColor(if (cleaned.startsWith("#")) cleaned else "#$cleaned"))
        } catch (_: IllegalArgumentException) {
            Color(0xFF0F6A50)
        }
    }
}
