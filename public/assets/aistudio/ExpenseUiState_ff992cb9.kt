package com.example.ui

import android.net.Uri
import androidx.annotation.StringRes
import com.example.R
import com.example.data.model.BudgetHealthStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.PocketSummary
import com.example.data.model.Wallet
import com.example.data.model.WalletColorPalette
import com.example.data.model.WalletSummary
import com.example.util.DateUtils

enum class TimeframeMode(val label: String, @StringRes val labelRes: Int) {
    DAILY("Daily", R.string.timeframe_daily),
    WEEKLY("Weekly", R.string.timeframe_weekly),
    MONTHLY("Monthly", R.string.timeframe_monthly)
}

data class CategoryBreakdownItem(
    val category: ExpenseCategory,
    val total: Double,
    val percentage: Float,
    val count: Int
)

data class CategoryBudgetStatus(
    val category: ExpenseCategory,
    val monthlySpent: Double,
    val monthlyBudget: Double,
    val currency: String
) {
    val ratio: Float
        get() = if (monthlyBudget > 0.0) (monthlySpent / monthlyBudget).toFloat().coerceAtLeast(0f) else 0f

    val healthStatus: BudgetHealthStatus
        get() = when {
            ratio >= 1.0f -> BudgetHealthStatus.OVER_BUDGET
            ratio >= 0.7f -> BudgetHealthStatus.WARNING
            else -> BudgetHealthStatus.HEALTHY
        }
}

data class CurrencyTotal(
    val currency: String,
    val total: Double
)

data class DailyExpenseGroup(
    val date: String,
    val primaryCurrency: String,
    val subtotalPrimary: Double,
    val otherCurrencyTotals: List<CurrencyTotal>,
    val incomePrimary: Double = 0.0,
    val otherIncomeCurrencyTotals: List<CurrencyTotal> = emptyList(),
    val expenses: List<Expense>
)

sealed interface ScanState {
    data object Idle : ScanState
    data class Scanning(val previewUri: Uri) : ScanState
    data class Error(
        val message: String,
        val previewUri: Uri? = null,
        val needsApiKey: Boolean = false
    ) : ScanState
}

data class BatchScanProgress(
    val currentIndex: Int,
    val totalCount: Int,
    val currentPreviewUri: Uri,
    val targetFolder: String
)

data class BatchReceiptDraft(
    val id: String,
    val previewUri: Uri,
    val merchant: String = "",
    val amountInput: String = "",
    val currency: String = "IDR",
    val date: String = DateUtils.todayIso(),
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val notes: String = "",
    val folder: String = Expense.DEFAULT_FOLDER,
    val walletId: Long? = null,
    val isIncome: Boolean = false,
    val detectedPaymentMethod: String = "",
    val scanError: String? = null,
    val merchantError: String? = null,
    val amountError: String? = null,
    val dateError: String? = null
)

data class BatchReviewState(
    val targetFolder: String,
    val items: List<BatchReceiptDraft>,
    val isSaving: Boolean = false
)

data class PocketDialogState(
    val editingPocketName: String? = null,
    val initialName: String = "",
    val initialIconId: String = "wallet",
    val initialColorId: String = "emerald",
    val initialCurrency: String = "IDR",
    val initialBudgetInput: String = "",
    val isDefaultPocket: Boolean = false
)

data class ManageWalletsState(
    val selectedPocketName: String
)

data class WalletDialogState(
    val editingWalletId: Long? = null,
    val pocketName: String,
    val initialName: String = "",
    val initialBudgetInput: String = "",
    val initialColorHex: String = WalletColorPalette.DEFAULT_HEX
)

data class ExpenseFormState(
    val editingId: Long = 0L,
    val merchant: String = "",
    val amountInput: String = "",
    val currency: String = "IDR",
    val date: String = DateUtils.todayIso(),
    val category: ExpenseCategory = ExpenseCategory.FOOD_AND_DRINK,
    val notes: String = "",
    val folder: String = Expense.DEFAULT_FOLDER,
    val walletId: Long? = null,
    val isIncome: Boolean = false,
    val detectedPaymentMethod: String = "",
    val previewUri: Uri? = null,
    val existingReceiptPath: String? = null,
    val isFromScan: Boolean = false,
    val merchantError: String? = null,
    val amountError: String? = null,
    val dateError: String? = null
)

data class HistoryImportRow(
    val date: String,
    val merchant: String,
    val amount: Double,
    val currency: String,
    val category: ExpenseCategory,
    val notes: String,
    val isIncome: Boolean,
    val walletName: String = "",
    val sourceFolder: String = ""
)

