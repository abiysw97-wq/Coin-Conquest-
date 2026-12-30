package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.CurrencyTotal
import java.util.Locale

enum class PocketIcon(
    val id: String,
    val label: String,
    val icon: ImageVector
) {
    WALLET("wallet", "Wallet", Icons.Outlined.AccountBalanceWallet),
    WORK("work", "Work", Icons.Outlined.WorkOutline),
    GROCERIES("groceries", "Groceries", Icons.Outlined.ShoppingBasket),
    TRAVEL("travel", "Travel", Icons.Outlined.Flight),
    BILLS("bills", "Bills", Icons.Outlined.ReceiptLong),
    DINING("dining", "Dining", Icons.Outlined.Restaurant),
    HOME("home", "Home", Icons.Outlined.Home),
    TRANSPORT("transport", "Transport", Icons.Outlined.DirectionsCar),
    HEALTH("health", "Health", Icons.Outlined.FavoriteBorder),
    STUDY("study", "Study", Icons.Outlined.School),
    GIFTS("gifts", "Gifts", Icons.Outlined.CardGiftcard),
    OTHER("other", "Other", Icons.Outlined.StarOutline);

    companion object {
        fun fromId(id: String?): PocketIcon =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: WALLET
    }
}

enum class PocketColor(
    val id: String,
    val label: String,
    val accent: Color,
    val accentDark: Color,
    val containerLight: Color,
    val containerDark: Color
) {
    EMERALD(
        id = "emerald",
        label = "Emerald",
        accent = Color(0xFF0F6A50),
        accentDark = Color(0xFF5AD4AC),
        containerLight = Color(0xFFD5EDE3),
        containerDark = Color(0xFF154C3B)
    ),
    AMBER(
        id = "amber",
        label = "Amber",
        accent = Color(0xFFC26B27),
        accentDark = Color(0xFFF2B066),
        containerLight = Color(0xFFFCECD9),
        containerDark = Color(0xFF472C12)
    ),
    TEAL(
        id = "teal",
        label = "Teal",
        accent = Color(0xFF1D6E73),
        accentDark = Color(0xFF7FD1D6),
        containerLight = Color(0xFFD8F0F1),
        containerDark = Color(0xFF143B3E)
    ),
    COBALT(
        id = "cobalt",
        label = "Cobalt",
        accent = Color(0xFF2B5EA7),
        accentDark = Color(0xFF8AB4F8),
        containerLight = Color(0xFFDCE8F9),
        containerDark = Color(0xFF172B47)
    ),
    PLUM(
        id = "plum",
        label = "Plum",
        accent = Color(0xFF7A468E),
        accentDark = Color(0xFFD3A2E5),
        containerLight = Color(0xFFEFE2F5),
        containerDark = Color(0xFF331D3D)
    ),
    CORAL(
        id = "coral",
        label = "Coral",
        accent = Color(0xFFB94A3E),
        accentDark = Color(0xFFF29C92),
        containerLight = Color(0xFFFBE4E1),
        containerDark = Color(0xFF461F1B)
    ),
    GOLD(
        id = "gold",
        label = "Gold",
        accent = Color(0xFF9A7B16),
        accentDark = Color(0xFFEBD06B),
        containerLight = Color(0xFFF9F0CE),
        containerDark = Color(0xFF3D3210)
    ),
    SLATE(
        id = "slate",
        label = "Slate",
        accent = Color(0xFF4B5B63),
        accentDark = Color(0xFFA9BAC2),
        containerLight = Color(0xFFE3E9EC),
        containerDark = Color(0xFF222B30)
    );

    fun containerColor(isDark: Boolean): Color = if (isDark) containerDark else containerLight
    fun iconTint(isDark: Boolean): Color = if (isDark) accentDark else accent

    companion object {
        fun fromId(id: String?): PocketColor =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: EMERALD
    }
}

enum class BudgetHealthStatus {
    HEALTHY,
    WARNING,
    OVER_BUDGET
}

data class PocketMeta(
    val name: String,
    val iconId: String = PocketIcon.WALLET.id,
    val colorId: String = PocketColor.EMERALD.id,
    val currency: String = "IDR",
    val monthlyBudget: Double = 0.0
)

data class PocketSummary(
    val name: String,
    val icon: PocketIcon,
    val color: PocketColor,
    val currency: String,
    val monthlyBudget: Double,
    val monthlySpent: Double,
    val primaryCurrency: String,
    val totalPrimary: Double,
    val otherCurrencyTotals: List<CurrencyTotal>,
    val transactionCount: Int,
    val isDefault: Boolean
) {
    val hasBudget: Boolean get() = monthlyBudget > 0.0
    val budgetRatio: Float
        get() = if (hasBudget) (monthlySpent / monthlyBudget).toFloat().coerceAtLeast(0f) else 0f
    val budgetProgress: Float get() = budgetRatio.coerceIn(0f, 1f)
    val budgetStatus: BudgetHealthStatus
        get() = when {
            budgetRatio >= 1f -> BudgetHealthStatus.OVER_BUDGET
            budgetRatio >= 0.70f -> BudgetHealthStatus.WARNING
            else -> BudgetHealthStatus.HEALTHY
        }
}

object PocketStyleDefaults {
    fun defaultStyleForName(name: String): Pair<PocketIcon, PocketColor> {
        val lower = name.trim().lowercase(Locale.US)
        return when {
            lower == Expense.DEFAULT_FOLDER.lowercase(Locale.US) ->
                PocketIcon.WALLET to PocketColor.EMERALD
            lower.contains("work") || lower.contains("client") || lower.contains("project") || lower.contains("office") ->
                PocketIcon.WORK to PocketColor.COBALT
            lower.contains("travel") || lower.contains("trip") || lower.contains("bali") || lower.contains("flight") || lower.contains("holiday") ->
                PocketIcon.TRAVEL to PocketColor.TEAL
            lower.contains("grocer") || lower.contains("market") || lower.contains("shop") ->
                PocketIcon.GROCERIES to PocketColor.AMBER
            lower.contains("bill") || lower.contains("util") || lower.contains("rent") ->
                PocketIcon.BILLS to PocketColor.CORAL
            lower.contains("food") || lower.contains("eat") || lower.contains("dining") || lower.contains("coffee") ->
                PocketIcon.DINING to PocketColor.AMBER
            lower.contains("home") || lower.contains("house") ->
                PocketIcon.HOME to PocketColor.GOLD
            lower.contains("car") || lower.contains("transport") || lower.contains("commute") ->
                PocketIcon.TRANSPORT to PocketColor.SLATE
            lower.contains("health") || lower.contains("med") ->
                PocketIcon.HEALTH to PocketColor.CORAL
            lower.contains("study") || lower.contains("school") || lower.contains("edu") ->
                PocketIcon.STUDY to PocketColor.PLUM
            lower.contains("gift") || lower.contains("party") ->
                PocketIcon.GIFTS to PocketColor.PLUM
            else -> {
                val color = PocketColor.entries[kotlin.math.abs(lower.hashCode()) % PocketColor.entries.size]
                PocketIcon.WALLET to color
            }
        }
    }
}
