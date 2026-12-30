package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.ApiKeyStore
import com.example.data.local.FolderStore
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.PocketSummary
import com.example.data.model.Wallet
import com.example.data.model.WalletSummary
import com.example.data.repository.ExchangeRateCache
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.MissingApiKeyException
import com.example.data.repository.OfflineReceiptParser
import com.example.data.repository.ReceiptParserRepository
import com.example.data.repository.WalletRepository
import android.provider.OpenableColumns
import com.example.util.CsvUtils
import com.example.util.CurrencyUtils
import com.example.util.DateUtils
import com.example.util.ExpenseSummaryCalculator
import com.example.util.HistoryImporter
import com.example.util.ImageStorageUtils
import com.example.util.PdfReportExporter
import com.example.util.WalletMatcher
import com.example.util.XlsxExporter
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

import kotlinx.coroutines.flow.flowOf

sealed interface UiMessage {
    data class Text(
        val message: String,
        val undoExpense: Expense? = null,
        val undoExpenses: List<Expense> = emptyList()
    ) : UiMessage
}

private data class LocalControls(
    val activePocketName: String? = Expense.DEFAULT_FOLDER,
    val selectedWalletId: Long? = null,
    val showPocketSwitcherSheet: Boolean = false,
    val timeframeMode: TimeframeMode = TimeframeMode.DAILY,
    val selectedDate: String = DateUtils.todayIso(),
    val selectedMonth: String = DateUtils.currentMonthPrefix(),
    val searchQuery: String = "",
    val selectedCategory: ExpenseCategory? = null,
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
    val showApiKeyDialog: Boolean = false,
    val apiKeyPromptMessage: String? = null,
    val hasPendingScanForOnboarding: Boolean = false,
    val historyImportPreview: HistoryImportPreviewState? = null,
    val isSelectionMode: Boolean = false,
    val selectedExpenseIds: Set<Long> = emptySet(),
    val showBulkEditDialog: Boolean = false,
    val pendingBulkDeleteExpenses: List<Expense> = emptyList()
)

private sealed interface PocketCreationTarget {
    data object Dashboard : PocketCreationTarget
    data object Form : PocketCreationTarget
    data object BatchHeader : PocketCreationTarget
    data class BatchItem(val itemId: String) : PocketCreationTarget
}

private sealed interface WalletCreationTarget {
    data object Default : WalletCreationTarget
    data object Form : WalletCreationTarget
    data class BatchItem(val itemId: String) : WalletCreationTarget
}