data class HistoryImportPreviewState(
    val fileName: String,
    val rows: List<HistoryImportRow>,
    val skippedRows: Int,
    val minDate: String,
    val maxDate: String,
    val primaryCurrency: String,
    val totalExpensePrimary: Double,
    val totalIncomePrimary: Double,
    val hasMixedCurrencies: Boolean,
    val selectedPocketName: String,
    val isImporting: Boolean = false
)

data class ReceiptPreviewDraft(
    val previewUri: Uri,
    val expense: Expense
)

data class ExpenseUiState(
    // Active Pocket filter on single-screen dashboard: null = "All Pockets", non-null = specific Pocket
    val activePocketName: String? = Expense.DEFAULT_FOLDER,
    val primaryPocketName: String = Expense.DEFAULT_FOLDER,
    val pockets: List<PocketSummary> = emptyList(),
    val activePocket: PocketSummary? = null,
    val availableFolders: List<String> = listOf(Expense.DEFAULT_FOLDER),
    val showPocketSwitcherSheet: Boolean = false,

    // Per-Pocket Wallets
    val allWallets: List<Wallet> = emptyList(),
    val walletsByPocket: Map<String, List<Wallet>> = emptyMap(),
    val walletMap: Map<Long, Wallet> = emptyMap(),
    val activePocketWallets: List<WalletSummary> = emptyList(),
    val selectedWalletId: Long? = null,
    val selectedWallet: WalletSummary? = null,

    // Overall totals across all Pockets (for "All Pockets" view & switcher sheet)
    val overallPrimaryCurrency: String = "IDR",
    val overallTotalPrimary: Double = 0.0,
    val overallOtherCurrencyTotals: List<CurrencyTotal> = emptyList(),
    val overallTransactionCount: Int = 0,

    // Active timeframe & filters
    val timeframeMode: TimeframeMode = TimeframeMode.DAILY,
    val monthlyStartDay: Int = 1,
    val selectedDate: String = DateUtils.todayIso(),
    val selectedMonth: String = DateUtils.currentMonthPrefix(),
    val periodLabel: String = DateUtils.formatFullDate(DateUtils.todayIso()),
    val searchQuery: String = "",
    val selectedCategory: ExpenseCategory? = null,
    val allExpenses: List<Expense> = emptyList(),
    val periodExpenses: List<Expense> = emptyList(),
    val scopedExpenseCount: Int = 0,
    val filteredExpenses: List<Expense> = emptyList(),
    val dailyGroups: List<DailyExpenseGroup> = emptyList(),
    val primaryCurrency: String = "IDR",
    val periodTotalPrimary: Double = 0.0,
    val otherCurrencyTotals: List<CurrencyTotal> = emptyList(),
    val periodIncomePrimary: Double = 0.0,
    val otherIncomeCurrencyTotals: List<CurrencyTotal> = emptyList(),
    val periodNetPrimary: Double = 0.0,
    val otherNetCurrencyTotals: List<CurrencyTotal> = emptyList(),
    val periodTransactionCount: Int = 0,
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val activeCategoryBudgetStatuses: Map<ExpenseCategory, CategoryBudgetStatus> = emptyMap(),

    // Capture, batch & dialogs
    val scanState: ScanState = ScanState.Idle,
    val pendingShareUris: List<Uri>? = null,
    val batchProgress: BatchScanProgress? = null,
    val batchReview: BatchReviewState? = null,
    val pocketDialog: PocketDialogState? = null,
    val pendingDeletePocket: PocketSummary? = null,
    val manageWalletsState: ManageWalletsState? = null,
    val walletDialog: WalletDialogState? = null,
    val pendingDeleteWallet: Wallet? = null,
    val formState: ExpenseFormState? = null,
    val viewingExpense: Expense? = null,
    val viewingPreviewReceipt: ReceiptPreviewDraft? = null,
    val pendingDelete: Expense? = null,
    val showWalletBreakdown: Boolean = true,
    val showCategoryBreakdown: Boolean = true,
    val showIncomeSummary: Boolean = true,
    val showRemainingOrNet: Boolean = false,
    val exchangeRates: Map<String, Double> = emptyMap(),
    val exchangeRatesUpdatedAtMs: Long = 0L,
    val isSelectionMode: Boolean = false,
    val selectedExpenseIds: Set<Long> = emptySet(),
    val showBulkEditDialog: Boolean = false,
    val pendingBulkDeleteExpenses: List<Expense> = emptyList(),
    val showApiKeyDialog: Boolean = false,
    val apiKeyPromptMessage: String? = null,
    val hasPendingScanForOnboarding: Boolean = false,
    val savedApiKey: String = "",
    val savedModelName: String = "gemini-3.5-flash-lite",
    val hasApiKey: Boolean = false,
    val preferOfflineMode: Boolean = false,
    val isGeminiAiActive: Boolean = false,
    val historyImportPreview: HistoryImportPreviewState? = null,
    val isLoaded: Boolean = false
)
