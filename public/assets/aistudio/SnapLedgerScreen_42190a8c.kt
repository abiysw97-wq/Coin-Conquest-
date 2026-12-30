package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.AppLanguage
import com.example.util.ApiKeyUtils
import kotlinx.coroutines.launch
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.ui.components.ApiKeySettingsDialog
import com.example.ui.components.BatchFolderPickerDialog
import com.example.ui.components.BatchReviewDialog
import com.example.ui.components.BulkDeleteConfirmDialog
import com.example.ui.components.BulkEditDialog
import com.example.ui.components.CategoryDrillDownSheet
import com.example.ui.components.CreateEditPocketDialog
import com.example.ui.components.CreateEditWalletDialog
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.DeletePocketDialog
import com.example.ui.components.DeleteWalletDialog
import com.example.ui.components.ExpenseFormSheet
import com.example.ui.components.HistoryImportDialog
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.ManageWalletsSheet
import com.example.ui.components.MonthlyStartDayDialog
import com.example.ui.components.PocketSwitcherSheet
import com.example.ui.components.ReceiptViewerDialog
import com.example.ui.components.SingleScreenDashboard
import com.example.util.DateUtils
import com.example.util.ImageStorageUtils
import com.example.util.PdfReportExporter
import com.example.util.XlsxExporter
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnapLedgerScreen(
    viewModel: ExpenseViewModel,
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    sharedImageUris: List<Uri> = emptyList(),
    onSharedImagesConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var showPeriodDatePicker by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showMonthlyStartDayDialog by remember { mutableStateOf(false) }
    var drillDownCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var lastOfferedClipboardKey by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val multiImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.queueIncomingImages(
                context = context,
                rawUris = uris,
                copyToCache = true,
                fromExternalShare = false
            )
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        pendingCaptureUri = null
        if (success && uri != null) {
            viewModel.processImageUri(
                context = context,
                rawUri = uri,
                targetPocket = state.activePocketName ?: state.primaryPocketName,
                copyToCache = false
            )
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = ImageStorageUtils.createTempCaptureUri(context)
            pendingCaptureUri = uri
            takePictureLauncher.launch(uri)
        } else {
            viewModel.notifyMessage(context.getString(R.string.msg_camera_denied))
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.previewHistoryImport(context, uri)
        }
    }

    val launchCamera: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = ImageStorageUtils.createTempCaptureUri(context)
            pendingCaptureUri = uri
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val launchUpload: () -> Unit = {
        multiImagePickerLauncher.launch("image/*")
    }

    val handlePasteFromClipboard: () -> Unit = {
        val clipUri = ImageStorageUtils.extractClipboardImageUri(context)
        if (clipUri != null) {
            viewModel.processImageUri(
                context = context,
                rawUri = clipUri,
                targetPocket = state.activePocketName ?: state.primaryPocketName,
                copyToCache = true
            )
        } else {
            viewModel.notifyMessage(context.getString(R.string.msg_clipboard_no_image))
        }
    }

    val shareExcelFile: (File, String) -> Unit = { file, subject ->
        val uri = ImageStorageUtils.getFileProviderUri(context, file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = XlsxExporter.XLSX_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, context.getString(R.string.action_export_excel))
        runCatching { context.startActivity(chooser) }
            .onFailure {
                viewModel.notifyMessage(context.getString(R.string.msg_no_share_app))
            }
    }

    val sharePdfFile: (File, String) -> Unit = { file, subject ->
        val uri = ImageStorageUtils.getFileProviderUri(context, file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = PdfReportExporter.PDF_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, context.getString(R.string.action_export_pocket_pdf))
        runCatching { context.startActivity(chooser) }
            .onFailure {
                viewModel.notifyMessage(context.getString(R.string.msg_no_pdf_app))
            }
    }

    val launchImportCsv: () -> Unit = {
        importCsvLauncher.launch(
            arrayOf(
                "text/*",
                "application/csv",
                "application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/octet-stream"
            )
        )
    }

    LaunchedEffect(sharedImageUris) {
        if (sharedImageUris.isNotEmpty()) {
            viewModel.queueIncomingImages(
                context = context,
                rawUris = sharedImageUris,
                copyToCache = true,
                fromExternalShare = true
            )
            onSharedImagesConsumed()
        }
    }

    BackHandler(enabled = state.isSelectionMode) {
        viewModel.clearSelection()
    }

    LaunchedEffect(context) {
        viewModel.messages.collect { msg ->
            when (msg) {
                is UiMessage.Text -> {
                    val hasUndo = msg.undoExpense != null || msg.undoExpenses.isNotEmpty()
                    val result = snackbarHostState.showSnackbar(
                        message = msg.message,
                        actionLabel = if (hasUndo) context.getString(R.string.action_undo) else null,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        when {
                            msg.undoExpense != null -> viewModel.undoDelete(msg.undoExpense)
                            msg.undoExpenses.isNotEmpty() -> viewModel.undoDeleteBatch(msg.undoExpenses)
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, state.hasApiKey, state.showApiKeyDialog) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !state.hasApiKey && !state.showApiKeyDialog) {
                val detected = ApiKeyUtils.readClipboardApiKey(context)
                if (detected != null && detected != lastOfferedClipboardKey) {
                    lastOfferedClipboardKey = detected
                    coroutineScope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(R.string.label_clipboard_key_detected),
                            actionLabel = context.getString(R.string.action_use_detected_key),
                            duration = SnackbarDuration.Long
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.saveApiSettings(context, detected, state.savedModelName)
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (
                    event.type == KeyEventType.KeyDown &&
                    event.nativeKeyEvent.isCtrlPressed &&
                    event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_V
                ) {
                    handlePasteFromClipboard()
                    true
                } else {
                    false
                }
            },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        SingleScreenDashboard(
            state = state,
            onOpenPocketSwitcher = viewModel::openPocketSwitcher,
            onApiKeyClick = { viewModel.openApiKeyDialog() },
            onExportExcel = {
                val activeName = state.activePocketName
                val scopeLabel = activeName ?: "All Pockets"
                viewModel.exportExcel(
                    context = context,
                    pocketName = activeName,
                    entirePocket = false
                ) { file ->
                    shareExcelFile(file, "SnapLedger - $scopeLabel (${state.periodLabel})")
                }
            },
            onExportAllDatesExcel = {
                val activeName = state.activePocketName
                val scopeLabel = activeName ?: "All Pockets"
                viewModel.exportExcel(
                    context = context,
                    pocketName = activeName,
                    entirePocket = true
                ) { file ->
                    shareExcelFile(file, "SnapLedger - $scopeLabel")
                }
            },
            onExportPdf = {
                val scopeLabel = state.activePocketName ?: "All Pockets"
                viewModel.exportPdf(context = context) { file ->
                    sharePdfFile(file, "SnapLedger PDF - $scopeLabel (${state.periodLabel})")
                }
            },
            onEditActivePocket = viewModel::openEditPocketDialog,
            onCreatePocket = viewModel::openCreatePocketDialog,
            onDeleteActivePocket = viewModel::requestDeletePocket,
            onImportCsv = launchImportCsv,
            onOpenLanguagePicker = { showLanguageDialog = true },
            onOpenMonthlyStartDay = { showMonthlyStartDayDialog = true },
            onOpenManageWallets = viewModel::openManageWallets,
            onSelectWalletFilter = viewModel::selectWalletFilter,
            onEditWallet = viewModel::openEditWalletDialog,
            onAddWalletForActivePocket = {
                viewModel.openCreateWalletDialog(state.activePocket?.name ?: state.primaryPocketName)
            },
            onToggleWalletBreakdown = viewModel::setShowWalletBreakdown,
            onToggleCategoryBreakdown = viewModel::setShowCategoryBreakdown,
            onToggleIncomeSummary = viewModel::setShowIncomeSummary,
            onToggleHeadlineMode = viewModel::toggleHeadlineMode,
            onCategoryBreakdownClick = { drillDownCategory = it },
            onSelectTimeframe = viewModel::selectTimeframeMode,
            onPreviousPeriod = { viewModel.shiftPeriod(-1) },
            onNextPeriod = { viewModel.shiftPeriod(1) },
            onOpenDatePicker = { showPeriodDatePicker = true },
            onUpload = launchUpload,
            onTakePhoto = launchCamera,
            onPaste = handlePasteFromClipboard,
            onManualEntry = viewModel::openManualEntry,
            onDismissScanError = viewModel::dismissScanError,
            onCancelBatch = viewModel::cancelBatchScan,
            onSearchChange = viewModel::onSearchQueryChange,
            onSelectCategory = viewModel::onSelectCategory,
            onClearFilters = viewModel::clearFilters,
            onExpenseClick = { expense ->
                if (state.isSelectionMode) {
                    viewModel.toggleExpenseSelection(expense.id)
                } else {
                    viewModel.openEditExpense(expense)
                }
            },
            onExpenseLongClick = { expense ->
                viewModel.enterSelectionMode(expense.id)
            },
            onExpenseDelete = viewModel::requestDelete,
            onEnterSelectionMode = { viewModel.enterSelectionMode(null) },
            onToggleSelectAll = viewModel::toggleSelectAllVisible,
            onClearSelection = viewModel::clearSelection,
            onOpenBulkEdit = viewModel::openBulkEditDialog,
            onRequestBulkDelete = viewModel::requestBulkDelete,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }

    if (state.showPocketSwitcherSheet) {
        PocketSwitcherSheet(
            pockets = state.pockets,
            activePocketName = state.activePocketName,
            selectedMonth = state.selectedMonth,
            monthlyStartDay = state.monthlyStartDay,
            overallPrimaryCurrency = state.overallPrimaryCurrency,
            overallTotalPrimary = state.overallTotalPrimary,
            overallOtherCurrencyTotals = state.overallOtherCurrencyTotals,
            overallTransactionCount = state.overallTransactionCount,
            walletsByPocket = state.walletsByPocket,
            onSelectPocket = viewModel::selectPocket,
            onEditPocket = viewModel::openEditPocketDialog,
            onManageWallets = viewModel::openManageWallets,
            onAddPocketClick = viewModel::openCreatePocketDialog,
            onDismiss = viewModel::dismissPocketSwitcher
        )
    }

    if (showPeriodDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.isoToUtcMillis(state.selectedDate)
        )
        DatePickerDialog(
            onDismissRequest = { showPeriodDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            viewModel.jumpToDate(DateUtils.utcMillisToIso(millis))
                        }
                        showPeriodDatePicker = false
                    },
                    modifier = Modifier.testTag("period_date_picker_confirm")
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPeriodDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    val pendingShareUris = state.pendingShareUris
    if (!pendingShareUris.isNullOrEmpty()) {
        BatchFolderPickerDialog(
            receiptCount = pendingShareUris.size,
            availableFolders = state.availableFolders,
            initialFolder = state.activePocketName ?: state.primaryPocketName,
            onCreateFolder = viewModel::createQuickPocket,
            onConfirmScan = { targetPocket ->
                viewModel.confirmSharePocketPicker(context, pendingShareUris, targetPocket)
            },
            onDismiss = viewModel::dismissSharePocketPicker
        )
    }

    val batchReview = state.batchReview
    if (batchReview != null) {
        BatchReviewDialog(
            reviewState = batchReview,
            availableFolders = state.availableFolders,
            pockets = state.pockets,
            walletsByPocket = state.walletsByPocket,
            exchangeRates = state.exchangeRates,
            onChangeTargetFolder = viewModel::updateBatchTargetFolder,
            onUpdateItem = viewModel::updateBatchItem,
            onRemoveItem = viewModel::removeBatchItem,
            onViewReceiptPhoto = { draft ->
                viewModel.openDraftReceiptViewer(
                    previewUri = draft.previewUri,
                    merchant = draft.merchant,
                    amountInput = draft.amountInput,
                    currency = draft.currency,
                    date = draft.date,
                    category = draft.category,
                    notes = draft.notes,
                    folder = draft.folder,
                    walletId = draft.walletId,
                    isIncome = draft.isIncome
                )
            },
            onAddNewPocketForHeader = viewModel::openCreatePocketForBatchHeader,
            onAddNewPocketForItem = viewModel::openCreatePocketForBatchItem,
            onAddNewWalletForItem = viewModel::openCreateWalletForBatchItem,
            onSaveAll = { viewModel.saveBatchReview(context) },
            onDismiss = viewModel::dismissBatchReview
        )
    }

    val form = state.formState
    if (form != null) {
        val editingExpense = if (form.editingId > 0L) {
            state.allExpenses.firstOrNull { it.id == form.editingId }
        } else null
        ExpenseFormSheet(
            formState = form,
            availableFolders = state.availableFolders,
            pockets = state.pockets,
            walletsByPocket = state.walletsByPocket,
            exchangeRates = state.exchangeRates,
            onViewReceiptPhoto = form.previewUri?.let { previewUri ->
                {
                    if (editingExpense != null) {
                        viewModel.openReceiptViewer(editingExpense)
                    } else {
                        viewModel.openDraftReceiptViewer(
                            previewUri = previewUri,
                            merchant = form.merchant,
                            amountInput = form.amountInput,
                            currency = form.currency,
                            date = form.date,
                            category = form.category,
                            notes = form.notes,
                            folder = form.folder,
                            walletId = form.walletId,
                            isIncome = form.isIncome
                        )
                    }
                }
            },
            onAddNewPocket = viewModel::openCreatePocketForForm,
            onAddNewWallet = viewModel::openCreateWalletForForm,
            onUpdate = viewModel::updateForm,
            onSave = { viewModel.saveForm(context) },
            onDismiss = viewModel::dismissForm
        )
    }

    val pocketDialog = state.pocketDialog
    if (pocketDialog != null) {
        CreateEditPocketDialog(
            dialogState = pocketDialog,
            existingPocketNames = state.availableFolders,
            onSave = { name, iconId, colorId, currency, monthlyBudget ->
                viewModel.savePocket(
                    rawName = name,
                    iconId = iconId,
                    colorId = colorId,
                    currency = currency,
                    monthlyBudget = monthlyBudget,
                    editingOriginalName = pocketDialog.editingPocketName
                )
            },
            onDismiss = viewModel::dismissPocketDialog
        )
    }

    val pendingDeletePocket = state.pendingDeletePocket
    if (pendingDeletePocket != null) {
        val moveTargetName = state.availableFolders
            .firstOrNull { !it.equals(pendingDeletePocket.name, ignoreCase = true) }
            ?: Expense.DEFAULT_FOLDER
        DeletePocketDialog(
            pocket = pendingDeletePocket,
            moveTargetName = moveTargetName,
            onMoveToPersonalAndDelete = { viewModel.confirmDeletePocket(moveExpensesToFallback = true) },
            onDeleteWithExpenses = { viewModel.confirmDeletePocket(moveExpensesToFallback = false) },
            onDismiss = viewModel::cancelDeletePocket
        )
    }

    val viewingExpense = state.viewingExpense
    if (viewingExpense != null) {
        val openedFromEditSheet = state.formState != null
        ReceiptViewerDialog(
            expense = viewingExpense,
            assignedWallet = viewingExpense.walletId?.let { state.walletMap[it] },
            onEdit = {
                if (openedFromEditSheet) {
                    viewModel.dismissReceiptViewer()
                } else {
                    viewModel.openEditExpense(viewingExpense)
                }
            },
            onDelete = {
                viewModel.dismissReceiptViewer()
                viewModel.dismissForm()
                viewModel.requestDelete(viewingExpense)
            },
            onDismiss = viewModel::dismissReceiptViewer
        )
    }

    val viewingPreviewReceipt = state.viewingPreviewReceipt
    if (viewingPreviewReceipt != null) {
        ReceiptViewerDialog(
            expense = viewingPreviewReceipt.expense,
            assignedWallet = viewingPreviewReceipt.expense.walletId?.let { state.walletMap[it] },
            previewUri = viewingPreviewReceipt.previewUri,
            isReviewPreview = true,
            onEdit = viewModel::dismissDraftReceiptViewer,
            onDelete = viewModel::dismissDraftReceiptViewer,
            onDismiss = viewModel::dismissDraftReceiptViewer
        )
    }

    val pendingDelete = state.pendingDelete
    if (pendingDelete != null) {
        DeleteConfirmDialog(
            expense = pendingDelete,
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete
        )
    }

    if (state.showApiKeyDialog) {
        ApiKeySettingsDialog(
            initialKey = state.savedApiKey,
            initialModel = state.savedModelName,
            promptMessage = state.apiKeyPromptMessage,
            preferOfflineMode = state.preferOfflineMode,
            onTogglePreferOffline = { preferOffline ->
                viewModel.setPreferOfflineMode(context, preferOffline)
            },
            onSave = { key, model -> viewModel.saveApiSettings(context, key, model) },
            onClear = viewModel::clearApiKey,
            onScanOffline = if (state.hasPendingScanForOnboarding) {
                { viewModel.scanPendingOffline(context) }
            } else null,
            onDismiss = viewModel::dismissApiKeyDialog
        )
    }

    val historyImportPreview = state.historyImportPreview
    if (historyImportPreview != null) {
        HistoryImportDialog(
            preview = historyImportPreview,
            availableFolders = state.availableFolders,
            onSelectPocket = viewModel::updateImportPocket,
            onConfirmImport = { viewModel.confirmHistoryImport(context) },
            onDismiss = viewModel::dismissHistoryImport
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentLanguage = currentLanguage,
            onSelectLanguage = { selected ->
                showLanguageDialog = false
                onSelectLanguage(selected)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showMonthlyStartDayDialog) {
        MonthlyStartDayDialog(
            currentStartDay = state.monthlyStartDay,
            referenceDateIso = state.selectedDate,
            onSave = { selectedDay ->
                showMonthlyStartDayDialog = false
                viewModel.setMonthlyStartDay(selectedDay)
                viewModel.notifyMessage(
                    context.getString(R.string.msg_monthly_start_day_updated, selectedDay)
                )
            },
            onDismiss = { showMonthlyStartDayDialog = false }
        )
    }

    val manageWallets = state.manageWalletsState
    if (manageWallets != null) {
        ManageWalletsSheet(
            pockets = state.pockets,
            selectedPocketName = manageWallets.selectedPocketName,
            walletsByPocket = state.walletsByPocket,
            allExpenses = state.allExpenses,
            selectedMonth = state.selectedMonth,
            monthlyStartDay = state.monthlyStartDay,
            onSelectPocket = viewModel::selectManageWalletsPocket,
            onAddWallet = viewModel::openCreateWalletDialog,
            onEditWallet = viewModel::openEditWalletDialog,
            onDeleteWallet = viewModel::requestDeleteWallet,
            onDismiss = viewModel::dismissManageWallets
        )
    }

    val walletDialog = state.walletDialog
    if (walletDialog != null) {
        val parentCurrency = state.pockets
            .firstOrNull { it.name.equals(walletDialog.pocketName, ignoreCase = true) }
            ?.currency ?: "IDR"
        val editingWallet = walletDialog.editingWalletId?.let { targetId ->
            state.allWallets.firstOrNull { it.id == targetId }
        }
        CreateEditWalletDialog(
            dialogState = walletDialog,
            pocketCurrency = parentCurrency,
            onSave = { name, monthlyBudget, colorHex ->
                viewModel.saveWallet(
                    pocketName = walletDialog.pocketName,
                    rawName = name,
                    monthlyBudget = monthlyBudget,
                    colorHex = colorHex,
                    editingWalletId = walletDialog.editingWalletId
                )
            },
            onDelete = editingWallet?.let { target ->
                {
                    viewModel.dismissWalletDialog()
                    viewModel.requestDeleteWallet(target)
                }
            },
            onDismiss = viewModel::dismissWalletDialog
        )
    }

    val pendingDeleteWallet = state.pendingDeleteWallet
    if (pendingDeleteWallet != null) {
        DeleteWalletDialog(
            wallet = pendingDeleteWallet,
            onConfirm = viewModel::confirmDeleteWallet,
            onDismiss = viewModel::cancelDeleteWallet
        )
    }

    if (state.showBulkEditDialog && state.selectedExpenseIds.isNotEmpty()) {
        BulkEditDialog(
            selectedCount = state.selectedExpenseIds.size,
            availableFolders = state.availableFolders,
            activePocketName = state.activePocketName,
            walletsByPocket = state.walletsByPocket,
            onDismiss = viewModel::dismissBulkEditDialog,
            onApply = { newFolder, updateWallet, newWalletId, newCategory ->
                viewModel.applyBulkEdit(
                    context = context,
                    newFolder = newFolder,
                    updateWallet = updateWallet,
                    newWalletId = newWalletId,
                    newCategory = newCategory
                )
            }
        )
    }

    if (state.pendingBulkDeleteExpenses.isNotEmpty()) {
        BulkDeleteConfirmDialog(
            count = state.pendingBulkDeleteExpenses.size,
            onDismiss = viewModel::cancelBulkDelete,
            onConfirm = { viewModel.confirmBulkDelete(context) }
        )
    }

    val activeDrillDownCategory = drillDownCategory
    if (activeDrillDownCategory != null) {
        val baseScope = state.activePocket?.name ?: stringResource(R.string.label_all_pockets)
        val scopeLabel = state.selectedWallet?.let { "$baseScope • ${it.wallet.name}" } ?: baseScope
        val cycleLabel = if (state.monthlyStartDay > 1) {
            DateUtils.formatMonthCycleTitle(state.selectedMonth, state.monthlyStartDay)
        } else {
            DateUtils.formatMonthTitle(state.selectedMonth)
        }
        CategoryDrillDownSheet(
            category = activeDrillDownCategory,
            periodExpenses = state.periodExpenses,
            scopeLabel = scopeLabel,
            periodLabel = state.periodLabel,
            primaryCurrency = state.primaryCurrency,
            showFolderBadge = state.activePocket == null,
            walletMap = state.walletMap,
            budgetStatus = state.activeCategoryBudgetStatuses[activeDrillDownCategory],
            cycleLabel = cycleLabel,
            onSaveBudget = { limit ->
                viewModel.setCategoryBudget(state.activePocket?.name, activeDrillDownCategory, limit)
            },
            onExpenseClick = viewModel::openEditExpense,
            onDismiss = { drillDownCategory = null }
        )
    }
}