class ExpenseViewModel(
    private val expenseRepository: ExpenseRepository,
    private val walletRepository: WalletRepository,
    private val receiptParserRepository: ReceiptParserRepository,
    private val apiKeyStore: ApiKeyStore,
    private val folderStore: FolderStore,
    private val exchangeRateRepository: ExchangeRateRepository? = null
) : ViewModel() {

    companion object {
        const val MAX_BATCH_RECEIPTS = 10
        const val BATCH_REQUEST_DELAY_MS = 1_200L
    }

    private var pendingPocketCreationTarget: PocketCreationTarget = PocketCreationTarget.Dashboard
    private var pendingWalletCreationTarget: WalletCreationTarget = WalletCreationTarget.Default

    private val initialStartDay = folderStore.getMonthlyStartDay()
    private val initialPrimaryPocket = folderStore.getPrimaryPocketName()
    private val initialTimeframeMode = runCatching {
        TimeframeMode.valueOf(folderStore.getLastTimeframeMode())
    }.getOrDefault(TimeframeMode.DAILY)

    private val controls = MutableStateFlow(
        LocalControls(
            activePocketName = initialPrimaryPocket,
            timeframeMode = initialTimeframeMode,
            selectedMonth = DateUtils.cycleStartMonthForDate(DateUtils.todayIso(), initialStartDay),
            showApiKeyDialog = false
        )
    )

    init {
        exchangeRateRepository?.let { repo ->
            viewModelScope.launch {
                repo.refreshIfStale()
            }
        }
    }

    private var pendingImageForScan: Uri? = null
    private var pendingTargetPocketForApiKey: String? = null
    private var pendingBatchForApiKey: List<Uri>? = null
    private var batchScanJob: Job? = null

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    val uiState: StateFlow<ExpenseUiState> = combine(
        combine(expenseRepository.allExpenses, walletRepository.allWallets) { exp, wal -> exp to wal },
        controls,
        combine(
            apiKeyStore.apiKey,
            apiKeyStore.modelName,
            apiKeyStore.preferOfflineMode
        ) { key, model, preferOffline -> Triple(key, model, preferOffline) },
        combine(
            folderStore.customFolders,
            folderStore.pocketStyles,
            folderStore.monthlyStartDay,
            combine(
                folderStore.showWalletBreakdown,
                folderStore.showCategoryBreakdown,
                folderStore.showIncomeSummary,
                folderStore.showRemainingOrNet
            ) { showWallets, showCategories, showIncome, showRemainingNet ->
                listOf(showWallets, showCategories, showIncome, showRemainingNet)
            }
        ) { folders, styles, startDay, toggles ->
            Triple(folders, styles, startDay) to toggles
        },
        combine(
            folderStore.categoryBudgets,
            exchangeRateRepository?.cache ?: flowOf(ExchangeRateCache())
        ) { budgets, rateCache -> budgets to rateCache }
    ) { expensesAndWallets, ctrl, keyAndModel, pocketMetaAndToggles, budgetsAndRates ->
        val (allExpenses, allWallets) = expensesAndWallets
        val (apiKey, modelName, preferOfflineMode) = keyAndModel
        val (pocketMeta, toggles) = pocketMetaAndToggles
        val (customFolders, pocketStyles, startDay) = pocketMeta
        val showWalletBreakdown = toggles[0]
        val showCategoryBreakdown = toggles[1]
        val showIncomeSummary = toggles[2]
        val showRemainingOrNet = toggles[3]
        val (allCategoryBudgets, exchangeRateCache) = budgetsAndRates
        val walletMap = allWallets.associateBy { it.id }
        val walletsByPocket = allWallets.groupBy { it.pocketId.trim().lowercase() }

        val availableFolders = FolderStore.mergeFolders(
            savedCustom = customFolders,
            expenseFolders = allExpenses.map { it.folder }
        )
        val primaryPocketName = availableFolders.firstOrNull() ?: Expense.DEFAULT_FOLDER
        val (cycleStartIso, cycleEndIso) = DateUtils.monthCycleRange(ctrl.selectedMonth, startDay)

        val pockets = availableFolders.map { pocketName ->
            val pocketExpenses = allExpenses.filter {
                it.folder.trim().ifBlank { Expense.DEFAULT_FOLDER }
                    .equals(pocketName, ignoreCase = true)
            }
            val pocketOutflows = pocketExpenses.filter { !it.isIncome }
            val config = FolderStore.resolveConfig(pocketName, pocketStyles)
            val (pIcon, pColor) = FolderStore.resolveStyle(pocketName, pocketStyles)
            val preferredCurr = config.currency.uppercase().ifBlank { "IDR" }
            val (pCurr, pTotal, pOthers) = computeCurrencySummary(pocketOutflows, preferredCurr)
            val monthlySpent = pocketOutflows
                .filter {
                    it.date in cycleStartIso..cycleEndIso &&
                        it.currency.uppercase().ifBlank { "IDR" } == preferredCurr
                }
                .sumOf { it.amount }
            PocketSummary(
                name = pocketName,
                icon = pIcon,
                color = pColor,
                currency = preferredCurr,
                monthlyBudget = config.monthlyBudget,
                monthlySpent = monthlySpent,
                primaryCurrency = pCurr,
                totalPrimary = pTotal,
                otherCurrencyTotals = pOthers,
                transactionCount = pocketExpenses.size,
                isDefault = pocketName.equals(primaryPocketName, ignoreCase = true)
            )
        }

        val (overallCurrency, overallTotal, overallOthers) = computeCurrencySummary(allExpenses.filter { !it.isIncome })

        val activePocket = ctrl.activePocketName?.let { activeName ->
            pockets.firstOrNull { it.name.equals(activeName, ignoreCase = true) }
        }

        val pocketScoped = if (activePocket != null) {
            allExpenses.filter {
                it.folder.trim().ifBlank { Expense.DEFAULT_FOLDER }
                    .equals(activePocket.name, ignoreCase = true)
            }
        } else {
            // "All Pockets" view
            allExpenses
        }

        val periodExpensesAllWallets = when (ctrl.timeframeMode) {
            TimeframeMode.DAILY -> pocketScoped.filter { it.date == ctrl.selectedDate }
            TimeframeMode.WEEKLY -> {
                val (startIso, endIso) = DateUtils.weekRange(ctrl.selectedDate)
                pocketScoped.filter { it.date in startIso..endIso }
            }
            TimeframeMode.MONTHLY -> pocketScoped.filter { it.date in cycleStartIso..cycleEndIso }
        }

        // Compute per-Wallet spending shares (for active Pocket) and monthly cycle usage
        val activePocketRawWallets = if (activePocket != null) {
            walletsByPocket[activePocket.name.trim().lowercase()].orEmpty()
        } else {
            emptyList()
        }
        val activePocketCurrency = activePocket?.currency ?: "IDR"
        val walletPeriodTotalsPrimary = if (activePocket != null) {
            val primaryScoped = periodExpensesAllWallets.filter {
                !it.isIncome &&
                    it.currency.trim().uppercase().ifBlank { "IDR" } == activePocketCurrency
            }
            val totalForShare = primaryScoped.sumOf { it.amount }
            activePocketRawWallets.map { wallet ->
                val wPeriodSpent = primaryScoped
                    .filter { it.walletId == wallet.id }
                    .sumOf { it.amount }
                val wPeriodPct = if (totalForShare > 0.0) {
                    (wPeriodSpent / totalForShare).toFloat().coerceIn(0f, 1f)
                } else {
                    0f
                }
                val wMonthlySpent = pocketScoped
                    .filter {
                        !it.isIncome &&
                            it.walletId == wallet.id &&
                            it.date in cycleStartIso..cycleEndIso &&
                            it.currency.trim().uppercase().ifBlank { "IDR" } == activePocketCurrency
                    }
                    .sumOf { it.amount }
                WalletSummary(
                    wallet = wallet,
                    currency = activePocketCurrency,
                    periodSpent = wPeriodSpent,
                    periodPercentage = wPeriodPct,
                    monthlySpent = wMonthlySpent
                )
            }
        } else {
            emptyList()
        }

        val selectedWallet = ctrl.selectedWalletId?.let { targetId ->
            walletPeriodTotalsPrimary.firstOrNull { it.wallet.id == targetId }
        }

        // Filter period expenses by selected Wallet (automatically cascades to total, category breakdown, history & drill-down)
        val periodExpenses = if (selectedWallet != null) {
            periodExpensesAllWallets.filter { it.walletId == selectedWallet.wallet.id }
        } else {
            periodExpensesAllWallets
        }

        val periodLabel = when (ctrl.timeframeMode) {
            TimeframeMode.DAILY -> DateUtils.formatFullDate(ctrl.selectedDate)
            TimeframeMode.WEEKLY -> DateUtils.formatWeekTitle(ctrl.selectedDate)
            TimeframeMode.MONTHLY -> DateUtils.formatMonthCycleTitle(ctrl.selectedMonth, startDay)
        }

        val reportSummary = ExpenseSummaryCalculator.computeReportSummary(
            expenses = periodExpenses,
            preferredCurrency = activePocket?.currency
        )
        val primaryCurrency = reportSummary.primaryCurrency
        val periodTotalPrimary = reportSummary.currencyTotals
            .firstOrNull { it.currency == primaryCurrency }?.total ?: 0.0
        val otherCurrencyTotals = reportSummary.currencyTotals
            .filter { it.currency != primaryCurrency }
            .map { CurrencyTotal(it.currency, it.total) }
        val periodIncomePrimary = reportSummary.incomeTotals
            .firstOrNull { it.currency == primaryCurrency }?.total ?: 0.0
        val otherIncomeCurrencyTotals = reportSummary.incomeTotals
            .filter { it.currency != primaryCurrency }
            .map { CurrencyTotal(it.currency, it.total) }
        val periodNetPrimary = periodIncomePrimary - periodTotalPrimary
        val otherNetCurrencyTotals = reportSummary.netTotals
            .filter { it.currency != primaryCurrency }
            .map { CurrencyTotal(it.currency, it.total) }
        val breakdown = reportSummary.categoryRows.map { row ->
            CategoryBreakdownItem(
                category = row.category,
                total = row.total,
                percentage = row.percentage,
                count = row.count
            )
        }

        val scopeBudgetKey = FolderStore.categoryBudgetScopeKey(activePocket?.name)
        val scopeCategoryBudgets = allCategoryBudgets[scopeBudgetKey].orEmpty()
        val budgetCurrency = activePocket?.currency ?: primaryCurrency
        val categoryBudgetStatuses = if (scopeCategoryBudgets.isNotEmpty()) {
            val monthlyScopeExpenses = pocketScoped.filter {
                !it.isIncome &&
                    it.date in cycleStartIso..cycleEndIso &&
                    it.currency.trim().uppercase().ifBlank { "IDR" } == budgetCurrency
            }
            scopeCategoryBudgets.mapValues { (cat, limit) ->
                val spent = monthlyScopeExpenses
                    .filter { ExpenseCategory.fromLabel(it.category, isIncome = false) == cat }
                    .sumOf { it.amount }
                CategoryBudgetStatus(
                    category = cat,
                    monthlySpent = spent,
                    monthlyBudget = limit,
                    currency = budgetCurrency
                )
            }
        } else {
            emptyMap()
        }

        val query = ctrl.searchQuery.trim().lowercase()
        val filtered = periodExpenses.filter { expense ->
            val matchesCat = ctrl.selectedCategory == null ||
                ExpenseCategory.fromLabel(expense.category, isIncome = expense.isIncome) == ctrl.selectedCategory
            val walletNameMatch = expense.walletId?.let { walletMap[it]?.name?.lowercase() }.orEmpty()
            val matchesQuery = query.isEmpty() ||
                expense.merchant.lowercase().contains(query) ||
                expense.notes.lowercase().contains(query) ||
                expense.category.lowercase().contains(query) ||
                expense.folder.lowercase().contains(query) ||
                walletNameMatch.contains(query) ||
                expense.date.contains(query)
            matchesCat && matchesQuery
        }

        val dailyGroups = filtered
            .groupBy { it.date }
            .entries
            .sortedByDescending { it.key }
            .map { (date, items) ->
                val (groupCurr, groupPrimarySum, groupOthers) =
                    computeCurrencySummary(items.filter { !it.isIncome }, activePocket?.currency)
                val (_, groupIncomePrimary, groupIncomeOthers) =
                    computeCurrencySummary(items.filter { it.isIncome }, groupCurr)
                DailyExpenseGroup(
                    date = date,
                    primaryCurrency = groupCurr,
                    subtotalPrimary = groupPrimarySum,
                    otherCurrencyTotals = groupOthers,
                    incomePrimary = groupIncomePrimary,
                    otherIncomeCurrencyTotals = groupIncomeOthers,
                    expenses = items
                )
            }

        ExpenseUiState(
            activePocketName = activePocket?.name,
            pockets = pockets,
            activePocket = activePocket,
            availableFolders = availableFolders,
            primaryPocketName = primaryPocketName,
            showPocketSwitcherSheet = ctrl.showPocketSwitcherSheet,
            allWallets = allWallets,
            walletsByPocket = walletsByPocket,
            walletMap = walletMap,
            activePocketWallets = walletPeriodTotalsPrimary,
            selectedWalletId = selectedWallet?.wallet?.id,
            selectedWallet = selectedWallet,
            overallPrimaryCurrency = overallCurrency,
            overallTotalPrimary = overallTotal,
            overallOtherCurrencyTotals = overallOthers,
            overallTransactionCount = allExpenses.size,
            timeframeMode = ctrl.timeframeMode,
            selectedDate = ctrl.selectedDate,
            selectedMonth = ctrl.selectedMonth,
            monthlyStartDay = startDay,
            periodLabel = periodLabel,
            searchQuery = ctrl.searchQuery,
            selectedCategory = ctrl.selectedCategory,
            allExpenses = allExpenses,
            periodExpenses = periodExpenses,
            scopedExpenseCount = periodExpenses.size,
            filteredExpenses = filtered,
            dailyGroups = dailyGroups,
            primaryCurrency = primaryCurrency,
            periodTotalPrimary = periodTotalPrimary,
            otherCurrencyTotals = otherCurrencyTotals,
            periodIncomePrimary = periodIncomePrimary,
            otherIncomeCurrencyTotals = otherIncomeCurrencyTotals,
            periodNetPrimary = periodNetPrimary,
            otherNetCurrencyTotals = otherNetCurrencyTotals,
            periodTransactionCount = periodExpenses.size,
            categoryBreakdown = breakdown,
            activeCategoryBudgetStatuses = categoryBudgetStatuses,
            scanState = ctrl.scanState,
            pendingShareUris = ctrl.pendingShareUris,
            batchProgress = ctrl.batchProgress,
            batchReview = ctrl.batchReview,
            pocketDialog = ctrl.pocketDialog,
            pendingDeletePocket = ctrl.pendingDeletePocket,
            manageWalletsState = ctrl.manageWalletsState,
            walletDialog = ctrl.walletDialog,
            pendingDeleteWallet = ctrl.pendingDeleteWallet,
            formState = ctrl.formState,
            viewingExpense = ctrl.viewingExpense,
            viewingPreviewReceipt = ctrl.viewingPreviewReceipt,
            pendingDelete = ctrl.pendingDelete,
            showWalletBreakdown = showWalletBreakdown,
            showCategoryBreakdown = showCategoryBreakdown,
            showIncomeSummary = showIncomeSummary,
            showRemainingOrNet = showRemainingOrNet,
            exchangeRates = exchangeRateCache.ratesFromUsd,
            exchangeRatesUpdatedAtMs = exchangeRateCache.updatedAtMs,
            isSelectionMode = ctrl.isSelectionMode,
            selectedExpenseIds = ctrl.selectedExpenseIds,
            showBulkEditDialog = ctrl.showBulkEditDialog,
            pendingBulkDeleteExpenses = ctrl.pendingBulkDeleteExpenses,
            showApiKeyDialog = ctrl.showApiKeyDialog,
            apiKeyPromptMessage = ctrl.apiKeyPromptMessage,
            hasPendingScanForOnboarding = ctrl.hasPendingScanForOnboarding,
            savedApiKey = apiKey,
            savedModelName = modelName,
            hasApiKey = apiKey.isNotBlank(),
            preferOfflineMode = preferOfflineMode,
            isGeminiAiActive = apiKey.isNotBlank() && !preferOfflineMode,
            historyImportPreview = ctrl.historyImportPreview,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ExpenseUiState(
            activePocketName = initialPrimaryPocket,
            primaryPocketName = initialPrimaryPocket,
            timeframeMode = initialTimeframeMode,
            selectedMonth = DateUtils.cycleStartMonthForDate(DateUtils.todayIso(), initialStartDay),
            monthlyStartDay = initialStartDay,
            showWalletBreakdown = folderStore.getShowWalletBreakdown(),
            showCategoryBreakdown = folderStore.getShowCategoryBreakdown(),
            showIncomeSummary = folderStore.getShowIncomeSummary(),
            showRemainingOrNet = folderStore.getShowRemainingOrNet(),
            exchangeRates = exchangeRateRepository?.cache?.value?.ratesFromUsd.orEmpty(),
            exchangeRatesUpdatedAtMs = exchangeRateRepository?.cache?.value?.updatedAtMs ?: 0L,
            showApiKeyDialog = false,
            savedApiKey = apiKeyStore.getCurrentKey(),
            savedModelName = apiKeyStore.getCurrentModel(),
            hasApiKey = apiKeyStore.hasApiKey(),
            preferOfflineMode = apiKeyStore.isPreferOfflineMode(),
            isGeminiAiActive = apiKeyStore.isUsingGeminiAi()
        )
    )

    private fun computeCurrencySummary(
        items: List<Expense>,
        preferredCurrency: String? = null
    ): Triple<String, Double, List<CurrencyTotal>> {
        val currencyGroups = items
            .groupBy { it.currency.uppercase().ifBlank { "IDR" } }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val normalizedPreferred = preferredCurrency?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val primary = when {
            normalizedPreferred != null -> normalizedPreferred
            currencyGroups.containsKey("IDR") -> "IDR"
            currencyGroups.isNotEmpty() -> currencyGroups.maxByOrNull { it.value }?.key ?: "IDR"
            else -> "IDR"
        }
        val primaryTotal = currencyGroups[primary] ?: 0.0
        val others = currencyGroups
            .filterKeys { it != primary }
            .entries
            .sortedByDescending { it.value }
            .map { CurrencyTotal(it.key, it.value) }
        return Triple(primary, primaryTotal, others)
    }

    // --- Pocket Switcher Sheet Controls ---

    fun openPocketSwitcher() {
        controls.value = controls.value.copy(showPocketSwitcherSheet = true)
    }

    fun dismissPocketSwitcher() {
        controls.value = controls.value.copy(showPocketSwitcherSheet = false)
    }

    /** Selects a Pocket filter on the single-screen dashboard (`null` = "All Pockets"). */
    fun selectPocket(pocketName: String?) {
        controls.value = controls.value.copy(
            activePocketName = pocketName,
            selectedWalletId = null,
            showPocketSwitcherSheet = false,
            searchQuery = "",
            selectedCategory = null,
            scanState = ScanState.Idle,
            isSelectionMode = false,
            selectedExpenseIds = emptySet(),
            showBulkEditDialog = false
        )
    }

    /** Selects a Wallet filter within the active Pocket. Tapping again or passing `null` resets to "All Wallets". */
    fun selectWalletFilter(walletId: Long?) {
        val current = controls.value.selectedWalletId
        val next = if (walletId == null || current == walletId) null else walletId
        controls.value = controls.value.copy(
            selectedWalletId = next,
            isSelectionMode = false,
            selectedExpenseIds = emptySet(),
            showBulkEditDialog = false
        )
    }

    // --- Manage Wallets & Wallet CRUD ---

    fun openManageWallets(pocketName: String? = null) {
        val targetPocket = pocketName?.trim()?.takeIf { it.isNotBlank() }
            ?: controls.value.activePocketName
            ?: uiState.value.primaryPocketName.ifBlank { folderStore.getPrimaryPocketName() }
        controls.value = controls.value.copy(
            showPocketSwitcherSheet = false,
            manageWalletsState = ManageWalletsState(selectedPocketName = targetPocket)
        )
    }

    fun selectManageWalletsPocket(pocketName: String) {
        val current = controls.value.manageWalletsState ?: return
        controls.value = controls.value.copy(
            manageWalletsState = current.copy(selectedPocketName = pocketName)
        )
    }

    fun dismissManageWallets() {
        controls.value = controls.value.copy(manageWalletsState = null)
    }

    fun openCreateWalletDialog(pocketName: String) {
        pendingWalletCreationTarget = WalletCreationTarget.Default
        controls.value = controls.value.copy(
            walletDialog = WalletDialogState(
                editingWalletId = null,
                pocketName = pocketName,
                initialName = "",
                initialBudgetInput = "",
                initialColorHex = com.example.data.model.WalletColorPalette.DEFAULT_HEX
            )
        )
    }

    fun openCreateWalletForForm(pocketName: String) {
        pendingWalletCreationTarget = WalletCreationTarget.Form
        val safePocket = pocketName.trim().ifBlank { folderStore.getPrimaryPocketName() }
        controls.value = controls.value.copy(
            walletDialog = WalletDialogState(
                editingWalletId = null,
                pocketName = safePocket,
                initialName = "",
                initialBudgetInput = "",
                initialColorHex = com.example.data.model.WalletColorPalette.DEFAULT_HEX
            )
        )
    }

    fun openCreateWalletForBatchItem(itemId: String, pocketName: String) {
        pendingWalletCreationTarget = WalletCreationTarget.BatchItem(itemId)
        val safePocket = pocketName.trim().ifBlank { folderStore.getPrimaryPocketName() }
        controls.value = controls.value.copy(
            walletDialog = WalletDialogState(
                editingWalletId = null,
                pocketName = safePocket,
                initialName = "",
                initialBudgetInput = "",
                initialColorHex = com.example.data.model.WalletColorPalette.DEFAULT_HEX
            )
        )
    }

    fun openEditWalletDialog(wallet: Wallet) {
        pendingWalletCreationTarget = WalletCreationTarget.Default
        val pocketCurrency = uiState.value.pockets
            .firstOrNull { it.name.equals(wallet.pocketId, ignoreCase = true) }
            ?.currency ?: "IDR"
        val budgetStr = wallet.monthlyBudget?.takeIf { it > 0.0 }?.let {
            CurrencyUtils.formatInputAmount(it, pocketCurrency)
        }.orEmpty()
        controls.value = controls.value.copy(
            walletDialog = WalletDialogState(
                editingWalletId = wallet.id,
                pocketName = wallet.pocketId,
                initialName = wallet.name,
                initialBudgetInput = budgetStr,
                initialColorHex = wallet.colorHex
            )
        )
    }

    fun dismissWalletDialog() {
        pendingWalletCreationTarget = WalletCreationTarget.Default
        controls.value = controls.value.copy(walletDialog = null)
    }

    fun saveWallet(
        pocketName: String,
        rawName: String,
        monthlyBudget: Double?,
        colorHex: String,
        editingWalletId: Long?
    ) {
        val cleanedName = rawName.trim()
        if (cleanedName.isBlank()) return
        val safeBudget = monthlyBudget?.takeIf { it.isFinite() && it > 0.0 }
        val safePocket = pocketName.trim().ifBlank { folderStore.getPrimaryPocketName() }
        val target = pendingWalletCreationTarget
        pendingWalletCreationTarget = WalletCreationTarget.Default
        val entity = Wallet(
            id = editingWalletId ?: 0L,
            pocketId = safePocket,
            name = cleanedName,
            monthlyBudget = safeBudget,
            colorHex = colorHex.ifBlank { com.example.data.model.WalletColorPalette.DEFAULT_HEX }
        )
        viewModelScope.launch {
            val savedId = walletRepository.save(entity)
            val isNewWallet = editingWalletId == null || editingWalletId <= 0L
            val currentCtrl = controls.value
            val updatedForm = if (isNewWallet && target is WalletCreationTarget.Form) {
                currentCtrl.formState?.copy(folder = safePocket, walletId = savedId)
            } else {
                currentCtrl.formState
            }
            val updatedBatch = if (isNewWallet && target is WalletCreationTarget.BatchItem) {
                currentCtrl.batchReview?.let { batch ->
                    batch.copy(
                        items = batch.items.map { item ->
                            if (item.id == target.itemId) {
                                item.copy(folder = safePocket, walletId = savedId)
                            } else {
                                item
                            }
                        }
                    )
                }
            } else {
                currentCtrl.batchReview
            }
            controls.value = currentCtrl.copy(
                walletDialog = null,
                formState = updatedForm,
                batchReview = updatedBatch
            )
            _messages.tryEmit(
                UiMessage.Text(
                    if (editingWalletId != null && editingWalletId > 0L) {
                        "Updated wallet \"$cleanedName\""
                    } else {
                        "Added wallet \"$cleanedName\""
                    }
                )
            )
        }
    }

    fun requestDeleteWallet(wallet: Wallet) {
        controls.value = controls.value.copy(pendingDeleteWallet = wallet)
    }

    fun cancelDeleteWallet() {
        controls.value = controls.value.copy(pendingDeleteWallet = null)
    }

    fun confirmDeleteWallet() {
        val target = controls.value.pendingDeleteWallet ?: return
        controls.value = controls.value.copy(
            pendingDeleteWallet = null,
            selectedWalletId = if (controls.value.selectedWalletId == target.id) null else controls.value.selectedWalletId
        )
        viewModelScope.launch {
            expenseRepository.clearWalletId(target.id)
            walletRepository.deleteById(target.id)
            _messages.tryEmit(UiMessage.Text("Deleted wallet \"${target.name}\""))
        }
    }

    // --- Pocket CRUD ---

    fun openCreatePocketDialog() {
        pendingPocketCreationTarget = PocketCreationTarget.Dashboard
        controls.value = controls.value.copy(
            showPocketSwitcherSheet = false,
            pocketDialog = PocketDialogState(
                editingPocketName = null,
                initialName = "",
                initialIconId = "work",
                initialColorId = "cobalt",
                initialCurrency = "IDR",
                initialBudgetInput = "",
                isDefaultPocket = false
            )
        )
    }

    fun openCreatePocketForForm() {
        pendingPocketCreationTarget = PocketCreationTarget.Form
        controls.value = controls.value.copy(
            pocketDialog = PocketDialogState(
                editingPocketName = null,
                initialName = "",
                initialIconId = "work",
                initialColorId = "cobalt",
                initialCurrency = "IDR",
                initialBudgetInput = "",
                isDefaultPocket = false
            )
        )
    }

    fun openCreatePocketForBatchHeader() {
        pendingPocketCreationTarget = PocketCreationTarget.BatchHeader
        controls.value = controls.value.copy(
            pocketDialog = PocketDialogState(
                editingPocketName = null,
                initialName = "",
                initialIconId = "work",
                initialColorId = "cobalt",
                initialCurrency = "IDR",
                initialBudgetInput = "",
                isDefaultPocket = false
            )
        )
    }

    fun openCreatePocketForBatchItem(itemId: String) {
        pendingPocketCreationTarget = PocketCreationTarget.BatchItem(itemId)
        controls.value = controls.value.copy(
            pocketDialog = PocketDialogState(
                editingPocketName = null,
                initialName = "",
                initialIconId = "work",
                initialColorId = "cobalt",
                initialCurrency = "IDR",
                initialBudgetInput = "",
                isDefaultPocket = false
            )
        )
    }

    fun openEditPocketDialog(pocket: PocketSummary) {
        pendingPocketCreationTarget = PocketCreationTarget.Dashboard
        val budgetText = if (pocket.monthlyBudget > 0.0) {
            CurrencyUtils.formatInputAmount(pocket.monthlyBudget, pocket.currency)
        } else {
            ""
        }
        controls.value = controls.value.copy(
            showPocketSwitcherSheet = false,
            pocketDialog = PocketDialogState(
                editingPocketName = pocket.name,
                initialName = pocket.name,
                initialIconId = pocket.icon.id,
                initialColorId = pocket.color.id,
                initialCurrency = pocket.currency,
                initialBudgetInput = budgetText,
                isDefaultPocket = pocket.isDefault
            )
        )
    }

    fun dismissPocketDialog() {
        pendingPocketCreationTarget = PocketCreationTarget.Dashboard
        controls.value = controls.value.copy(pocketDialog = null)
    }

    fun savePocket(
        rawName: String,
        iconId: String,
        colorId: String,
        currency: String,
        monthlyBudget: Double,
        editingOriginalName: String?
    ): String? {
        if (editingOriginalName == null) {
            val savedName = folderStore.addOrUpdatePocket(
                rawName = rawName,
                iconId = iconId,
                colorId = colorId,
                currency = currency,
                monthlyBudget = monthlyBudget
            )
            if (savedName == null) {
                _messages.tryEmit(UiMessage.Text("Enter a valid pocket name (not \"All\")"))
                return null
            }
            val target = pendingPocketCreationTarget
            pendingPocketCreationTarget = PocketCreationTarget.Dashboard
            controls.value = controls.value.copy(
                pocketDialog = null,
                activePocketName = if (target is PocketCreationTarget.Dashboard) {
                    savedName
                } else {
                    controls.value.activePocketName
                }
            )
            when (target) {
                PocketCreationTarget.Dashboard -> Unit
                PocketCreationTarget.Form -> updateForm { it.copy(folder = savedName, walletId = null) }
                PocketCreationTarget.BatchHeader -> updateBatchTargetFolder(savedName)
                is PocketCreationTarget.BatchItem -> updateBatchItem(target.itemId) {
                    it.copy(folder = savedName, walletId = null)
                }
            }
            _messages.tryEmit(UiMessage.Text("Created pocket \"$savedName\""))
            return savedName
        }

        val renamed = folderStore.renamePocket(
            oldName = editingOriginalName,
            rawNewName = rawName,
            iconId = iconId,
            colorId = colorId,
            currency = currency,
            monthlyBudget = monthlyBudget
        )
        if (renamed == null) {
            _messages.tryEmit(UiMessage.Text("That pocket name is reserved or already exists"))
            return null
        }

        viewModelScope.launch {
            if (!renamed.equals(editingOriginalName, ignoreCase = true)) {
                expenseRepository.renameFolder(editingOriginalName, renamed)
                walletRepository.renamePocket(editingOriginalName, renamed)
            }
            val currentActive = controls.value.activePocketName
            val currentManage = controls.value.manageWalletsState
            controls.value = controls.value.copy(
                pocketDialog = null,
                activePocketName = if (currentActive != null && currentActive.equals(editingOriginalName, ignoreCase = true)) {
                    renamed
                } else {
                    currentActive
                },
                manageWalletsState = if (currentManage != null && currentManage.selectedPocketName.equals(editingOriginalName, ignoreCase = true)) {
                    currentManage.copy(selectedPocketName = renamed)
                } else {
                    currentManage
                }
            )
            _messages.tryEmit(UiMessage.Text("Updated pocket \"$renamed\""))
        }
        return renamed
    }

    fun createQuickPocket(rawName: String): String? {
        val (defaultIcon, defaultColor) = com.example.data.model.PocketStyleDefaults.defaultStyleForName(rawName)
        val saved = folderStore.addOrUpdatePocket(
            rawName = rawName,
            iconId = defaultIcon.id,
            colorId = defaultColor.id,
            currency = "IDR",
            monthlyBudget = 0.0
        )
        if (saved == null) {
            _messages.tryEmit(UiMessage.Text("Enter a valid pocket name"))
        }
        return saved
    }

    fun requestDeletePocket(pocket: PocketSummary) {
        if (uiState.value.pockets.size <= 1) {
            _messages.tryEmit(UiMessage.Text("At least one Pocket must remain. You can rename or edit it instead."))
            return
        }
        controls.value = controls.value.copy(
            showPocketSwitcherSheet = false,
            pendingDeletePocket = pocket
        )
    }

    fun cancelDeletePocket() {
        controls.value = controls.value.copy(pendingDeletePocket = null)
    }

    fun confirmDeletePocket(moveExpensesToFallback: Boolean) {
        val target = controls.value.pendingDeletePocket ?: return
        val remaining = uiState.value.availableFolders.filterNot {
            it.equals(target.name, ignoreCase = true)
        }
        if (remaining.isEmpty()) {
            controls.value = controls.value.copy(pendingDeletePocket = null)
            _messages.tryEmit(UiMessage.Text("At least one Pocket must remain."))
            return
        }
        val moveTargetName = remaining.first()
        controls.value = controls.value.copy(pendingDeletePocket = null)
        viewModelScope.launch {
            if (moveExpensesToFallback) {
                expenseRepository.clearWalletIdForFolder(target.name)
                expenseRepository.renameFolder(target.name, moveTargetName)
            } else {
                val paths = expenseRepository.getReceiptPathsForFolder(target.name)
                expenseRepository.deleteByFolder(target.name)
                withContext(Dispatchers.IO) {
                    paths.forEach { ImageStorageUtils.deleteSavedReceiptFile(it) }
                }
            }
            walletRepository.deleteByPocket(target.name)
            folderStore.removePocket(target.name)
            val wasActive = controls.value.activePocketName.equals(target.name, ignoreCase = true)
            controls.value = controls.value.copy(
                activePocketName = if (wasActive) moveTargetName else controls.value.activePocketName,
                selectedWalletId = if (wasActive) null else controls.value.selectedWalletId
            )
            val msg = if (moveExpensesToFallback) {
                "Deleted \"${target.name}\" (expenses moved to $moveTargetName)"
            } else {
                "Deleted \"${target.name}\" and its expenses"
            }
            _messages.tryEmit(UiMessage.Text(msg))
        }
    }

    // --- Timeframe & Filters ---

    fun setMonthlyStartDay(day: Int) {
        val safeDay = day.coerceIn(1, 31)
        folderStore.setMonthlyStartDay(safeDay)
        val current = controls.value
        controls.value = current.copy(
            selectedMonth = DateUtils.cycleStartMonthForDate(current.selectedDate, safeDay)
        )
    }

    fun selectTimeframeMode(mode: TimeframeMode) {
        folderStore.setLastTimeframeMode(mode.name)
        val current = controls.value
        val startDay = folderStore.getMonthlyStartDay()
        controls.value = current.copy(
            timeframeMode = mode,
            selectedMonth = DateUtils.cycleStartMonthForDate(current.selectedDate, startDay),
            isSelectionMode = false,
            selectedExpenseIds = emptySet(),
            showBulkEditDialog = false
        )
    }

    fun shiftPeriod(delta: Int) {
        val current = controls.value
        val startDay = folderStore.getMonthlyStartDay()
        when (current.timeframeMode) {
            TimeframeMode.DAILY -> {
                val next = DateUtils.shiftDays(current.selectedDate, delta)
                controls.value = current.copy(
                    selectedDate = next,
                    selectedMonth = DateUtils.cycleStartMonthForDate(next, startDay),
                    isSelectionMode = false,
                    selectedExpenseIds = emptySet(),
                    showBulkEditDialog = false
                )
            }
            TimeframeMode.WEEKLY -> {
                val next = DateUtils.shiftDays(current.selectedDate, delta * 7)
                controls.value = current.copy(
                    selectedDate = next,
                    selectedMonth = DateUtils.cycleStartMonthForDate(next, startDay),
                    isSelectionMode = false,
                    selectedExpenseIds = emptySet(),
                    showBulkEditDialog = false
                )
            }
            TimeframeMode.MONTHLY -> {
                val nextMonth = DateUtils.shiftMonth(current.selectedMonth, delta)
                val (cycleStart, cycleEnd) = DateUtils.monthCycleRange(nextMonth, startDay)
                val today = DateUtils.todayIso()
                val nextDate = if (today in cycleStart..cycleEnd) today else cycleStart
                controls.value = current.copy(
                    selectedMonth = nextMonth,
                    selectedDate = nextDate,
                    isSelectionMode = false,
                    selectedExpenseIds = emptySet(),
                    showBulkEditDialog = false
                )
            }
        }
    }

    fun jumpToDate(isoDate: String) {
        val safe = DateUtils.sanitizeIsoDateOrToday(isoDate)
        val startDay = folderStore.getMonthlyStartDay()
        controls.value = controls.value.copy(
            selectedDate = safe,
            selectedMonth = DateUtils.cycleStartMonthForDate(safe, startDay),
            isSelectionMode = false,
            selectedExpenseIds = emptySet(),
            showBulkEditDialog = false
        )
    }

    fun onSearchQueryChange(query: String) {
        controls.value = controls.value.copy(searchQuery = query)
    }

    fun onSelectCategory(category: ExpenseCategory?) {
        val next = if (controls.value.selectedCategory == category) null else category
        controls.value = controls.value.copy(selectedCategory = next)
    }

    fun clearFilters() {
        controls.value = controls.value.copy(searchQuery = "", selectedCategory = null)
    }

    // --- Single Expense Form & Viewer ---

    fun openManualEntry() {
        val current = controls.value
        val startDay = folderStore.getMonthlyStartDay()
        val primaryPocket = uiState.value.primaryPocketName.ifBlank { folderStore.getPrimaryPocketName() }
        val defaultFolder = current.activePocketName ?: primaryPocket
        val activePocketCurrency = uiState.value.activePocket?.currency
            ?: uiState.value.pockets.firstOrNull { it.name.equals(defaultFolder, ignoreCase = true) }?.currency
            ?: uiState.value.pockets.firstOrNull()?.currency
            ?: "IDR"
        val defaultDate = when (current.timeframeMode) {
            TimeframeMode.DAILY, TimeframeMode.WEEKLY -> current.selectedDate
            TimeframeMode.MONTHLY -> {
                val (cycleStart, cycleEnd) = DateUtils.monthCycleRange(current.selectedMonth, startDay)
                val today = DateUtils.todayIso()
                if (today in cycleStart..cycleEnd) today else cycleStart
            }
        }
        controls.value = current.copy(
            formState = ExpenseFormState(
                date = defaultDate,
                currency = activePocketCurrency,
                category = ExpenseCategory.FOOD_AND_DRINK,
                folder = defaultFolder,
                walletId = if (current.activePocketName != null &&
                    current.activePocketName.equals(defaultFolder, ignoreCase = true)
                ) {
                    current.selectedWalletId
                } else {
                    null
                }
            )
        )
    }

    fun openReceiptViewer(expense: Expense) {
        controls.value = controls.value.copy(viewingExpense = expense)
    }

    fun dismissReceiptViewer() {
        controls.value = controls.value.copy(viewingExpense = null)
    }

    fun openDraftReceiptViewer(
        previewUri: Uri,
        merchant: String,
        amountInput: String,
        currency: String,
        date: String,
        category: ExpenseCategory,
        notes: String,
        folder: String,
        walletId: Long?,
        isIncome: Boolean
    ) {
        val parsedAmount = CurrencyUtils.parseAmount(amountInput) ?: 0.0
        controls.value = controls.value.copy(
            viewingPreviewReceipt = ReceiptPreviewDraft(
                previewUri = previewUri,
                expense = Expense(
                    id = 0L,
                    merchant = merchant.trim().ifBlank { "Receipt" },
                    amount = parsedAmount,
                    currency = currency.trim().uppercase().ifBlank { "IDR" },
                    date = DateUtils.sanitizeIsoDateOrToday(date),
                    category = category.label,
                    notes = notes.trim(),
                    folder = folder.trim().ifBlank { Expense.DEFAULT_FOLDER },
                    walletId = walletId,
                    isIncome = isIncome
                )
            )
        )
    }

    fun dismissDraftReceiptViewer() {
        controls.value = controls.value.copy(viewingPreviewReceipt = null)
    }

    fun openEditExpense(expense: Expense) {
        val savedUri = expense.receiptImagePath
            ?.takeIf { ImageStorageUtils.hasReadableFile(it) }
            ?.let { Uri.fromFile(File(it)) }
        controls.value = controls.value.copy(
            viewingExpense = null,
            formState = ExpenseFormState(
                editingId = expense.id,
                merchant = expense.merchant,
                amountInput = CurrencyUtils.formatInputAmount(expense.amount, expense.currency),
                currency = expense.currency.ifBlank { "IDR" },
                date = expense.date,
                category = ExpenseCategory.fromLabel(expense.category, isIncome = expense.isIncome),
                notes = expense.notes,
                folder = expense.folder.ifBlank { Expense.DEFAULT_FOLDER },
                walletId = expense.walletId,
                isIncome = expense.isIncome,
                previewUri = savedUri,
                existingReceiptPath = expense.receiptImagePath,
                isFromScan = false
            )
        )
    }

    fun dismissForm() {
        controls.value = controls.value.copy(
            formState = null,
            viewingPreviewReceipt = null
        )
    }

    fun updateForm(transform: (ExpenseFormState) -> ExpenseFormState) {
        val current = controls.value.formState ?: return
        val next = transform(current)
        val adjusted = if (!next.folder.equals(current.folder, ignoreCase = true)) {
            val walletsInNewPocket = uiState.value.walletsByPocket[next.folder.trim().lowercase()].orEmpty()
            val keepExisting = next.walletId?.takeIf { id -> walletsInNewPocket.any { it.id == id } }
            val matched = keepExisting ?: WalletMatcher.matchWalletId(
                walletsInPocket = walletsInNewPocket,
                paymentMethod = next.detectedPaymentMethod,
                notes = next.notes
            )
            next.copy(walletId = matched)
        } else {
            next
        }
        controls.value = controls.value.copy(formState = adjusted)
    }

    fun saveForm(context: Context) {
        val form = controls.value.formState ?: return
        val merchant = form.merchant.trim()
        val amount = CurrencyUtils.parseAmount(form.amountInput)
        val date = form.date.trim()
        val folder = form.folder.trim().ifBlank { Expense.DEFAULT_FOLDER }

        val merchantErr = if (merchant.isBlank()) "Enter a merchant or recipient name" else null
        val amountErr = if (amount == null || amount <= 0.0) "Enter a valid amount (e.g. 50000 or Rp 50.000)" else null
        val dateErr = if (!DateUtils.isValidIsoDate(date)) "Use YYYY-MM-DD format" else null

        if (merchantErr != null || amountErr != null || dateErr != null) {
            controls.value = controls.value.copy(
                formState = form.copy(
                    merchantError = merchantErr,
                    amountError = amountErr,
                    dateError = dateErr
                )
            )
            return
        }

        val wasEdit = form.editingId > 0L
        viewModelScope.launch {
            val savedReceiptPath = if (form.isFromScan && form.previewUri != null) {
                ImageStorageUtils.saveCompressedReceiptToInternalStorage(context, form.previewUri)
                    ?: form.existingReceiptPath
            } else {
                form.existingReceiptPath
            }

            folderStore.addFolder(folder)
            val walletsInPocket = walletRepository.getAllSnapshot()
                .filter { it.pocketId.equals(folder, ignoreCase = true) }
            val validWalletId = form.walletId?.takeIf { id -> walletsInPocket.any { it.id == id } }

            val expense = Expense(
                id = form.editingId,
                merchant = merchant,
                amount = amount ?: 0.0,
                currency = form.currency.uppercase().ifBlank { "IDR" },
                date = date,
                category = form.category.label,
                notes = form.notes.trim(),
                receiptImagePath = savedReceiptPath,
                folder = folder,
                walletId = validWalletId,
                isIncome = form.isIncome
            )

            expenseRepository.save(expense)
            val nextActive = if (controls.value.activePocketName == null && wasEdit) {
                null
            } else {
                folder
            }
            val resetWallet = nextActive == null || !nextActive.equals(controls.value.activePocketName, ignoreCase = true)
            controls.value = controls.value.copy(
                formState = null,
                viewingPreviewReceipt = null,
                scanState = ScanState.Idle,
                activePocketName = nextActive,
                selectedWalletId = if (resetWallet) null else controls.value.selectedWalletId,
                selectedDate = expense.date,
                selectedMonth = DateUtils.cycleStartMonthForDate(expense.date, folderStore.getMonthlyStartDay())
            )
            _messages.tryEmit(UiMessage.Text(if (wasEdit) "Expense updated" else "Saved to $folder"))
        }
    }

    fun requestDelete(expense: Expense) {
        controls.value = controls.value.copy(pendingDelete = expense)
    }

    fun cancelDelete() {
        controls.value = controls.value.copy(pendingDelete = null)
    }

    fun confirmDelete() {
        val target = controls.value.pendingDelete ?: return
        controls.value = controls.value.copy(
            pendingDelete = null,
            viewingExpense = if (controls.value.viewingExpense?.id == target.id) null else controls.value.viewingExpense
        )
        viewModelScope.launch {
            expenseRepository.deleteById(target.id)
            withContext(Dispatchers.IO) {
                ImageStorageUtils.deleteSavedReceiptFile(target.receiptImagePath)
            }
            _messages.tryEmit(UiMessage.Text("Deleted ${target.merchant}", undoExpense = target))
        }
    }

    fun undoDelete(expense: Expense) {
        viewModelScope.launch {
            expenseRepository.save(expense.copy(id = 0L, receiptImagePath = null))
        }
    }

    fun setShowWalletBreakdown(show: Boolean) {
        folderStore.setShowWalletBreakdown(show)
    }

    fun setShowCategoryBreakdown(show: Boolean) {
        folderStore.setShowCategoryBreakdown(show)
    }

    fun setShowIncomeSummary(show: Boolean) {
        folderStore.setShowIncomeSummary(show)
    }

    fun setShowRemainingOrNet(show: Boolean) {
        folderStore.setShowRemainingOrNet(show)
    }

    fun toggleHeadlineMode() {
        folderStore.setShowRemainingOrNet(!folderStore.getShowRemainingOrNet())
    }

    fun setCategoryBudget(pocketName: String?, category: ExpenseCategory, monthlyBudget: Double?) {
        folderStore.setCategoryBudget(pocketName, category, monthlyBudget)
    }

    // --- Multi-Select Bulk Editor ---

    fun enterSelectionMode(initialExpenseId: Long? = null) {
        val nextIds = if (initialExpenseId != null) {
            controls.value.selectedExpenseIds + initialExpenseId
        } else {
            controls.value.selectedExpenseIds
        }
        controls.value = controls.value.copy(
            isSelectionMode = true,
            selectedExpenseIds = nextIds
        )
    }

    fun toggleExpenseSelection(expenseId: Long) {
        val current = controls.value.selectedExpenseIds
        val next = if (current.contains(expenseId)) current - expenseId else current + expenseId
        controls.value = controls.value.copy(
            isSelectionMode = true,
            selectedExpenseIds = next
        )
    }

    fun toggleSelectAllVisible() {
        val visibleIds = uiState.value.filteredExpenses.map { it.id }.toSet()
        if (visibleIds.isEmpty()) return
        val current = controls.value.selectedExpenseIds
        val allSelected = visibleIds.all { current.contains(it) }
        controls.value = controls.value.copy(
            isSelectionMode = true,
            selectedExpenseIds = if (allSelected) current - visibleIds else current + visibleIds
        )
    }

    fun clearSelection() {
        controls.value = controls.value.copy(
            isSelectionMode = false,
            selectedExpenseIds = emptySet(),
            showBulkEditDialog = false,
            pendingBulkDeleteExpenses = emptyList()
        )
    }

    fun openBulkEditDialog() {
        if (controls.value.selectedExpenseIds.isEmpty()) return
        controls.value = controls.value.copy(showBulkEditDialog = true)
    }

    fun dismissBulkEditDialog() {
        controls.value = controls.value.copy(showBulkEditDialog = false)
    }

    fun applyBulkEdit(
        context: Context,
        newFolder: String?,
        updateWallet: Boolean,
        newWalletId: Long?,
        newCategory: ExpenseCategory?
    ) {
        val selectedIds = controls.value.selectedExpenseIds
        if (selectedIds.isEmpty()) {
            clearSelection()
            return
        }
        val nothingChanged = newFolder == null && !updateWallet && newCategory == null
        if (nothingChanged) {
            controls.value = controls.value.copy(showBulkEditDialog = false)
            return
        }
        val snapshot = uiState.value.allExpenses.filter { selectedIds.contains(it.id) }
        val walletMap = uiState.value.walletMap
        val updated = snapshot.map { item ->
            val targetFolder = newFolder ?: item.folder
            val targetWalletId = when {
                updateWallet -> {
                    val chosen = newWalletId?.let { walletMap[it] }
                    if (chosen != null && chosen.pocketId.equals(targetFolder, ignoreCase = true)) {
                        chosen.id
                    } else if (newWalletId == null) {
                        null
                    } else {
                        null
                    }
                }
                newFolder != null && !newFolder.equals(item.folder, ignoreCase = true) -> null
                else -> item.walletId
            }
            val targetCategory = newCategory?.label ?: item.category
            item.copy(
                folder = targetFolder,
                walletId = targetWalletId,
                category = targetCategory
            )
        }
        clearSelection()
        viewModelScope.launch {
            expenseRepository.updateAll(updated)
            _messages.tryEmit(
                UiMessage.Text(context.getString(R.string.msg_bulk_updated, updated.size))
            )
        }
    }

    fun requestBulkDelete() {
        val selectedIds = controls.value.selectedExpenseIds
        if (selectedIds.isEmpty()) return
        val targets = uiState.value.allExpenses.filter { selectedIds.contains(it.id) }
        if (targets.isEmpty()) return
        controls.value = controls.value.copy(pendingBulkDeleteExpenses = targets)
    }

    fun cancelBulkDelete() {
        controls.value = controls.value.copy(pendingBulkDeleteExpenses = emptyList())
    }

    fun confirmBulkDelete(context: Context) {
        val targets = controls.value.pendingBulkDeleteExpenses
        if (targets.isEmpty()) return
        val ids = targets.map { it.id }
        val currentViewingId = controls.value.viewingExpense?.id
        controls.value = controls.value.copy(
            isSelectionMode = false,
            selectedExpenseIds = emptySet(),
            showBulkEditDialog = false,
            pendingBulkDeleteExpenses = emptyList(),
            viewingExpense = if (currentViewingId != null && ids.contains(currentViewingId)) null else controls.value.viewingExpense
        )
        viewModelScope.launch {
            expenseRepository.deleteByIds(ids)
            withContext(Dispatchers.IO) {
                targets.forEach { ImageStorageUtils.deleteSavedReceiptFile(it.receiptImagePath) }
            }
            _messages.tryEmit(
                UiMessage.Text(
                    message = context.getString(R.string.msg_bulk_deleted, targets.size),
                    undoExpenses = targets
                )
            )
        }
    }

    fun undoDeleteBatch(expenses: List<Expense>) {
        if (expenses.isEmpty()) return
        viewModelScope.launch {
            val restored = expenses.map { it.copy(id = 0L, receiptImagePath = null) }
            expenseRepository.importAll(restored)
        }
    }

    // --- API Key Settings & Offline Onboarding ---

    fun openApiKeyDialog(promptMessage: String? = null) {
        val hasPending = pendingImageForScan != null || !pendingBatchForApiKey.isNullOrEmpty()
        controls.value = controls.value.copy(
            showApiKeyDialog = true,
            apiKeyPromptMessage = promptMessage,
            hasPendingScanForOnboarding = hasPending
        )
    }

    fun dismissApiKeyDialog() {
        pendingImageForScan = null
        pendingTargetPocketForApiKey = null
        pendingBatchForApiKey = null
        controls.value = controls.value.copy(
            showApiKeyDialog = false,
            apiKeyPromptMessage = null,
            hasPendingScanForOnboarding = false
        )
    }

    fun saveApiSettings(context: Context, key: String, modelName: String) {
        val cleanedKey = key.trim()
        if (cleanedKey.isBlank()) {
            _messages.tryEmit(UiMessage.Text("Paste a valid Gemini API key first"))
            return
        }
        apiKeyStore.saveApiKey(cleanedKey)
        apiKeyStore.saveModelName(modelName)
        apiKeyStore.setPreferOfflineMode(false)
        apiKeyStore.markOnboardingSeen()
        val pendingSingle = pendingImageForScan
        val pendingBatch = pendingBatchForApiKey
        val pendingTarget = pendingTargetPocketForApiKey
        pendingImageForScan = null
        pendingBatchForApiKey = null
        pendingTargetPocketForApiKey = null
        controls.value = controls.value.copy(
            showApiKeyDialog = false,
            apiKeyPromptMessage = null,
            hasPendingScanForOnboarding = false,
            scanState = if (controls.value.scanState is ScanState.Error) ScanState.Idle else controls.value.scanState
        )
        _messages.tryEmit(UiMessage.Text("Saved settings (${apiKeyStore.getCurrentModel()})"))

        when {
            !pendingBatch.isNullOrEmpty() && pendingTarget != null -> {
                startBatchScan(context, pendingBatch, pendingTarget)
            }
            !pendingBatch.isNullOrEmpty() -> {
                controls.value = controls.value.copy(pendingShareUris = pendingBatch)
            }
            pendingSingle != null -> {
                processImageUri(
                    context = context,
                    rawUri = pendingSingle,
                    targetPocket = pendingTarget ?: controls.value.activePocketName ?: folderStore.getPrimaryPocketName(),
                    copyToCache = false
                )
            }
        }
    }

    fun scanPendingOffline(context: Context) {
        val pendingSingle = pendingImageForScan
        val pendingBatch = pendingBatchForApiKey
        val pendingTarget = pendingTargetPocketForApiKey
            ?: controls.value.activePocketName
            ?: folderStore.getPrimaryPocketName()

        pendingImageForScan = null
        pendingBatchForApiKey = null
        pendingTargetPocketForApiKey = null
        controls.value = controls.value.copy(
            showApiKeyDialog = false,
            apiKeyPromptMessage = null,
            hasPendingScanForOnboarding = false,
            scanState = if (controls.value.scanState is ScanState.Error) ScanState.Idle else controls.value.scanState
        )

        when {
            !pendingBatch.isNullOrEmpty() -> {
                startBatchScanOffline(context, pendingBatch, pendingTarget)
            }
            pendingSingle != null -> {
                processImageUriOffline(context, pendingSingle, pendingTarget)
            }
        }
    }

    fun setPreferOfflineMode(context: Context, preferOffline: Boolean) {
        apiKeyStore.setPreferOfflineMode(preferOffline)
        val msg = if (preferOffline || !apiKeyStore.hasApiKey()) {
            context.getString(R.string.msg_fast_scan_active)
        } else {
            context.getString(R.string.msg_gemini_ai_active)
        }
        _messages.tryEmit(UiMessage.Text(msg))
    }

    fun clearApiKey() {
        apiKeyStore.clearApiKey()
        _messages.tryEmit(UiMessage.Text("Gemini API key removed"))
    }

    fun dismissScanError() {
        controls.value = controls.value.copy(scanState = ScanState.Idle)
    }

    fun notifyMessage(text: String) {
        _messages.tryEmit(UiMessage.Text(text))
    }

    // --- Single & Batch Receipt Input (Pocket-Aware) ---

    fun queueIncomingImages(
        context: Context,
        rawUris: List<Uri>,
        copyToCache: Boolean = true,
        fromExternalShare: Boolean = false
    ) {
        val distinctUris = rawUris.distinct()
        if (distinctUris.isEmpty()) return

        val urisToProcess = if (distinctUris.size > MAX_BATCH_RECEIPTS) {
            _messages.tryEmit(
                UiMessage.Text(
                    context.getString(
                        R.string.msg_batch_limit_applied,
                        MAX_BATCH_RECEIPTS,
                        distinctUris.size
                    )
                )
            )
            distinctUris.take(MAX_BATCH_RECEIPTS)
        } else {
            distinctUris
        }

        // Default directly to the active Pocket, or the user's primary/first Pocket when in "All Pockets".
        // Users can manually reassign any item's Pocket inside the review screen.
        val targetPocket = controls.value.activePocketName ?: folderStore.getPrimaryPocketName()

        if (urisToProcess.size == 1) {
            processImageUri(
                context = context,
                rawUri = urisToProcess.first(),
                targetPocket = targetPocket,
                copyToCache = copyToCache
            )
        } else {
            viewModelScope.launch {
                val cachedUris = if (copyToCache) {
                    urisToProcess.mapNotNull { uri -> ImageStorageUtils.copyUriToCache(context, uri) }
                } else {
                    urisToProcess
                }
                if (cachedUris.isEmpty()) {
                    _messages.tryEmit(
                        UiMessage.Text(
                            if (fromExternalShare) "Could not read the shared image(s)."
                            else "Could not read the selected images."
                        )
                    )
                    return@launch
                }
                startBatchScan(context, cachedUris, targetPocket)
            }
        }
    }

    fun dismissSharePocketPicker() {
        controls.value = controls.value.copy(pendingShareUris = null)
    }

    fun confirmSharePocketPicker(context: Context, uris: List<Uri>, targetPocket: String) {
        val safePocket = targetPocket.trim().ifBlank { folderStore.getPrimaryPocketName() }
        folderStore.addFolder(safePocket)
        val cappedUris = uris.take(MAX_BATCH_RECEIPTS)
        if (uris.size > MAX_BATCH_RECEIPTS) {
            _messages.tryEmit(
                UiMessage.Text(
                    context.getString(R.string.msg_batch_limit_applied, MAX_BATCH_RECEIPTS, uris.size)
                )
            )
        }
        controls.value = controls.value.copy(
            pendingShareUris = null,
            activePocketName = safePocket
        )
        if (cappedUris.size == 1) {
            processImageUri(context, cappedUris.first(), targetPocket = safePocket, copyToCache = false)
        } else {
            startBatchScan(context, cappedUris, safePocket)
        }
    }

    fun startBatchScan(context: Context, uris: List<Uri>, targetFolder: String) {
        val safeFolder = targetFolder.trim().ifBlank { folderStore.getPrimaryPocketName() }
        val cappedUris = uris.take(MAX_BATCH_RECEIPTS)
        if (cappedUris.isEmpty()) return
        folderStore.addFolder(safeFolder)

        if (!receiptParserRepository.hasApiKey() || apiKeyStore.isPreferOfflineMode()) {
            startBatchScanOffline(context, cappedUris, safeFolder)
            return
        }

        batchScanJob?.cancel()
        controls.value = controls.value.copy(
            pendingShareUris = null,
            batchReview = null,
            batchProgress = BatchScanProgress(
                currentIndex = 1,
                totalCount = cappedUris.size,
                currentPreviewUri = cappedUris.first(),
                targetFolder = safeFolder
            )
        )

        batchScanJob = viewModelScope.launch {
            try {
                val pocketWallets = walletRepository.getAllSnapshot()
                    .filter { it.pocketId.equals(safeFolder, ignoreCase = true) }
                val drafts = mutableListOf<BatchReceiptDraft>()
                var offlineFallbackCount = 0

                for ((index, uri) in cappedUris.withIndex()) {
                    controls.value = controls.value.copy(
                        batchProgress = BatchScanProgress(
                            currentIndex = index + 1,
                            totalCount = cappedUris.size,
                            currentPreviewUri = uri,
                            targetFolder = safeFolder
                        )
                    )

                    if (index > 0) {
                        delay(BATCH_REQUEST_DELAY_MS)
                    }

                    val draft = withContext(Dispatchers.IO) {
                        try {
                            val payload = ImageStorageUtils.readCompressedOrCachedJpegBytes(context, uri)
                            if (payload == null) {
                                BatchReceiptDraft(
                                    id = UUID.randomUUID().toString(),
                                    previewUri = uri,
                                    folder = safeFolder,
                                    scanError = "Could not read image. Fill in details manually."
                                )
                            } else {
                                val parsed = receiptParserRepository.parseReceipt(payload.first, payload.second)
                                val matchedWalletId = WalletMatcher.matchWalletId(
                                    walletsInPocket = pocketWallets,
                                    paymentMethod = parsed.paymentMethod,
                                    notes = parsed.notes
                                )
                                BatchReceiptDraft(
                                    id = UUID.randomUUID().toString(),
                                    previewUri = uri,
                                    merchant = parsed.merchant,
                                    amountInput = if (parsed.amount > 0.0) {
                                        CurrencyUtils.formatInputAmount(parsed.amount, parsed.currency)
                                    } else {
                                        ""
                                    },
                                    currency = parsed.currency,
                                    date = DateUtils.sanitizeIsoDateOrToday(parsed.date),
                                    category = parsed.category,
                                    notes = parsed.notes,
                                    folder = safeFolder,
                                    walletId = matchedWalletId,
                                    isIncome = parsed.isIncome,
                                    detectedPaymentMethod = parsed.paymentMethod
                                )
                            }
                        } catch (e: MissingApiKeyException) {
                            throw e
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // Automatic fallback to on-device ML Kit OCR so the review card stays usable
                            val offlineResult = runCatching {
                                OfflineReceiptParser.scanReceiptOffline(context, uri)
                            }.getOrNull()
                            if (offlineResult != null) {
                                offlineFallbackCount++
                                val baseNotes = offlineResult.notes.trim()
                                val taggedNotes = if (baseNotes.contains("Offline Scan", ignoreCase = true)) {
                                    baseNotes
                                } else if (baseNotes.isBlank()) {
                                    "(Offline Scan)"
                                } else {
                                    "$baseNotes (Offline Scan)"
                                }
                                val matchedWalletId = WalletMatcher.matchWalletId(
                                    walletsInPocket = pocketWallets,
                                    paymentMethod = offlineResult.paymentMethod,
                                    notes = taggedNotes
                                )
                                BatchReceiptDraft(
                                    id = UUID.randomUUID().toString(),
                                    previewUri = uri,
                                    merchant = offlineResult.merchant,
                                    amountInput = if (offlineResult.amount > 0.0) {
                                        CurrencyUtils.formatInputAmount(offlineResult.amount, offlineResult.currency)
                                    } else {
                                        ""
                                    },
                                    currency = offlineResult.currency,
                                    date = DateUtils.sanitizeIsoDateOrToday(offlineResult.date),
                                    category = offlineResult.category,
                                    notes = taggedNotes,
                                    folder = safeFolder,
                                    walletId = matchedWalletId,
                                    isIncome = offlineResult.isIncome,
                                    detectedPaymentMethod = offlineResult.paymentMethod
                                )
                            } else {
                                BatchReceiptDraft(
                                    id = UUID.randomUUID().toString(),
                                    previewUri = uri,
                                    folder = safeFolder,
                                    scanError = e.localizedMessage ?: "Scan failed. Fill in details manually."
                                )
                            }
                        }
                    }
                    drafts.add(draft)
                }

                controls.value = controls.value.copy(
                    batchProgress = null,
                    batchReview = BatchReviewState(
                        targetFolder = safeFolder,
                        items = drafts
                    )
                )
                if (offlineFallbackCount > 0) {
                    _messages.tryEmit(
                        UiMessage.Text(
                            context.getString(R.string.msg_batch_offline_fallback, offlineFallbackCount)
                        )
                    )
                }
            } catch (e: MissingApiKeyException) {
                pendingBatchForApiKey = cappedUris
                pendingTargetPocketForApiKey = safeFolder
                controls.value = controls.value.copy(
                    batchProgress = null,
                    showApiKeyDialog = true,
                    hasPendingScanForOnboarding = true,
                    apiKeyPromptMessage = e.message
                )
            } catch (e: CancellationException) {
                controls.value = controls.value.copy(batchProgress = null)
                throw e
            }
        }
    }

    private fun startBatchScanOffline(context: Context, uris: List<Uri>, targetFolder: String) {
        val safeFolder = targetFolder.trim().ifBlank { folderStore.getPrimaryPocketName() }
        val cappedUris = uris.take(MAX_BATCH_RECEIPTS)
        if (cappedUris.isEmpty()) return
        folderStore.addFolder(safeFolder)

        batchScanJob?.cancel()
        controls.value = controls.value.copy(
            pendingShareUris = null,
            batchReview = null,
            batchProgress = BatchScanProgress(
                currentIndex = 1,
                totalCount = cappedUris.size,
                currentPreviewUri = cappedUris.first(),
                targetFolder = safeFolder
            )
        )

        batchScanJob = viewModelScope.launch {
            try {
                val pocketWallets = walletRepository.getAllSnapshot()
                    .filter { it.pocketId.equals(safeFolder, ignoreCase = true) }
                val completed = AtomicInteger(0)
                val semaphore = Semaphore(3)

                val drafts = coroutineScope {
                    cappedUris.map { uri ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                val draft = try {
                                    val parsed = OfflineReceiptParser.scanReceiptOffline(context, uri)
                                    val matchedWalletId = WalletMatcher.matchWalletId(
                                        walletsInPocket = pocketWallets,
                                        paymentMethod = parsed.paymentMethod,
                                        notes = parsed.notes
                                    )
                                    BatchReceiptDraft(
                                        id = UUID.randomUUID().toString(),
                                        previewUri = uri,
                                        merchant = parsed.merchant,
                                        amountInput = if (parsed.amount > 0.0) {
                                            CurrencyUtils.formatInputAmount(parsed.amount, parsed.currency)
                                        } else {
                                            ""
                                        },
                                        currency = parsed.currency,
                                        date = DateUtils.sanitizeIsoDateOrToday(parsed.date),
                                        category = parsed.category,
                                        notes = parsed.notes,
                                        folder = safeFolder,
                                        walletId = matchedWalletId,
                                        isIncome = parsed.isIncome,
                                        detectedPaymentMethod = parsed.paymentMethod
                                    )
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    BatchReceiptDraft(
                                        id = UUID.randomUUID().toString(),
                                        previewUri = uri,
                                        folder = safeFolder,
                                        scanError = e.localizedMessage ?: "Offline scan failed. Fill in details manually."
                                    )
                                }
                                val doneCount = completed.incrementAndGet()
                                controls.value = controls.value.copy(
                                    batchProgress = BatchScanProgress(
                                        currentIndex = doneCount.coerceAtMost(cappedUris.size),
                                        totalCount = cappedUris.size,
                                        currentPreviewUri = uri,
                                        targetFolder = safeFolder
                                    )
                                )
                                draft
                            }
                        }
                    }.awaitAll()
                }

                controls.value = controls.value.copy(
                    batchProgress = null,
                    batchReview = BatchReviewState(
                        targetFolder = safeFolder,
                        items = drafts
                    )
                )
                _messages.tryEmit(UiMessage.Text(context.getString(R.string.msg_offline_scan_hint)))
            } catch (e: CancellationException) {
                controls.value = controls.value.copy(batchProgress = null)
                throw e
            }
        }
    }

    fun cancelBatchScan() {
        batchScanJob?.cancel()
        batchScanJob = null
        controls.value = controls.value.copy(batchProgress = null)
        _messages.tryEmit(UiMessage.Text("Batch scan cancelled"))
    }

    fun updateBatchTargetFolder(folder: String) {
        val current = controls.value.batchReview ?: return
        val safe = folder.trim().ifBlank { folderStore.getPrimaryPocketName() }
        folderStore.addFolder(safe)
        val walletsInPocket = uiState.value.walletsByPocket[safe.trim().lowercase()].orEmpty()
        val updatedItems = current.items.map { item ->
            val matched = WalletMatcher.matchWalletId(
                walletsInPocket = walletsInPocket,
                paymentMethod = item.detectedPaymentMethod,
                notes = item.notes
            )
            item.copy(folder = safe, walletId = matched)
        }
        controls.value = controls.value.copy(
            batchReview = current.copy(targetFolder = safe, items = updatedItems)
        )
    }

    fun updateBatchItem(itemId: String, transform: (BatchReceiptDraft) -> BatchReceiptDraft) {
        val current = controls.value.batchReview ?: return
        val updated = current.items.map { item ->
            if (item.id == itemId) {
                val next = transform(item)
                if (!next.folder.equals(item.folder, ignoreCase = true)) {
                    val walletsInNewPocket = uiState.value.walletsByPocket[next.folder.trim().lowercase()].orEmpty()
                    val keepExisting = next.walletId?.takeIf { id -> walletsInNewPocket.any { it.id == id } }
                    val matched = keepExisting ?: WalletMatcher.matchWalletId(
                        walletsInPocket = walletsInNewPocket,
                        paymentMethod = next.detectedPaymentMethod,
                        notes = next.notes
                    )
                    next.copy(walletId = matched)
                } else {
                    next
                }
            } else {
                item
            }
        }
        controls.value = controls.value.copy(batchReview = current.copy(items = updated))
    }

    fun removeBatchItem(itemId: String) {
        val current = controls.value.batchReview ?: return
        val updated = current.items.filterNot { it.id == itemId }
        controls.value = controls.value.copy(
            batchReview = if (updated.isEmpty()) null else current.copy(items = updated)
        )
    }

    fun dismissBatchReview() {
        controls.value = controls.value.copy(
            batchReview = null,
            viewingPreviewReceipt = null
        )
    }

    fun saveBatchReview(context: Context) {
        val review = controls.value.batchReview ?: return
        if (review.items.isEmpty() || review.isSaving) return

        var invalidCount = 0
        val validatedItems = review.items.map { item ->
            val merchantErr = if (item.merchant.trim().isBlank()) "Enter merchant" else null
            val parsedAmt = CurrencyUtils.parseAmount(item.amountInput)
            val amountErr = if (parsedAmt == null || parsedAmt <= 0.0) "Enter valid amount" else null
            val dateErr = if (!DateUtils.isValidIsoDate(item.date.trim())) "Use YYYY-MM-DD" else null
            if (merchantErr != null || amountErr != null || dateErr != null) {
                invalidCount++
            }
            item.copy(merchantError = merchantErr, amountError = amountErr, dateError = dateErr)
        }

        if (invalidCount > 0) {
            controls.value = controls.value.copy(
                batchReview = review.copy(items = validatedItems)
            )
            _messages.tryEmit(
                UiMessage.Text("Fix $invalidCount highlighted receipt${if (invalidCount == 1) "" else "s"} or remove before saving")
            )
            return
        }

        val primaryPocket = folderStore.getPrimaryPocketName()
        val defaultFolder = review.targetFolder.trim().ifBlank { primaryPocket }
        controls.value = controls.value.copy(batchReview = review.copy(isSaving = true))

        viewModelScope.launch {
            val usedFolders = validatedItems
                .map { it.folder.trim().ifBlank { defaultFolder } }
                .distinct()
            usedFolders.forEach { folderStore.addFolder(it) }

            val allWalletsSnapshot = walletRepository.getAllSnapshot()
            val expensesToInsert = validatedItems.map { item ->
                val savedPath = ImageStorageUtils.saveCompressedReceiptToInternalStorage(context, item.previewUri)
                val itemFolder = item.folder.trim().ifBlank { defaultFolder }
                val validWalletId = item.walletId?.takeIf { id ->
                    allWalletsSnapshot.any { it.id == id && it.pocketId.equals(itemFolder, ignoreCase = true) }
                }
                Expense(
                    id = 0L,
                    merchant = item.merchant.trim(),
                    amount = CurrencyUtils.parseAmount(item.amountInput) ?: 0.0,
                    currency = item.currency.uppercase().ifBlank { "IDR" },
                    date = item.date.trim(),
                    category = item.category.label,
                    notes = item.notes.trim(),
                    receiptImagePath = savedPath,
                    folder = itemFolder,
                    walletId = validWalletId,
                    isIncome = item.isIncome
                )
            }

            expenseRepository.importAll(expensesToInsert)
            val latestDate = expensesToInsert.maxOfOrNull { it.date } ?: DateUtils.todayIso()
            val destinationActive = if (usedFolders.size == 1) usedFolders.first() else null
            controls.value = controls.value.copy(
                batchReview = null,
                viewingPreviewReceipt = null,
                activePocketName = destinationActive,
                selectedWalletId = if (destinationActive != null &&
                    destinationActive.equals(controls.value.activePocketName, ignoreCase = true)
                ) {
                    controls.value.selectedWalletId
                } else {
                    null
                },
                selectedDate = latestDate,
                selectedMonth = DateUtils.cycleStartMonthForDate(latestDate, folderStore.getMonthlyStartDay())
            )
            val msg = if (usedFolders.size == 1) {
                "Saved ${expensesToInsert.size} receipts to ${usedFolders.first()}"
            } else {
                "Saved ${expensesToInsert.size} receipts across ${usedFolders.size} Pockets"
            }
            _messages.tryEmit(UiMessage.Text(msg))
        }
    }

    fun processImageUri(
        context: Context,
        rawUri: Uri,
        targetPocket: String = controls.value.activePocketName ?: folderStore.getPrimaryPocketName(),
        copyToCache: Boolean = true
    ) {
        viewModelScope.launch {
            val previewUri = if (copyToCache) {
                ImageStorageUtils.copyUriToCache(context, rawUri) ?: rawUri
            } else {
                rawUri
            }

            if (!receiptParserRepository.hasApiKey() || apiKeyStore.isPreferOfflineMode()) {
                processImageUriOffline(context, previewUri, targetPocket)
                return@launch
            }

            controls.value = controls.value.copy(
                scanState = ScanState.Scanning(previewUri)
            )

            try {
                val payload = ImageStorageUtils.readCompressedOrCachedJpegBytes(context, previewUri)
                if (payload == null) {
                    controls.value = controls.value.copy(
                        scanState = ScanState.Error("Could not read the selected image.", previewUri)
                    )
                    return@launch
                }

                val parsed = receiptParserRepository.parseReceipt(payload.first, payload.second)
                val pocketWallets = walletRepository.getAllSnapshot()
                    .filter { it.pocketId.equals(targetPocket, ignoreCase = true) }
                val matchedWalletId = WalletMatcher.matchWalletId(
                    walletsInPocket = pocketWallets,
                    paymentMethod = parsed.paymentMethod,
                    notes = parsed.notes
                )
                controls.value = controls.value.copy(
                    scanState = ScanState.Idle,
                    formState = ExpenseFormState(
                        editingId = 0L,
                        merchant = parsed.merchant,
                        amountInput = if (parsed.amount > 0.0) {
                            CurrencyUtils.formatInputAmount(parsed.amount, parsed.currency)
                        } else {
                            ""
                        },
                        currency = parsed.currency,
                        date = DateUtils.sanitizeIsoDateOrToday(parsed.date),
                        category = parsed.category,
                        notes = parsed.notes,
                        folder = targetPocket,
                        walletId = matchedWalletId,
                        isIncome = parsed.isIncome,
                        detectedPaymentMethod = parsed.paymentMethod,
                        previewUri = previewUri,
                        isFromScan = true
                    )
                )
            } catch (e: MissingApiKeyException) {
                pendingImageForScan = previewUri
                pendingTargetPocketForApiKey = targetPocket
                controls.value = controls.value.copy(
                    scanState = ScanState.Idle,
                    showApiKeyDialog = true,
                    hasPendingScanForOnboarding = true,
                    apiKeyPromptMessage = e.message
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to scan receipt."
                val canFixInSettings = msg.contains("API key", ignoreCase = true) ||
                    msg.contains("model", ignoreCase = true) ||
                    msg.contains("HTTP 404", ignoreCase = true) ||
                    msg.contains("HTTP 401", ignoreCase = true) ||
                    msg.contains("HTTP 403", ignoreCase = true)
                controls.value = controls.value.copy(
                    scanState = ScanState.Error(
                        message = msg,
                        previewUri = previewUri,
                        needsApiKey = canFixInSettings
                    )
                )
            }
        }
    }

    private fun processImageUriOffline(
        context: Context,
        previewUri: Uri,
        targetPocket: String
    ) {
        viewModelScope.launch {
            controls.value = controls.value.copy(
                scanState = ScanState.Scanning(previewUri)
            )
            try {
                val parsed = OfflineReceiptParser.scanReceiptOffline(context, previewUri)
                val pocketWallets = walletRepository.getAllSnapshot()
                    .filter { it.pocketId.equals(targetPocket, ignoreCase = true) }
                val matchedWalletId = WalletMatcher.matchWalletId(
                    walletsInPocket = pocketWallets,
                    paymentMethod = parsed.paymentMethod,
                    notes = parsed.notes
                )
                controls.value = controls.value.copy(
                    scanState = ScanState.Idle,
                    formState = ExpenseFormState(
                        editingId = 0L,
                        merchant = parsed.merchant,
                        amountInput = if (parsed.amount > 0.0) {
                            CurrencyUtils.formatInputAmount(parsed.amount, parsed.currency)
                        } else {
                            ""
                        },
                        currency = parsed.currency,
                        date = DateUtils.sanitizeIsoDateOrToday(parsed.date),
                        category = parsed.category,
                        notes = parsed.notes,
                        folder = targetPocket,
                        walletId = matchedWalletId,
                        isIncome = parsed.isIncome,
                        detectedPaymentMethod = parsed.paymentMethod,
                        previewUri = previewUri,
                        isFromScan = true
                    )
                )
                _messages.tryEmit(UiMessage.Text(context.getString(R.string.msg_offline_scan_hint)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                controls.value = controls.value.copy(
                    scanState = ScanState.Error(
                        message = e.localizedMessage ?: "Offline scan failed.",
                        previewUri = previewUri,
                        needsApiKey = true
                    )
                )
            }
        }
    }

    // --- Excel Export & CSV Import ---

    fun exportExcel(
        context: Context,
        pocketName: String? = null,
        entirePocket: Boolean = true,
        onReady: (File) -> Unit
    ) {
        val stateSnapshot = uiState.value
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val all = expenseRepository.getAllSnapshot()
                    val scoped = when {
                        pocketName == null -> all
                        entirePocket -> all.filter {
                            it.folder.trim().ifBlank { Expense.DEFAULT_FOLDER }
                                .equals(pocketName, ignoreCase = true)
                        }
                        else -> {
                            val inPocket = all.filter {
                                it.folder.trim().ifBlank { Expense.DEFAULT_FOLDER }
                                    .equals(pocketName, ignoreCase = true)
                            }
                            when (stateSnapshot.timeframeMode) {
                                TimeframeMode.DAILY -> inPocket.filter { it.date == stateSnapshot.selectedDate }
                                TimeframeMode.WEEKLY -> {
                                    val (startIso, endIso) = DateUtils.weekRange(stateSnapshot.selectedDate)
                                    inPocket.filter { it.date in startIso..endIso }
                                }
                                TimeframeMode.MONTHLY -> {
                                    val (cycleStart, cycleEnd) = DateUtils.monthCycleRange(
                                        stateSnapshot.selectedMonth,
                                        stateSnapshot.monthlyStartDay
                                    )
                                    inPocket.filter { it.date in cycleStart..cycleEnd }
                                }
                            }
                        }
                    }

                    if (scoped.isEmpty()) return@runCatching null

                    val label = if (pocketName != null && !entirePocket) {
                        stateSnapshot.periodLabel
                    } else {
                        "All Dates"
                    }

                    val file = XlsxExporter.writeWorkbookToFile(
                        context = context,
                        expenses = scoped,
                        selectedFolder = pocketName,
                        periodLabel = label
                    )
                    file to scoped.size
                }
            }
            result.onSuccess { payload ->
                if (payload == null) {
                    _messages.tryEmit(UiMessage.Text("No expenses to export yet"))
                } else {
                    _messages.tryEmit(UiMessage.Text("Prepared Excel workbook (${payload.second} expenses)"))
                    onReady(payload.first)
                }
            }.onFailure { err ->
                _messages.tryEmit(UiMessage.Text("Excel export failed: ${err.localizedMessage ?: "Unknown error"}"))
            }
        }
    }

    fun exportPdf(
        context: Context,
        onReady: (File) -> Unit
    ) {
        val stateSnapshot = uiState.value
        val activePocketName = stateSnapshot.activePocketName
        val preferredCurrency = stateSnapshot.activePocket?.currency
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val all = expenseRepository.getAllSnapshot()
                    val pocketScoped = if (activePocketName != null) {
                        all.filter {
                            it.folder.trim().ifBlank { Expense.DEFAULT_FOLDER }
                                .equals(activePocketName, ignoreCase = true)
                        }
                    } else {
                        all
                    }
                    val periodScoped = when (stateSnapshot.timeframeMode) {
                        TimeframeMode.DAILY -> pocketScoped.filter { it.date == stateSnapshot.selectedDate }
                        TimeframeMode.WEEKLY -> {
                            val (startIso, endIso) = DateUtils.weekRange(stateSnapshot.selectedDate)
                            pocketScoped.filter { it.date in startIso..endIso }
                        }
                        TimeframeMode.MONTHLY -> {
                            val (cycleStart, cycleEnd) = DateUtils.monthCycleRange(
                                stateSnapshot.selectedMonth,
                                stateSnapshot.monthlyStartDay
                            )
                            pocketScoped.filter { it.date in cycleStart..cycleEnd }
                        }
                    }
                    if (periodScoped.isEmpty()) return@runCatching null

                    val file = PdfReportExporter.generateReportFile(
                        context = context,
                        expenses = periodScoped,
                        pocketName = activePocketName,
                        preferredCurrency = preferredCurrency,
                        periodLabel = stateSnapshot.periodLabel
                    )
                    file to periodScoped.size
                }
            }
            result.onSuccess { payload ->
                if (payload == null) {
                    _messages.tryEmit(UiMessage.Text("No expenses in this period to export"))
                } else {
                    _messages.tryEmit(UiMessage.Text("Prepared PDF report (${payload.second} expenses)"))
                    onReady(payload.first)
                }
            }.onFailure { err ->
                _messages.tryEmit(UiMessage.Text("PDF export failed: ${err.localizedMessage ?: "Unknown error"}"))
            }
        }
    }

    fun previewHistoryImport(context: Context, sourceUri: Uri) {
        val defaultPocketName = controls.value.activePocketName ?: folderStore.getPrimaryPocketName()
        val defaultCurrency = FolderStore.resolveConfig(
            defaultPocketName,
            folderStore.pocketStyles.value
        ).currency.ifBlank { "IDR" }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = resolveDisplayName(context, sourceUri) ?: "import.csv"
                    val bytes = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        input.readBytes()
                    } ?: error("Unable to open file")
                    HistoryImporter.parseFile(
                        bytes = bytes,
                        fileName = fileName,
                        defaultCurrency = defaultCurrency
                    )
                }
            }
            result.onSuccess { parsed ->
                if (parsed.rows.isEmpty()) {
                    _messages.tryEmit(UiMessage.Text(context.getString(R.string.msg_import_empty)))
                } else {
                    controls.value = controls.value.copy(
                        historyImportPreview = HistoryImportPreviewState(
                            fileName = parsed.fileName,
                            rows = parsed.rows,
                            skippedRows = parsed.skippedRows,
                            minDate = parsed.minDate,
                            maxDate = parsed.maxDate,
                            primaryCurrency = parsed.primaryCurrency,
                            totalExpensePrimary = parsed.totalExpensePrimary,
                            totalIncomePrimary = parsed.totalIncomePrimary,
                            hasMixedCurrencies = parsed.hasMixedCurrencies,
                            selectedPocketName = defaultPocketName
                        )
                    )
                }
            }.onFailure {
                _messages.tryEmit(UiMessage.Text(context.getString(R.string.msg_import_failed)))
            }
        }
    }

    fun updateImportPocket(pocketName: String) {
        val current = controls.value.historyImportPreview ?: return
        controls.value = controls.value.copy(
            historyImportPreview = current.copy(selectedPocketName = pocketName)
        )
    }

    fun dismissHistoryImport() {
        controls.value = controls.value.copy(historyImportPreview = null)
    }

    fun confirmHistoryImport(context: Context) {
        val preview = controls.value.historyImportPreview ?: return
        if (preview.isImporting) return
        val targetPocket = preview.selectedPocketName.trim().ifBlank { folderStore.getPrimaryPocketName() }
        controls.value = controls.value.copy(
            historyImportPreview = preview.copy(isImporting = true)
        )

        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    folderStore.addFolder(targetPocket)
                    val walletsInPocket = walletRepository.getAllSnapshot()
                        .filter { it.pocketId.equals(targetPocket, ignoreCase = true) }
                    val entities = preview.rows.map { row ->
                        val matchedWalletId = if (row.walletName.isNotBlank()) {
                            WalletMatcher.matchWalletId(
                                walletsInPocket = walletsInPocket,
                                paymentMethod = row.walletName,
                                notes = row.notes
                            )
                        } else null
                        val finalNotes = if (matchedWalletId == null && row.walletName.isNotBlank()) {
                            if (row.notes.isBlank()) row.walletName else "${row.notes} • ${row.walletName}"
                        } else {
                            row.notes
                        }
                        Expense(
                            id = 0L,
                            merchant = row.merchant,
                            amount = row.amount,
                            currency = row.currency,
                            date = row.date,
                            category = row.category.label,
                            notes = finalNotes,
                            folder = targetPocket,
                            walletId = matchedWalletId,
                            isIncome = row.isIncome
                        )
                    }
                    expenseRepository.importAll(entities)
                    entities.size
                }
            }.onSuccess { importedCount ->
                controls.value = controls.value.copy(
                    historyImportPreview = null,
                    activePocketName = targetPocket
                )
                _messages.tryEmit(
                    UiMessage.Text(
                        context.getString(R.string.msg_import_success, importedCount, targetPocket)
                    )
                )
            }.onFailure { err ->
                controls.value = controls.value.copy(
                    historyImportPreview = preview.copy(isImporting = false)
                )
                _messages.tryEmit(
                    UiMessage.Text("Import failed: ${err.localizedMessage ?: "Unknown error"}")
                )
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    fun importCsvFromUri(context: Context, sourceUri: Uri) {
        previewHistoryImport(context, sourceUri)
    }
}

class ExpenseViewModelFactory(
    private val expenseRepository: ExpenseRepository,
    private val walletRepository: WalletRepository,
    private val receiptParserRepository: ReceiptParserRepository,
    private val apiKeyStore: ApiKeyStore,
    private val folderStore: FolderStore,
    private val exchangeRateRepository: ExchangeRateRepository? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ExpenseViewModel(
            expenseRepository = expenseRepository,
            walletRepository = walletRepository,
            receiptParserRepository = receiptParserRepository,
            apiKeyStore = apiKeyStore,
            folderStore = folderStore,
            exchangeRateRepository = exchangeRateRepository
        ) as T
    }
}
