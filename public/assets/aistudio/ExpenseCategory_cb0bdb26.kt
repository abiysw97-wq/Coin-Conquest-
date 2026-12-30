package com.example.data.model

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

enum class ExpenseCategory(
    val label: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val accentHex: Long,
    val containerHexLight: Long,
    val containerHexDark: Long,
    val isIncome: Boolean = false
) {
    // Expense categories
    FOOD_AND_DRINK(
        label = "Food & Drink",
        labelRes = R.string.category_food_and_drink,
        icon = Icons.Outlined.Restaurant,
        accentHex = 0xFFD97706,
        containerHexLight = 0xFFFEF3C7,
        containerHexDark = 0xFF3E2B0A
    ),
    TRANSPORT(
        label = "Transport",
        labelRes = R.string.category_transport,
        icon = Icons.Outlined.DirectionsCar,
        accentHex = 0xFF2563EB,
        containerHexLight = 0xFFDBEAFE,
        containerHexDark = 0xFF14274A
    ),
    SHOPPING(
        label = "Shopping",
        labelRes = R.string.category_shopping,
        icon = Icons.Outlined.ShoppingBag,
        accentHex = 0xFF9333EA,
        containerHexLight = 0xFFF3E8FF,
        containerHexDark = 0xFF2F1747
    ),
    BILLS_AND_UTILITIES(
        label = "Bills & Utilities",
        labelRes = R.string.category_bills_and_utilities,
        icon = Icons.Outlined.ReceiptLong,
        accentHex = 0xFF0D9488,
        containerHexLight = 0xFFCCFBF1,
        containerHexDark = 0xFF0E3531
    ),
    TRANSFER(
        label = "Transfer",
        labelRes = R.string.category_transfer,
        icon = Icons.Outlined.SwapHoriz,
        accentHex = 0xFF4F46E5,
        containerHexLight = 0xFFE0E7FF,
        containerHexDark = 0xFF1E1E4A
    ),
    OTHER(
        label = "Other",
        labelRes = R.string.category_other,
        icon = Icons.Outlined.Category,
        accentHex = 0xFF64748B,
        containerHexLight = 0xFFF1F5F9,
        containerHexDark = 0xFF232C36
    ),

    // Income categories
    SALARY(
        label = "Salary",
        labelRes = R.string.category_income_salary,
        icon = Icons.Outlined.Payments,
        accentHex = 0xFF059669,
        containerHexLight = 0xFFD1FAE5,
        containerHexDark = 0xFF0A3828,
        isIncome = true
    ),
    BUSINESS_AND_FREELANCE(
        label = "Business / Freelance",
        labelRes = R.string.category_income_business,
        icon = Icons.Outlined.WorkOutline,
        accentHex = 0xFF047857,
        containerHexLight = 0xFFD5F5E8,
        containerHexDark = 0xFF0D3326,
        isIncome = true
    ),
    INCOMING_TRANSFER(
        label = "Incoming Transfer",
        labelRes = R.string.category_income_transfer,
        icon = Icons.Outlined.SouthWest,
        accentHex = 0xFF10B981,
        containerHexLight = 0xFFDCFCE7,
        containerHexDark = 0xFF0E3824,
        isIncome = true
    ),
    BONUS_AND_GIFT(
        label = "Bonus / Gift",
        labelRes = R.string.category_income_bonus,
        icon = Icons.Outlined.CardGiftcard,
        accentHex = 0xFF15803D,
        containerHexLight = 0xFFD9F99D,
        containerHexDark = 0xFF1D3A1A,
        isIncome = true
    ),
    OTHER_INCOME(
        label = "Other Income",
        labelRes = R.string.category_income_other,
        icon = Icons.Outlined.Savings,
        accentHex = 0xFF0F766E,
        containerHexLight = 0xFFCCFBF1,
        containerHexDark = 0xFF0D3330,
        isIncome = true
    );

    fun accentColor(): Color = Color(accentHex)
    fun containerColor(darkTheme: Boolean): Color =
        Color(if (darkTheme) containerHexDark else containerHexLight)

    companion object {
        val expenseEntries: List<ExpenseCategory>
            get() = entries.filter { !it.isIncome }

        val incomeEntries: List<ExpenseCategory>
            get() = entries.filter { it.isIncome }

        fun entriesForType(isIncome: Boolean): List<ExpenseCategory> =
            if (isIncome) incomeEntries else expenseEntries

        fun fromLabel(raw: String?, isIncome: Boolean? = null): ExpenseCategory {
            val normalized = raw.orEmpty().trim().lowercase()
            val exact = entries.firstOrNull { it.label.lowercase() == normalized }
            if (exact != null) {
                return if (isIncome == null || exact.isIncome == isIncome) exact else defaultForType(isIncome)
            }
            val inferred = when {
                "salary" in normalized || "gaji" in normalized || "payroll" in normalized -> SALARY
                "business" in normalized || "freelance" in normalized || "invoice" in normalized || "usaha" in normalized -> BUSINESS_AND_FREELANCE
                "incoming" in normalized || "transfer masuk" in normalized || "dana masuk" in normalized || "uang masuk" in normalized -> INCOMING_TRANSFER
                "bonus" in normalized || "gift" in normalized || "hadiah" in normalized || "thr" in normalized -> BONUS_AND_GIFT
                "other income" in normalized || "income" in normalized || "pendapatan" in normalized || "pemasukan" in normalized -> OTHER_INCOME
                "food" in normalized || "drink" in normalized || "cafe" in normalized || "coffee" in normalized -> FOOD_AND_DRINK
                "trans" in normalized || "ride" in normalized || "fuel" in normalized || "grab" in normalized || "gojek" in normalized -> TRANSPORT
                "shop" in normalized || "retail" in normalized || "grocer" in normalized -> SHOPPING
                "bill" in normalized || "util" in normalized || "electric" in normalized || "pln" in normalized || "internet" in normalized -> BILLS_AND_UTILITIES
                "transfer" in normalized || "send" in normalized || "bank" in normalized -> if (isIncome == true) INCOMING_TRANSFER else TRANSFER
                else -> defaultForType(isIncome == true)
            }
            return if (isIncome != null && inferred.isIncome != isIncome) {
                when {
                    isIncome && inferred == TRANSFER -> INCOMING_TRANSFER
                    !isIncome && inferred == INCOMING_TRANSFER -> TRANSFER
                    else -> defaultForType(isIncome)
                }
            } else {
                inferred
            }
        }

        fun defaultForType(isIncome: Boolean): ExpenseCategory =
            if (isIncome) INCOMING_TRANSFER else OTHER
    }
}
