package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.FolderStore
import com.example.data.model.BudgetHealthStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.PocketSummary
import com.example.data.model.Wallet
import com.example.data.model.WalletColorPalette
import com.example.ui.DailyExpenseGroup
import com.example.ui.ExpenseUiState
import com.example.ui.ScanState
import com.example.ui.TimeframeMode
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldVibrant
import com.example.ui.theme.JetBrainsMono
import com.example.util.CurrencyUtils
import com.example.util.DateUtils
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SingleScreenDashboard(
    state: ExpenseUiState,
    onOpenPocketSwitcher: () -> Unit,
    onApiKeyClick: () -> Unit,
    onExportExcel: () -> Unit,
    onExportAllDatesExcel: () -> Unit,
    onExportPdf: () -> Unit,
    onEditActivePocket: (PocketSummary) -> Unit,
    onCreatePocket: () -> Unit,
    onDeleteActivePocket: (PocketSummary) -> Unit,
    onImportCsv: () -> Unit,
    onOpenLanguagePicker: () -> Unit = {},
    onOpenMonthlyStartDay: () -> Unit = {},
    onOpenManageWallets: (String?) -> Unit = {},
    onSelectWalletFilter: (Long?) -> Unit = {},
    onEditWallet: (Wallet) -> Unit = {},
    onAddWalletForActivePocket: () -> Unit = {},
    onToggleWalletBreakdown: (Boolean) -> Unit = {},
    onToggleCategoryBreakdown: (Boolean) -> Unit = {},
    onToggleIncomeSummary: (Boolean) -> Unit = {},
    onToggleHeadlineMode: () -> Unit = {},
    onCategoryBreakdownClick: (ExpenseCategory) -> Unit = {},
    onSelectTimeframe: (TimeframeMode) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onUpload: () -> Unit,
    onTakePhoto: () -> Unit,
    onPaste: () -> Unit,
    onManualEntry: () -> Unit,
    onDismissScanError: () -> Unit,
    onCancelBatch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (ExpenseCategory?) -> Unit,
    onClearFilters: () -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onExpenseLongClick: (Expense) -> Unit = {},
    onExpenseDelete: (Expense) -> Unit,
    onEnterSelectionMode: () -> Unit = {},
    onToggleSelectAll: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onOpenBulkEdit: () -> Unit = {},
    onRequestBulkDelete: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchExpanded by remember { mutableStateOf(false) }
    val showFolderBadges = state.activePocket == null
    val hasActiveFilters = state.searchQuery.isNotBlank() || state.selectedCategory != null
    val hasActiveScanCard = state.batchProgress != null || state.scanState !is ScanState.Idle

    val periodEmptyMessage = when (state.timeframeMode) {
        TimeframeMode.DAILY -> stringResource(R.string.summary_no_expenses_day)
        TimeframeMode.WEEKLY -> stringResource(R.string.summary_no_expenses_week)
        TimeframeMode.MONTHLY -> stringResource(R.string.summary_no_expenses_month)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("single_screen_dashboard")
    ) {
        val isExpanded = maxWidth >= 760.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isExpanded) Modifier.padding(horizontal = 24.dp)
                    else Modifier
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Prominent Top Header Bar: [📁 Personal ▾]   [⚙ Key] [•••]
            DashboardTopBar(
                activePocket = state.activePocket,
                pocketCount = state.pockets.size,
                monthlyStartDay = state.monthlyStartDay,
                isGeminiAiActive = state.isGeminiAiActive,
                scopedExpenseCount = state.scopedExpenseCount,
                hasAnyExpenses = state.overallTransactionCount > 0,
                onPocketSwitcherClick = onOpenPocketSwitcher,
                onApiKeyClick = onApiKeyClick,
                onExportExcel = onExportExcel,
                onExportAllDatesExcel = onExportAllDatesExcel,
                onExportPdf = onExportPdf,
                onEditPocket = {
                    state.activePocket?.let(onEditActivePocket)
                },
                onCreatePocket = onCreatePocket,
                onDeletePocket = {
                    state.activePocket?.let(onDeleteActivePocket)
                },
                onImportCsv = onImportCsv,
                onOpenLanguagePicker = onOpenLanguagePicker,
                onOpenMonthlyStartDay = onOpenMonthlyStartDay,
                onOpenManageWallets = { onOpenManageWallets(state.activePocketName) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (isExpanded) 1280.dp else 680.dp)
                    .padding(horizontal = if (isExpanded) 0.dp else 12.dp, vertical = 6.dp)
            )

            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1280.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(0.45f),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "timeframe_bar") {
                            CompactTimeframeAndDateRow(
                                timeframeMode = state.timeframeMode,
                                periodLabel = state.periodLabel,
                                onSelectTimeframe = onSelectTimeframe,
                                onPreviousPeriod = onPreviousPeriod,
                                onNextPeriod = onNextPeriod,
                                onDateLabelClick = onOpenDatePicker
                            )
                        }

                        item(key = "combined_summary") {
                            CompactCombinedSummaryCard(
                                state = state,
                                activePocket = state.activePocket,
                                onSelectWalletFilter = onSelectWalletFilter,
                                onEditWallet = onEditWallet,
                                onAddWalletClick = onAddWalletForActivePocket,
                                onToggleWalletBreakdown = onToggleWalletBreakdown,
                                onToggleCategoryBreakdown = onToggleCategoryBreakdown,
                                onToggleIncomeSummary = onToggleIncomeSummary,
                                onToggleHeadlineMode = onToggleHeadlineMode,
                                onCategoryClick = onCategoryBreakdownClick
                            )
                        }

                        item(key = "circular_actions") {
                            CircularActionRow(
                                onUpload = onUpload,
                                onTakePhoto = onTakePhoto,
                                onPaste = onPaste,
                                onManualEntry = onManualEntry
                            )
                        }

                        if (hasActiveScanCard) {
                            item(key = "active_scan_card") {
                                CaptureCard(
                                    scanState = state.scanState,
                                    batchProgress = state.batchProgress,
                                    onUploadPhoto = onUpload,
                                    onTakePhoto = onTakePhoto,
                                    onPasteClipboard = onPaste,
                                    onManualEntry = onManualEntry,
                                    onDismissError = onDismissScanError,
                                    onOpenApiKeySettings = onApiKeyClick,
                                    onCancelBatch = onCancelBatch
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(0.55f),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "history_header") {
                            CollapsibleHistoryControls(
                                totalCount = state.filteredExpenses.size,
                                searchQuery = state.searchQuery,
                                selectedCategory = state.selectedCategory,
                                expanded = searchExpanded || hasActiveFilters,
                                isSelectionMode = state.isSelectionMode,
                                onToggleSelectionMode = {
                                    if (state.isSelectionMode) onClearSelection() else onEnterSelectionMode()
                                },
                                onToggleSearch = { searchExpanded = !searchExpanded },
                                onSearchChange = onSearchChange,
                                onSelectCategory = onSelectCategory,
                                onClearFilters = {
                                    onClearFilters()
                                    searchExpanded = false
                                }
                            )
                        }

                        if (state.filteredExpenses.isEmpty()) {
                            item(key = "empty_state") {
                                EmptyHistoryCard(
                                    hasFilters = hasActiveFilters,
                                    onClearFilters = onClearFilters
                                )
                                if (!hasActiveFilters) {
                                    Text(
                                        text = periodEmptyMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                    )
                                }
                            }
                        } else if (state.timeframeMode == TimeframeMode.MONTHLY) {
                            state.dailyGroups.forEach { group ->
                                stickyHeader(key = "hdr_${group.date}") {
                                    DashboardDateGroupHeader(group = group)
                                }
                                items(
                                    items = group.expenses,
                                    key = { it.id }
                                ) { expense ->
                                    ExpenseItemCard(
                                        expense = expense,
                                        showFolderBadge = showFolderBadges,
                                        walletMap = state.walletMap,
                                        isSelectionMode = state.isSelectionMode,
                                        isSelected = state.selectedExpenseIds.contains(expense.id),
                                        onClick = { onExpenseClick(expense) },
                                        onLongClick = { onExpenseLongClick(expense) },
                                        onDelete = { onExpenseDelete(expense) }
                                    )
                                }
                            }
                        } else {
                            items(
                                items = state.filteredExpenses,
                                key = { it.id }
                            ) { expense ->
                                ExpenseItemCard(
                                    expense = expense,
                                    showFolderBadge = showFolderBadges,
                                    walletMap = state.walletMap,
                                    isSelectionMode = state.isSelectionMode,
                                    isSelected = state.selectedExpenseIds.contains(expense.id),
                                    onClick = { onExpenseClick(expense) },
                                    onLongClick = { onExpenseLongClick(expense) },
                                    onDelete = { onExpenseDelete(expense) }
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "timeframe_bar") {
                        CompactTimeframeAndDateRow(
                            timeframeMode = state.timeframeMode,
                            periodLabel = state.periodLabel,
                            onSelectTimeframe = onSelectTimeframe,
                            onPreviousPeriod = onPreviousPeriod,
                            onNextPeriod = onNextPeriod,
                            onDateLabelClick = onOpenDatePicker
                        )
                    }

                    item(key = "combined_summary") {
                        CompactCombinedSummaryCard(
                            state = state,
                            activePocket = state.activePocket,
                            onSelectWalletFilter = onSelectWalletFilter,
                            onEditWallet = onEditWallet,
                            onAddWalletClick = onAddWalletForActivePocket,
                            onToggleWalletBreakdown = onToggleWalletBreakdown,
                            onToggleCategoryBreakdown = onToggleCategoryBreakdown,
                            onToggleIncomeSummary = onToggleIncomeSummary,
                            onToggleHeadlineMode = onToggleHeadlineMode,
                            onCategoryClick = onCategoryBreakdownClick
                        )
                    }

                    item(key = "circular_actions") {
                        CircularActionRow(
                            onUpload = onUpload,
                            onTakePhoto = onTakePhoto,
                            onPaste = onPaste,
                            onManualEntry = onManualEntry
                        )
                    }

                    if (hasActiveScanCard) {
                        item(key = "active_scan_card") {
                            CaptureCard(
                                scanState = state.scanState,
                                batchProgress = state.batchProgress,
                                onUploadPhoto = onUpload,
                                onTakePhoto = onTakePhoto,
                                onPasteClipboard = onPaste,
                                onManualEntry = onManualEntry,
                                onDismissError = onDismissScanError,
                                onOpenApiKeySettings = onApiKeyClick,
                                onCancelBatch = onCancelBatch
                            )
                        }
                    }

                    item(key = "history_header") {
                        CollapsibleHistoryControls(
                            totalCount = state.filteredExpenses.size,
                            searchQuery = state.searchQuery,
                            selectedCategory = state.selectedCategory,
                            expanded = searchExpanded || hasActiveFilters,
                            isSelectionMode = state.isSelectionMode,
                            onToggleSelectionMode = {
                                if (state.isSelectionMode) onClearSelection() else onEnterSelectionMode()
                            },
                            onToggleSearch = { searchExpanded = !searchExpanded },
                            onSearchChange = onSearchChange,
                            onSelectCategory = onSelectCategory,
                            onClearFilters = {
                                onClearFilters()
                                searchExpanded = false
                            }
                        )
                    }

                    if (state.filteredExpenses.isEmpty()) {
                        item(key = "empty_state") {
                            EmptyHistoryCard(
                                hasFilters = hasActiveFilters,
                                onClearFilters = onClearFilters
                            )
                            if (!hasActiveFilters) {
                                Text(
                                    text = periodEmptyMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                )
                            }
                        }
                    } else if (state.timeframeMode == TimeframeMode.MONTHLY) {
                        state.dailyGroups.forEach { group ->
                            stickyHeader(key = "hdr_${group.date}") {
                                DashboardDateGroupHeader(group = group)
                            }
                            items(
                                items = group.expenses,
                                key = { it.id }
                            ) { expense ->
                                ExpenseItemCard(
                                    expense = expense,
                                    showFolderBadge = showFolderBadges,
                                    walletMap = state.walletMap,
                                    isSelectionMode = state.isSelectionMode,
                                    isSelected = state.selectedExpenseIds.contains(expense.id),
                                    onClick = { onExpenseClick(expense) },
                                    onLongClick = { onExpenseLongClick(expense) },
                                    onDelete = { onExpenseDelete(expense) }
                                )
                            }
                        }
                    } else {
                        items(
                            items = state.filteredExpenses,
                            key = { it.id }
                        ) { expense ->
                            ExpenseItemCard(
                                expense = expense,
                                showFolderBadge = showFolderBadges,
                                walletMap = state.walletMap,
                                isSelectionMode = state.isSelectionMode,
                                isSelected = state.selectedExpenseIds.contains(expense.id),
                                onClick = { onExpenseClick(expense) },
                                onLongClick = { onExpenseLongClick(expense) },
                                onDelete = { onExpenseDelete(expense) }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = state.isSelectionMode,
            enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val allVisibleSelected = state.filteredExpenses.isNotEmpty() &&
                state.filteredExpenses.all { state.selectedExpenseIds.contains(it.id) }
            BulkSelectionActionBar(
                selectedCount = state.selectedExpenseIds.size,
                allVisibleSelected = allVisibleSelected,
                hasVisibleItems = state.filteredExpenses.isNotEmpty(),
                onToggleSelectAll = onToggleSelectAll,
                onBulkEdit = onOpenBulkEdit,
                onDeleteSelected = onRequestBulkDelete,
                onClose = onClearSelection,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun DashboardTopBar(
    activePocket: PocketSummary?,
    pocketCount: Int,
    monthlyStartDay: Int,
    isGeminiAiActive: Boolean,
    scopedExpenseCount: Int,
    hasAnyExpenses: Boolean,
    onPocketSwitcherClick: () -> Unit,
    onApiKeyClick: () -> Unit,
    onExportExcel: () -> Unit,
    onExportAllDatesExcel: () -> Unit,
    onExportPdf: () -> Unit,
    onEditPocket: () -> Unit,
    onCreatePocket: () -> Unit,
    onDeletePocket: () -> Unit,
    onImportCsv: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onOpenMonthlyStartDay: () -> Unit,
    onOpenManageWallets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    var menuExpanded by remember { mutableStateOf(false) }

    val pillContainer = activePocket?.color?.containerColor(isDark)
        ?: MaterialTheme.colorScheme.primaryContainer
    val pillAccent = activePocket?.color?.iconTint(isDark)
        ?: MaterialTheme.colorScheme.onPrimaryContainer
    val pillIcon = activePocket?.icon?.icon ?: Icons.Outlined.FolderCopy
    val pillLabel = activePocket?.name ?: stringResource(R.string.label_all_pockets)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Prominent high-contrast Pocket Switcher pill
        Surface(
            onClick = onPocketSwitcherClick,
            shape = RoundedCornerShape(999.dp),
            color = pillContainer,
            border = BorderStroke(1.5.dp, pillAccent.copy(alpha = 0.45f)),
            modifier = Modifier
                .weight(1f, fill = false)
                .height(48.dp)
                .padding(end = 8.dp)
                .testTag("pocket_switcher_pill")
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(pillAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = pillIcon,
                        contentDescription = null,
                        tint = pillAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = pillLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = pillAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (activePocket != null) {
                    Text(
                        text = activePocket.currency,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp
                        ),
                        color = pillAccent.copy(alpha = 0.80f),
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_switch_pocket),
                    tint = pillAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Right controls: friendly Scan Mode pill (Fast Scan / Gemini AI) + ••• overflow menu
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Surface(
                onClick = onApiKeyClick,
                shape = RoundedCornerShape(999.dp),
                color = if (isGeminiAiActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (isGeminiAiActive) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("scan_mode_pill_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isGeminiAiActive) Icons.Outlined.AutoAwesome else Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = if (isGeminiAiActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            if (isGeminiAiActive) R.string.mode_gemini_ai else R.string.mode_fast_scan
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isGeminiAiActive) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("top_bar_more_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (activePocket != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_export_pocket_excel)) },
                            leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                            enabled = activePocket.transactionCount > 0,
                            onClick = {
                                menuExpanded = false
                                onExportAllDatesExcel()
                            },
                            modifier = Modifier.testTag("menu_export_pocket_excel")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_export_pocket_pdf)) },
                            leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                            enabled = scopedExpenseCount > 0,
                            onClick = {
                                menuExpanded = false
                                onExportPdf()
                            },
                            modifier = Modifier.testTag("menu_export_pocket_pdf")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_export_period_excel)) },
                            leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                            enabled = scopedExpenseCount > 0,
                            onClick = {
                                menuExpanded = false
                                onExportExcel()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_edit_pocket)) },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEditPocket()
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_export_all_excel)) },
                            leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                            enabled = hasAnyExpenses,
                            onClick = {
                                menuExpanded = false
                                onExportAllDatesExcel()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_export_pocket_pdf)) },
                            leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                            enabled = scopedExpenseCount > 0,
                            onClick = {
                                menuExpanded = false
                                onExportPdf()
                            },
                            modifier = Modifier.testTag("menu_export_pocket_pdf")
                        )
                        HorizontalDivider()
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_new_pocket)) },
                        leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onCreatePocket()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_manage_wallets)) },
                        leadingIcon = { Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenManageWallets()
                        },
                        modifier = Modifier.testTag("menu_manage_wallets")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_import_history)) },
                        leadingIcon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onImportCsv()
                        },
                        modifier = Modifier.testTag("menu_import_history")
                    )
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(stringResource(R.string.action_monthly_start_day))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.label_day_number, monthlyStartDay),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        leadingIcon = { Icon(Icons.Outlined.DateRange, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenMonthlyStartDay()
                        },
                        modifier = Modifier.testTag("menu_monthly_start_day")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_language)) },
                        leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenLanguagePicker()
                        },
                        modifier = Modifier.testTag("menu_language_picker")
                    )
                    if (activePocket != null && pocketCount > 1) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.action_delete_pocket),
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeletePocket()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactTimeframeAndDateRow(
    timeframeMode: TimeframeMode,
    periodLabel: String,
    onSelectTimeframe: (TimeframeMode) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onDateLabelClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("timeframe_segmented_bar")
        ) {
            TimeframeMode.entries.forEachIndexed { index, mode ->
                val selected = timeframeMode == mode
                SegmentedButton(
                    selected = selected,
                    onClick = { onSelectTimeframe(mode) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = TimeframeMode.entries.size,
                        baseShape = RoundedCornerShape(13.dp)
                    ),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        inactiveContainerColor = MaterialTheme.colorScheme.surface,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    icon = {},
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("timeframe_tab_${mode.name.lowercase()}")
                ) {
                    Text(
                        text = stringResource(mode.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPreviousPeriod,
                    modifier = Modifier.testTag("prev_period_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.action_previous_period)
                    )
                }

                Surface(
                    onClick = onDateLabelClick,
                    color = Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("period_date_picker_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = stringResource(R.string.cd_pick_date),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = periodLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onNextPeriod,
                    modifier = Modifier.testTag("next_period_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.action_next_period)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactCombinedSummaryCard(
    state: ExpenseUiState,
    activePocket: PocketSummary?,
    onSelectWalletFilter: (Long?) -> Unit,
    onEditWallet: (Wallet) -> Unit,
    onAddWalletClick: () -> Unit,
    onToggleWalletBreakdown: (Boolean) -> Unit,
    onToggleCategoryBreakdown: (Boolean) -> Unit,
    onToggleIncomeSummary: (Boolean) -> Unit,
    onToggleHeadlineMode: () -> Unit,
    onCategoryClick: (ExpenseCategory) -> Unit
) {
    var displayMenuExpanded by remember { mutableStateOf(false) }
    val isDark = isSystemInDarkTheme()
    val heroGradient = if (isDark) {
        Brush.linearGradient(listOf(Color(0xFF144234), Color(0xFF0C2A21)))
    } else {
        Brush.linearGradient(listOf(EmeraldVibrant, EmeraldPrimary, EmeraldDeep))
    }

    val selectedWalletWithBudget = state.selectedWallet?.takeIf { it.hasBudget }
    val activePocketWithBudget = activePocket?.takeIf { it.hasBudget }
    val isBudgetRemainingMode = state.showRemainingOrNet &&
        (selectedWalletWithBudget != null || activePocketWithBudget != null)

    val spendingTitle = when {
        isBudgetRemainingMode -> stringResource(R.string.summary_remaining_budget)
        state.showRemainingOrNet -> stringResource(R.string.summary_net_cashflow)
        state.timeframeMode == TimeframeMode.DAILY -> stringResource(R.string.summary_daily_spending)
        state.timeframeMode == TimeframeMode.WEEKLY -> stringResource(R.string.summary_weekly_spending)
        else -> stringResource(R.string.summary_monthly_spending)
    }

    val countLabel = if (state.periodTransactionCount == 1) {
        stringResource(R.string.summary_transaction_single)
    } else {
        stringResource(R.string.summary_transactions_count, state.periodTransactionCount)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(heroGradient)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.maxDimension * 0.42f,
                    center = Offset(size.width * 0.94f, size.height * 0.05f)
                )
                drawCircle(
                    color = Color(0xFFF5B942).copy(alpha = 0.13f),
                    radius = size.maxDimension * 0.22f,
                    center = Offset(size.width * 0.86f, size.height * 0.96f)
                )
            }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .animateContentSize()
            .testTag("combined_summary_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = spendingTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.84f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { displayMenuExpanded = true },
                            modifier = Modifier.testTag("summary_card_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = stringResource(R.string.cd_summary_display_options),
                                tint = Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = displayMenuExpanded,
                            onDismissRequest = { displayMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.toggle_show_wallet_breakdown)) },
                                leadingIcon = {
                                    Checkbox(
                                        checked = state.showWalletBreakdown,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                },
                                onClick = {
                                    onToggleWalletBreakdown(!state.showWalletBreakdown)
                                    displayMenuExpanded = false
                                },
                                modifier = Modifier.testTag("toggle_wallet_breakdown_item")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.toggle_show_category_breakdown)) },
                                leadingIcon = {
                                    Checkbox(
                                        checked = state.showCategoryBreakdown,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                },
                                onClick = {
                                    onToggleCategoryBreakdown(!state.showCategoryBreakdown)
                                    displayMenuExpanded = false
                                },
                                modifier = Modifier.testTag("toggle_category_breakdown_item")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.toggle_show_income_summary)) },
                                leadingIcon = {
                                    Checkbox(
                                        checked = state.showIncomeSummary,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                },
                                onClick = {
                                    onToggleIncomeSummary(!state.showIncomeSummary)
                                    displayMenuExpanded = false
                                },
                                modifier = Modifier.testTag("toggle_income_summary_item")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.toggle_headline_remaining_net)) },
                                leadingIcon = {
                                    Checkbox(
                                        checked = state.showRemainingOrNet,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                },
                                onClick = {
                                    onToggleHeadlineMode()
                                    displayMenuExpanded = false
                                },
                                modifier = Modifier.testTag("toggle_remaining_net_mode_item")
                            )
                        }
                    }
                }
            }

            val budgetTarget = selectedWalletWithBudget?.wallet?.monthlyBudget
                ?: activePocketWithBudget?.monthlyBudget
                ?: 0.0
            val budgetSpent = selectedWalletWithBudget?.monthlySpent
                ?: activePocketWithBudget?.monthlySpent
                ?: 0.0
            val budgetCurrency = selectedWalletWithBudget?.currency
                ?: activePocketWithBudget?.currency
                ?: state.primaryCurrency
            val remainingBudget = budgetTarget - budgetSpent

            val headlineValue = when {
                isBudgetRemainingMode -> remainingBudget
                state.showRemainingOrNet -> state.periodNetPrimary
                else -> state.periodTotalPrimary
            }
            val headlineCurrency = if (isBudgetRemainingMode) budgetCurrency else state.primaryCurrency
            val headlineText = when {
                state.showRemainingOrNet && headlineValue < 0.0 ->
                    "-${CurrencyUtils.formatAmount(kotlin.math.abs(headlineValue), headlineCurrency)}"
                state.showRemainingOrNet && !isBudgetRemainingMode && headlineValue > 0.0 ->
                    "+${CurrencyUtils.formatAmount(headlineValue, headlineCurrency)}"
                else -> CurrencyUtils.formatAmount(headlineValue, headlineCurrency)
            }
            val headlineColor = when {
                state.showRemainingOrNet && headlineValue < 0.0 -> Color(0xFFFECACA)
                state.showRemainingOrNet && !isBudgetRemainingMode && headlineValue > 0.0 -> Color(0xFFD1FAE5)
                else -> Color.White
            }

            val flipContentDesc = stringResource(R.string.cd_tap_to_flip_headline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleHeadlineMode)
                    .semantics { contentDescription = flipContentDesc }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = headlineText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = headlineColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("period_total_amount")
                    )
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (!isBudgetRemainingMode && state.otherCurrencyTotals.isNotEmpty()) {
                    val extraText = state.otherCurrencyTotals.joinToString(" • ") {
                        CurrencyUtils.formatAmount(it.total, it.currency)
                    }
                    Surface(
                        color = Color(0xFFF5B942).copy(alpha = 0.24f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(bottom = 3.dp)
                    ) {
                        Text(
                            text = "+ $extraText",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (isBudgetRemainingMode) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_spent_budget_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("summary_spent_pill")
                    ) {
                        Text(
                            text = "${stringResource(R.string.pill_spent_label)}: ${CurrencyUtils.formatAmount(budgetSpent, budgetCurrency)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.96f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFF34D399).copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, Color(0xFF6EE7B7).copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("summary_budget_pill")
                    ) {
                        Text(
                            text = "${stringResource(R.string.pill_budget_label)}: ${CurrencyUtils.formatAmount(budgetTarget, budgetCurrency)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color(0xFFD1FAE5),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            } else if (state.showRemainingOrNet) {
                val incomeAmountStr = CurrencyUtils.formatAmount(state.periodIncomePrimary, state.primaryCurrency)
                val spentAmountStr = CurrencyUtils.formatAmount(state.periodTotalPrimary, state.primaryCurrency)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_net_breakdown_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${stringResource(R.string.pill_spent_label)}: $spentAmountStr",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.96f),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFF34D399).copy(alpha = 0.26f),
                        border = BorderStroke(1.dp, Color(0xFF6EE7B7).copy(alpha = 0.62f)),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.summary_income_pill, incomeAmountStr),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color(0xFFD1FAE5),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            } else if (state.showIncomeSummary) {
                val incomeAmountStr = buildString {
                    append(CurrencyUtils.formatAmount(state.periodIncomePrimary, state.primaryCurrency))
                    if (state.otherIncomeCurrencyTotals.isNotEmpty()) {
                        append(" • ")
                        append(
                            state.otherIncomeCurrencyTotals.joinToString(" • ") {
                                CurrencyUtils.formatAmount(it.total, it.currency)
                            }
                        )
                    }
                }
                val netPrimary = state.periodNetPrimary
                val netAmountStr = buildString {
                    when {
                        netPrimary > 0.0 -> append("+${CurrencyUtils.formatAmount(netPrimary, state.primaryCurrency)}")
                        netPrimary < 0.0 -> append("-${CurrencyUtils.formatAmount(kotlin.math.abs(netPrimary), state.primaryCurrency)}")
                        else -> append(CurrencyUtils.formatAmount(0.0, state.primaryCurrency))
                    }
                    if (state.otherNetCurrencyTotals.isNotEmpty()) {
                        append(" • ")
                        append(
                            state.otherNetCurrencyTotals.joinToString(" • ") { item ->
                                when {
                                    item.total > 0.0 -> "+${CurrencyUtils.formatAmount(item.total, item.currency)}"
                                    item.total < 0.0 -> "-${CurrencyUtils.formatAmount(kotlin.math.abs(item.total), item.currency)}"
                                    else -> CurrencyUtils.formatAmount(0.0, item.currency)
                                }
                            }
                        )
                    }
                }
                val netBg = when {
                    netPrimary > 0.0 -> Color(0xFF10B981).copy(alpha = 0.24f)
                    netPrimary < 0.0 -> Color(0xFFF87171).copy(alpha = 0.22f)
                    else -> Color.White.copy(alpha = 0.14f)
                }
                val netBorder = when {
                    netPrimary > 0.0 -> Color(0xFF6EE7B7).copy(alpha = 0.55f)
                    netPrimary < 0.0 -> Color(0xFFFCA5A5).copy(alpha = 0.45f)
                    else -> Color.White.copy(alpha = 0.22f)
                }

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_income_net_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = Color(0xFF34D399).copy(alpha = 0.26f),
                        border = BorderStroke(1.dp, Color(0xFF6EE7B7).copy(alpha = 0.62f)),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("summary_income_pill")
                    ) {
                        Text(
                            text = stringResource(R.string.summary_income_pill, incomeAmountStr),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color(0xFFD1FAE5),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        color = netBg,
                        border = BorderStroke(1.dp, netBorder),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("summary_net_pill")
                    ) {
                        Text(
                            text = stringResource(R.string.summary_net_pill, netAmountStr),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.96f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Budget Health Bar: Wallet budget when a Wallet is selected, otherwise Pocket budget
            val budgetPrefix = if (state.monthlyStartDay > 1) {
                DateUtils.formatMonthCycleTitle(state.selectedMonth, state.monthlyStartDay)
            } else {
                DateUtils.formatMonthTitle(state.selectedMonth).substringBefore(" ") + " " + stringResource(R.string.label_budget_month_suffix)
            }
            val selectedWallet = state.selectedWallet
            if (selectedWallet != null) {
                if (selectedWallet.hasBudget) {
                    BudgetHealthBar(
                        spent = selectedWallet.monthlySpent,
                        budget = selectedWallet.budgetAmount,
                        currency = selectedWallet.currency,
                        status = selectedWallet.budgetStatus,
                        isDark = isDark,
                        onHeroSurface = true,
                        labelPrefix = "${selectedWallet.wallet.name} • $budgetPrefix",
                        barHeight = 7.dp
                    )
                }
            } else if (activePocket != null && activePocket.hasBudget) {
                BudgetHealthBar(
                    spent = activePocket.monthlySpent,
                    budget = activePocket.monthlyBudget,
                    currency = activePocket.currency,
                    status = activePocket.budgetStatus,
                    isDark = isDark,
                    onHeroSurface = true,
                    labelPrefix = budgetPrefix,
                    barHeight = 7.dp
                )
            }

            // Slim horizontally scrollable Wallet filter bar (clean icon-free chips, long-press to edit, compact "+" at end)
            if (activePocket != null && state.showWalletBreakdown) {
                val haptics = LocalHapticFeedback.current
                val editWalletLabel = stringResource(R.string.dialog_edit_wallet_title)
                val addWalletLabel = stringResource(R.string.action_add_wallet)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.activePocketWallets.isEmpty()) {
                        Surface(
                            onClick = onAddWalletClick,
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wallet_filter_add_button")
                        ) {
                            Text(
                                text = "+ $addWalletLabel",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    } else {
                        val allSelected = state.selectedWalletId == null
                        Surface(
                            onClick = { onSelectWalletFilter(null) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (allSelected) Color.White else Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (allSelected) Color.White else Color.White.copy(alpha = 0.28f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wallet_filter_all")
                        ) {
                            Text(
                                text = stringResource(R.string.label_all_wallets),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (allSelected) EmeraldDeep else Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        state.activePocketWallets.forEach { ws ->
                            val isSelected = state.selectedWalletId == ws.wallet.id
                            val dotColor = WalletColorPalette.parseColor(ws.wallet.colorHex)
                            val pct = (ws.periodPercentage * 100f).roundToInt()

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.28f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .combinedClickable(
                                        onClick = { onSelectWalletFilter(ws.wallet.id) },
                                        onLongClickLabel = editWalletLabel,
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onEditWallet(ws.wallet)
                                        }
                                    )
                                    .testTag("wallet_filter_${ws.wallet.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = "${ws.wallet.name} $pct%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) EmeraldDeep else Color.White.copy(alpha = 0.92f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Compact "+" chip at the end to create a new Wallet
                        Surface(
                            onClick = onAddWalletClick,
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { contentDescription = addWalletLabel }
                                .testTag("wallet_filter_add_button")
                        ) {
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White.copy(alpha = 0.95f),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Wallet share progress bar (shown only when a specific Wallet chip is selected)
            val focusedWallet = state.selectedWallet
            if (activePocket != null && state.showWalletBreakdown && focusedWallet != null) {
                val walletColor = WalletColorPalette.parseColor(focusedWallet.wallet.colorHex)
                val sharePct = (focusedWallet.periodPercentage * 100f).roundToInt().coerceIn(0, 100)
                val shareFraction = focusedWallet.periodPercentage.coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_share_progress_bar"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.label_wallet_share_of_pocket,
                            focusedWallet.wallet.name,
                            sharePct
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        if (shareFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(shareFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(walletColor)
                            )
                        }
                    }
                }
            }

            // Slim Category Breakdown bar & interactive drill-down category pills (all categories)
            if (state.categoryBreakdown.isNotEmpty() && state.showCategoryBreakdown) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .semantics {
                                contentDescription = "Category spending distribution bar"
                            },
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        state.categoryBreakdown.forEach { item ->
                            Box(
                                modifier = Modifier
                                    .weight(item.percentage.coerceAtLeast(0.04f))
                                    .fillMaxHeight()
                                    .background(item.category.accentColor())
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.categoryBreakdown.forEach { item ->
                            val budgetStatus = state.activeCategoryBudgetStatuses[item.category]?.healthStatus
                            val chipContainer = when (budgetStatus) {
                                BudgetHealthStatus.OVER_BUDGET -> Color(0xFFDC2626).copy(alpha = 0.28f)
                                BudgetHealthStatus.WARNING -> Color(0xFFF59E0B).copy(alpha = 0.24f)
                                else -> Color.White.copy(alpha = 0.15f)
                            }
                            val chipBorder = when (budgetStatus) {
                                BudgetHealthStatus.OVER_BUDGET -> Color(0xFFF87171).copy(alpha = 0.88f)
                                BudgetHealthStatus.WARNING -> Color(0xFFFBBF24).copy(alpha = 0.85f)
                                else -> Color.White.copy(alpha = 0.24f)
                            }
                            val dotTint = when (budgetStatus) {
                                BudgetHealthStatus.OVER_BUDGET -> Color(0xFFF87171)
                                BudgetHealthStatus.WARNING -> Color(0xFFFBBF24)
                                else -> item.category.accentColor()
                            }
                            Surface(
                                onClick = { onCategoryClick(item.category) },
                                shape = RoundedCornerShape(999.dp),
                                color = chipContainer,
                                border = BorderStroke(if (budgetStatus == BudgetHealthStatus.WARNING || budgetStatus == BudgetHealthStatus.OVER_BUDGET) 1.2.dp else 1.dp, chipBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("category_breakdown_chip_${item.category.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 8.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(dotTint)
                                    )
                                    Text(
                                        text = "${stringResource(item.category.labelRes)} ${(item.percentage * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = Color.White.copy(alpha = 0.94f),
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(13.dp)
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

@Composable
private fun CircularActionRow(
    onUpload: () -> Unit,
    onTakePhoto: () -> Unit,
    onPaste: () -> Unit,
    onManualEntry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top
    ) {
        DashboardCircularAction(
            label = stringResource(R.string.action_upload_photo),
            icon = Icons.Outlined.UploadFile,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            border = null,
            testTag = "upload_photo_button",
            onClick = onUpload
        )
        DashboardCircularAction(
            label = stringResource(R.string.action_take_photo),
            icon = Icons.Outlined.CameraAlt,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            border = null,
            testTag = "take_photo_button",
            onClick = onTakePhoto
        )
        DashboardCircularAction(
            label = stringResource(R.string.action_paste_clipboard),
            icon = Icons.Outlined.ContentPaste,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            testTag = "paste_clipboard_button",
            onClick = onPaste
        )
        DashboardCircularAction(
            label = stringResource(R.string.action_manual_short),
            icon = Icons.Outlined.Add,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            testTag = "manual_entry_button",
            onClick = onManualEntry
        )
    }
}

@Composable
private fun DashboardCircularAction(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    border: BorderStroke?,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = containerColor,
            border = border,
            modifier = Modifier
                .size(50.dp)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun CollapsibleHistoryControls(
    totalCount: Int,
    searchQuery: String,
    selectedCategory: ExpenseCategory?,
    expanded: Boolean,
    isSelectionMode: Boolean,
    onToggleSelectionMode: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (ExpenseCategory?) -> Unit,
    onClearFilters: () -> Unit
) {
    val hasActiveFilters = searchQuery.isNotBlank() || selectedCategory != null

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = totalCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasActiveFilters) {
                    TextButton(
                        onClick = onClearFilters,
                        modifier = Modifier.testTag("clear_filters_inline_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_clear_filters),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (totalCount > 0 || isSelectionMode) {
                    TextButton(
                        onClick = onToggleSelectionMode,
                        modifier = Modifier.testTag("history_select_mode_button")
                    ) {
                        Text(
                            text = stringResource(
                                if (isSelectionMode) R.string.action_done else R.string.action_select
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier.testTag("toggle_search_button")
                ) {
                    Box {
                        Icon(
                            imageVector = if (expanded) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = if (expanded) "Close search" else "Search & filter expenses",
                            tint = if (expanded || hasActiveFilters) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (hasActiveFilters && !expanded) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.search_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text(stringResource(R.string.filter_all)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("filter_chip_all")
                    )

                    ExpenseCategory.entries.forEach { category ->
                        val selected = selectedCategory == category
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(category) },
                            label = { Text(stringResource(category.labelRes)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("filter_chip_${category.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardDateGroupHeader(group: DailyExpenseGroup) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("date_group_header_${group.date}"),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = DateUtils.formatFullDate(group.date),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (group.incomePrimary > 0.0 || group.otherIncomeCurrencyTotals.isNotEmpty()) {
                    val isDark = isSystemInDarkTheme()
                    val incText = buildString {
                        append("+ ")
                        append(CurrencyUtils.formatAmount(group.incomePrimary, group.primaryCurrency))
                        if (group.otherIncomeCurrencyTotals.isNotEmpty()) {
                            append(" • ")
                            append(
                                group.otherIncomeCurrencyTotals.joinToString(" • ") {
                                    CurrencyUtils.formatAmount(it.total, it.currency)
                                }
                            )
                        }
                    }
                    Surface(
                        color = if (isDark) Color(0xFF0A3828) else Color(0xFFD1FAE5),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = incText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    val subtotalText = buildString {
                        append(CurrencyUtils.formatAmount(group.subtotalPrimary, group.primaryCurrency))
                        if (group.otherCurrencyTotals.isNotEmpty()) {
                            append(" + ")
                            append(
                                group.otherCurrencyTotals.joinToString(" • ") {
                                    CurrencyUtils.formatAmount(it.total, it.currency)
                                }
                            )
                        }
                    }
                    Text(
                        text = subtotalText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BulkSelectionActionBar(
    selectedCount: Int,
    allVisibleSelected: Boolean,
    hasVisibleItems: Boolean,
    onToggleSelectAll: () -> Unit,
    onBulkEdit: () -> Unit,
    onDeleteSelected: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("bulk_selection_action_bar"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("bulk_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.label_selected_count, selectedCount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleSelectAll,
                    enabled = hasVisibleItems,
                    modifier = Modifier.testTag("bulk_select_all_button")
                ) {
                    Icon(
                        imageVector = if (allVisibleSelected) Icons.Outlined.CheckBox else Icons.Outlined.SelectAll,
                        contentDescription = stringResource(
                            if (allVisibleSelected) R.string.action_deselect_all else R.string.action_select_all
                        ),
                        tint = if (allVisibleSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onBulkEdit,
                    enabled = selectedCount > 0,
                    modifier = Modifier.testTag("bulk_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.action_bulk_edit),
                        tint = if (selectedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onDeleteSelected,
                    enabled = selectedCount > 0,
                    modifier = Modifier.testTag("bulk_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete_selected),
                        tint = if (selectedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
