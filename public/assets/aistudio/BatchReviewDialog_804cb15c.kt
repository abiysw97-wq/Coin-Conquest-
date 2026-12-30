package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ExpenseCategory
import com.example.data.model.PocketSummary
import com.example.data.model.Wallet
import com.example.data.model.WalletColorPalette
import com.example.ui.BatchReceiptDraft
import com.example.ui.BatchReviewState
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldOnContainerDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldPrimaryDark
import com.example.ui.theme.JetBrainsMono
import com.example.util.CurrencyUtils
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchReviewDialog(
    reviewState: BatchReviewState,
    availableFolders: List<String>,
    pockets: List<PocketSummary> = emptyList(),
    walletsByPocket: Map<String, List<Wallet>> = emptyMap(),
    exchangeRates: Map<String, Double> = emptyMap(),
    onChangeTargetFolder: (String) -> Unit,
    onUpdateItem: (String, (BatchReceiptDraft) -> BatchReceiptDraft) -> Unit,
    onRemoveItem: (String) -> Unit,
    onViewReceiptPhoto: (BatchReceiptDraft) -> Unit = {},
    onAddNewPocketForHeader: () -> Unit = {},
    onAddNewPocketForItem: (String) -> Unit = {},
    onAddNewWalletForItem: (String, String) -> Unit = { _, _ -> },
    onSaveAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    var folderMenuExpanded by remember { mutableStateOf(false) }
    var datePickerItemId by remember { mutableStateOf<String?>(null) }
    val selectedPocket = pockets.firstOrNull { it.name.equals(reviewState.targetFolder, ignoreCase = true) }

    Dialog(
        onDismissRequest = { if (!reviewState.isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("batch_review_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                enabled = !reviewState.isSaving,
                                modifier = Modifier.testTag("batch_review_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Close batch review"
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.batch_review_title, reviewState.items.size),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.batch_review_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Box {
                            val pillBg = selectedPocket?.color?.containerColor(isDark)
                                ?: MaterialTheme.colorScheme.primaryContainer
                            val pillTint = selectedPocket?.color?.iconTint(isDark)
                                ?: MaterialTheme.colorScheme.onPrimaryContainer
                            val pillIcon = selectedPocket?.icon?.icon ?: Icons.Outlined.FolderOpen

                            Surface(
                                onClick = { folderMenuExpanded = true },
                                color = pillBg,
                                border = BorderStroke(1.dp, pillTint.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("batch_review_folder_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.label_pocket_prefix),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = pillTint.copy(alpha = 0.8f)
                                    )
                                    Icon(
                                        imageVector = pillIcon,
                                        contentDescription = null,
                                        tint = pillTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = reviewState.targetFolder,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                        color = pillTint,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = "Change Pocket",
                                        tint = pillTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = folderMenuExpanded,
                                onDismissRequest = { folderMenuExpanded = false }
                            ) {
                                if (pockets.isNotEmpty()) {
                                    pockets.forEach { pocket ->
                                        val isSelected = reviewState.targetFolder.equals(pocket.name, ignoreCase = true)
                                        val tint = pocket.color.iconTint(isDark)
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(pocket.name)
                                                    Text(
                                                        text = pocket.currency,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            },
                                            leadingIcon = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .background(pocket.color.containerColor(isDark)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = pocket.icon.icon,
                                                        contentDescription = null,
                                                        tint = tint,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            },
                                            trailingIcon = if (isSelected) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Check,
                                                        contentDescription = "Selected",
                                                        tint = tint,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            } else null,
                                            onClick = {
                                                onChangeTargetFolder(pocket.name)
                                                folderMenuExpanded = false
                                            }
                                        )
                                    }
                                } else {
                                    availableFolders.forEach { folder ->
                                        DropdownMenuItem(
                                            text = { Text(folder) },
                                            onClick = {
                                                onChangeTargetFolder(folder)
                                                folderMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.action_new_pocket_inline),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    onClick = {
                                        folderMenuExpanded = false
                                        onAddNewPocketForHeader()
                                    },
                                    modifier = Modifier.testTag("batch_header_new_pocket_menu_item")
                                )
                            }
                        }
                    }
                }

                // Scrollable editable items
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(
                        items = reviewState.items,
                        key = { _, item -> item.id }
                    ) { index, item ->
                        BatchReviewItemCard(
                            index = index + 1,
                            item = item,
                            availableFolders = availableFolders,
                            pockets = pockets,
                            walletsByPocket = walletsByPocket,
                            exchangeRates = exchangeRates,
                            enabled = !reviewState.isSaving,
                            onUpdate = { transform -> onUpdateItem(item.id, transform) },
                            onPickDate = { datePickerItemId = item.id },
                            onViewPhoto = { onViewReceiptPhoto(item) },
                            onAddNewPocket = { onAddNewPocketForItem(item.id) },
                            onAddNewWallet = { onAddNewWalletForItem(item.id, item.folder) },
                            onRemove = { onRemoveItem(item.id) }
                        )
                    }
                }

                // Bottom Save All bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !reviewState.isSaving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("batch_cancel_button")
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Button(
                            onClick = onSaveAll,
                            enabled = !reviewState.isSaving && reviewState.items.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("batch_save_all_button")
                        ) {
                            if (reviewState.isSaving) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.batch_saving_label))
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.action_save_all_count, reviewState.items.size))
                            }
                        }
                    }
                }
            }
        }
    }

    val activeDateItem = datePickerItemId?.let { targetId ->
        reviewState.items.firstOrNull { it.id == targetId }
    }
    if (activeDateItem != null) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.isoToUtcMillis(activeDateItem.date)
        )
        DatePickerDialog(
            onDismissRequest = { datePickerItemId = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val iso = DateUtils.utcMillisToIso(millis)
                            onUpdateItem(activeDateItem.id) { it.copy(date = iso, dateError = null) }
                        }
                        datePickerItemId = null
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerItemId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchReviewItemCard(
    index: Int,
    item: BatchReceiptDraft,
    availableFolders: List<String>,
    pockets: List<PocketSummary>,
    walletsByPocket: Map<String, List<Wallet>>,
    exchangeRates: Map<String, Double>,
    enabled: Boolean,
    onUpdate: ((BatchReceiptDraft) -> BatchReceiptDraft) -> Unit,
    onPickDate: () -> Unit,
    onViewPhoto: () -> Unit,
    onAddNewPocket: () -> Unit,
    onAddNewWallet: () -> Unit,
    onRemove: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val parsedAmountPreview = remember(item.amountInput, item.currency) {
        val parsed = CurrencyUtils.parseAmount(item.amountInput)
        if (parsed != null && item.amountInput.isNotBlank()) {
            CurrencyUtils.formatAmount(parsed, item.currency)
        } else {
            null
        }
    }

    var currencyExpanded by remember { mutableStateOf(false) }
    var pocketExpanded by remember { mutableStateOf(false) }
    var walletExpanded by remember { mutableStateOf(false) }
    val itemPocket = pockets.firstOrNull { it.name.equals(item.folder, ignoreCase = true) }
    val pocketWallets = remember(walletsByPocket, item.folder) {
        walletsByPocket[item.folder.trim().lowercase()].orEmpty()
    }
    val selectedWallet = remember(pocketWallets, item.walletId) {
        item.walletId?.let { id -> pocketWallets.firstOrNull { it.id == id } }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_item_card_$index"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (item.merchantError != null || item.amountError != null || item.dateError != null) 1.5.dp else 1.dp,
            color = if (item.merchantError != null || item.amountError != null || item.dateError != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top row: thumbnail + header + remove
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled, onClick = onViewPhoto)
                        .testTag("batch_item_thumbnail_$index")
                ) {
                    AsyncImage(
                        model = item.previewUri,
                        contentDescription = stringResource(R.string.cd_view_receipt_zoom, index),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ZoomIn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_receipt_number, index),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (item.scanError != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = item.scanError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else if (parsedAmountPreview != null) {
                        Text(
                            text = if (item.isIncome) "+ $parsedAmountPreview" else parsedAmountPreview,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = if (item.isIncome) {
                                if (isDark) EmeraldPrimaryDark else EmeraldPrimary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }

                IconButton(
                    onClick = onRemove,
                    enabled = enabled,
                    modifier = Modifier.testTag("batch_remove_item_$index")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Per-item Expense / Income toggle
            val incomeSelected = item.isIncome
            val incomeActiveBg = if (isDark) EmeraldContainerDark else EmeraldContainer
            val incomeActiveFg = if (isDark) EmeraldOnContainerDark else EmeraldOnContainer
            val incomeBorder = if (isDark) EmeraldPrimaryDark else EmeraldPrimary
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !incomeSelected,
                    onClick = {
                        if (enabled && incomeSelected) {
                            onUpdate { current ->
                                current.copy(
                                    isIncome = false,
                                    category = ExpenseCategory.fromLabel(current.category.label, isIncome = false)
                                )
                            }
                        }
                    },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2, baseShape = RoundedCornerShape(10.dp)),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("batch_item_type_expense_$index")
                ) {
                    Text(
                        text = stringResource(R.string.type_expense),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (!incomeSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
                SegmentedButton(
                    selected = incomeSelected,
                    onClick = {
                        if (enabled && !incomeSelected) {
                            onUpdate { current ->
                                current.copy(
                                    isIncome = true,
                                    category = ExpenseCategory.fromLabel(current.category.label, isIncome = true)
                                )
                            }
                        }
                    },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2, baseShape = RoundedCornerShape(10.dp)),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = incomeActiveBg,
                        activeContentColor = incomeActiveFg,
                        activeBorderColor = incomeBorder
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("batch_item_type_income_$index")
                ) {
                    Text(
                        text = stringResource(R.string.type_income),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (incomeSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            // Per-item Pocket + Wallet selectors side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    val pillBg = itemPocket?.color?.containerColor(isDark)
                        ?: MaterialTheme.colorScheme.primaryContainer
                    val pillTint = itemPocket?.color?.iconTint(isDark)
                        ?: MaterialTheme.colorScheme.onPrimaryContainer
                    val pillIcon = itemPocket?.icon?.icon ?: Icons.Outlined.FolderOpen

                    Surface(
                        onClick = { if (enabled) pocketExpanded = true },
                        color = pillBg,
                        border = BorderStroke(1.dp, pillTint.copy(alpha = 0.38f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("batch_item_pocket_$index")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = pillIcon,
                                    contentDescription = null,
                                    tint = pillTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = item.folder,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillTint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_switch_pocket),
                                tint = pillTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = pocketExpanded && enabled,
                        onDismissRequest = { pocketExpanded = false }
                    ) {
                        if (pockets.isNotEmpty()) {
                            pockets.forEach { pocket ->
                                val isSelected = item.folder.equals(pocket.name, ignoreCase = true)
                                val tint = pocket.color.iconTint(isDark)
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(pocket.name)
                                            Text(
                                                text = pocket.currency,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(pocket.color.containerColor(isDark)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = pocket.icon.icon,
                                                contentDescription = null,
                                                tint = tint,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = tint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        onUpdate { it.copy(folder = pocket.name) }
                                        pocketExpanded = false
                                    }
                                )
                            }
                        } else {
                            availableFolders.forEach { folder ->
                                DropdownMenuItem(
                                    text = { Text(folder) },
                                    onClick = {
                                        onUpdate { it.copy(folder = folder) }
                                        pocketExpanded = false
                                    }
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.action_new_pocket_inline),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            onClick = {
                                pocketExpanded = false
                                onAddNewPocket()
                            },
                            modifier = Modifier.testTag("batch_item_new_pocket_$index")
                        )
                    }
                }

                // Wallet selector dynamically scoped to item's selected Pocket
                Box(modifier = Modifier.weight(1f)) {
                    val walletColor = selectedWallet?.let { WalletColorPalette.parseColor(it.colorHex) }
                    val walletBg = walletColor?.copy(alpha = if (isDark) 0.24f else 0.12f)
                        ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    val walletBorder = walletColor?.copy(alpha = 0.48f)
                        ?: MaterialTheme.colorScheme.outlineVariant

                    Surface(
                        onClick = { if (enabled) walletExpanded = true },
                        color = walletBg,
                        border = BorderStroke(1.dp, walletBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("batch_item_wallet_$index")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (walletColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(walletColor)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = selectedWallet?.name ?: stringResource(R.string.label_wallet_none),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selectedWallet != null) FontWeight.SemiBold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.label_wallet_prefix),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = walletExpanded && enabled,
                        onDismissRequest = { walletExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.label_wallet_none),
                                    fontWeight = if (selectedWallet == null) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (selectedWallet == null) {
                                {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            onClick = {
                                onUpdate { it.copy(walletId = null) }
                                walletExpanded = false
                            }
                        )

                        pocketWallets.forEach { wallet ->
                            val isSelected = selectedWallet?.id == wallet.id
                            val wColor = WalletColorPalette.parseColor(wallet.colorHex)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = wallet.name,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(wColor)
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = wColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    onUpdate { it.copy(walletId = wallet.id) }
                                    walletExpanded = false
                                }
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.action_new_wallet_inline),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            onClick = {
                                walletExpanded = false
                                onAddNewWallet()
                            },
                            modifier = Modifier.testTag("batch_item_new_wallet_$index")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = item.merchant,
                onValueChange = { value -> onUpdate { it.copy(merchant = value, merchantError = null) } },
                label = { Text(stringResource(R.string.form_merchant)) },
                enabled = enabled,
                isError = item.merchantError != null,
                supportingText = item.merchantError?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = item.amountInput,
                    onValueChange = { value -> onUpdate { it.copy(amountInput = value, amountError = null) } },
                    label = { Text(stringResource(R.string.form_amount)) },
                    enabled = enabled,
                    isError = item.amountError != null,
                    supportingText = item.amountError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.3f)
                )

                ExposedDropdownMenuBox(
                    expanded = currencyExpanded && enabled,
                    onExpandedChange = { if (enabled) currencyExpanded = it },
                    modifier = Modifier.width(106.dp)
                ) {
                    OutlinedTextField(
                        value = item.currency,
                        onValueChange = {},
                        readOnly = true,
                        enabled = enabled,
                        label = { Text(stringResource(R.string.form_currency)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = currencyExpanded && enabled,
                        onDismissRequest = { currencyExpanded = false },
                        matchAnchorWidth = false
                    ) {
                        CurrencyUtils.currencyOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.displayLabel(), maxLines = 1) },
                                onClick = {
                                    onUpdate { it.copy(currency = option.code) }
                                    currencyExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            if (enabled && itemPocket != null && !item.currency.equals(itemPocket.currency, ignoreCase = true)) {
                CurrencyConversionPill(
                    receiptCurrency = item.currency,
                    pocketCurrency = itemPocket.currency,
                    amountInput = item.amountInput,
                    existingNotes = item.notes,
                    exchangeRates = exchangeRates,
                    onApplyConversion = { convertedAmount, targetCurrency, updatedNotes ->
                        onUpdate {
                            it.copy(
                                amountInput = convertedAmount,
                                currency = targetCurrency,
                                notes = updatedNotes,
                                amountError = null
                            )
                        }
                    },
                    testTagPrefix = "batch_item_convert_$index"
                )
            }

            OutlinedTextField(
                value = item.date,
                onValueChange = { value -> onUpdate { it.copy(date = value, dateError = null) } },
                label = { Text(stringResource(R.string.label_date_short)) },
                enabled = enabled,
                isError = item.dateError != null,
                supportingText = item.dateError?.let { msg -> { Text(msg) } },
                trailingIcon = {
                    IconButton(onClick = onPickDate, enabled = enabled) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = stringResource(R.string.cd_pick_date),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExpenseCategory.entriesForType(item.isIncome).forEach { category ->
                    val selected = item.category == category
                    FilterChip(
                        selected = selected,
                        onClick = { if (enabled) onUpdate { it.copy(category = category) } },
                        label = {
                            Text(
                                text = stringResource(category.labelRes),
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = category.icon,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = category.containerColor(isDark),
                            selectedLabelColor = category.accentColor(),
                            selectedLeadingIconColor = category.accentColor()
                        )
                    )
                }
            }

            OutlinedTextField(
                value = item.notes,
                onValueChange = { value -> onUpdate { it.copy(notes = value) } },
                label = { Text(stringResource(R.string.form_notes)) },
                enabled = enabled,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
