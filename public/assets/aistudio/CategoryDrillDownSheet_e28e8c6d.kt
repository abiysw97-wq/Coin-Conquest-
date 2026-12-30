package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Wallet
import com.example.data.model.WalletColorPalette
import com.example.ui.CategoryBudgetStatus
import com.example.ui.theme.AmountRowStyle
import com.example.ui.theme.JetBrainsMono
import com.example.util.CurrencyUtils
import com.example.util.DateUtils
import com.example.util.ImageStorageUtils
import com.example.util.ReceiptThumbnailCache

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryDrillDownSheet(
    category: ExpenseCategory,
    periodExpenses: List<Expense>,
    scopeLabel: String,
    periodLabel: String,
    primaryCurrency: String,
    showFolderBadge: Boolean,
    walletMap: Map<Long, Wallet> = emptyMap(),
    budgetStatus: CategoryBudgetStatus? = null,
    cycleLabel: String = "",
    onSaveBudget: (Double?) -> Unit = {},
    onExpenseClick: (Expense) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    var showBudgetDialog by remember { mutableStateOf(false) }

    val categoryExpenses = remember(periodExpenses, category) {
        periodExpenses
            .filter {
                it.isIncome == category.isIncome &&
                    ExpenseCategory.fromLabel(it.category, isIncome = it.isIncome) == category
            }
            .sortedWith(
                compareByDescending<Expense> { it.date }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id }
            )
    }

    val currencyTotals = remember(categoryExpenses, primaryCurrency) {
        val grouped = categoryExpenses
            .groupBy { it.currency.trim().uppercase().ifBlank { "IDR" } }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val sorted = mutableListOf<Pair<String, Double>>()
        grouped[primaryCurrency]?.let { sorted.add(primaryCurrency to it) }
        grouped.entries
            .filter { it.key != primaryCurrency }
            .sortedByDescending { it.value }
            .forEach { sorted.add(it.key to it.value) }
        sorted.toList()
    }

    val dateGroups = remember(categoryExpenses, primaryCurrency) {
        categoryExpenses
            .groupBy { it.date }
            .entries
            .sortedByDescending { it.key }
            .map { (date, items) ->
                val totals = items
                    .groupBy { it.currency.trim().uppercase().ifBlank { "IDR" } }
                    .mapValues { (_, list) -> list.sumOf { it.amount } }
                val orderedTotals = buildList {
                    totals[primaryCurrency]?.let { add(primaryCurrency to it) }
                    totals.entries
                        .filter { it.key != primaryCurrency }
                        .sortedByDescending { it.value }
                        .forEach { add(it.key to it.value) }
                }
                Triple(date, orderedTotals, items)
            }
    }

    val countLabel = if (categoryExpenses.size == 1) {
        stringResource(R.string.summary_transaction_single)
    } else {
        stringResource(R.string.summary_transactions_count, categoryExpenses.size)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .testTag("category_drilldown_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(category.containerColor(isDark)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = stringResource(category.labelRes),
                        tint = category.accentColor(),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(category.labelRes),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$scopeLabel • $periodLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("category_drilldown_close")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_dismiss)
                    )
                }
            }

            // Currency-grouped total summary strip
            Surface(
                color = category.containerColor(isDark).copy(alpha = if (isDark) 0.72f else 0.85f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, category.accentColor().copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.label_category_total),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!category.isIncome) {
                                Surface(
                                    onClick = { showBudgetDialog = true },
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                                    border = BorderStroke(1.dp, category.accentColor().copy(alpha = 0.42f)),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("category_set_budget_button")
                                ) {
                                    Text(
                                        text = if (budgetStatus != null) {
                                            stringResource(R.string.action_edit_budget)
                                        } else {
                                            stringResource(R.string.action_set_budget)
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = category.accentColor(),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = countLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (currencyTotals.isEmpty()) {
                            Text(
                                text = CurrencyUtils.formatAmount(0.0, primaryCurrency),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = category.accentColor()
                            )
                        } else {
                            currencyTotals.forEachIndexed { idx, (code, total) ->
                                if (idx == 0) {
                                    Text(
                                        text = CurrencyUtils.formatAmount(total, code),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = category.accentColor()
                                    )
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "+ ${CurrencyUtils.formatAmount(total, code)}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (budgetStatus != null) {
                        Spacer(modifier = Modifier.size(2.dp))
                        BudgetHealthBar(
                            spent = budgetStatus.monthlySpent,
                            budget = budgetStatus.monthlyBudget,
                            currency = budgetStatus.currency,
                            status = budgetStatus.healthStatus,
                            isDark = isDark,
                            onHeroSurface = false,
                            labelPrefix = "",
                            barHeight = 7.dp,
                            showStatusCaption = true
                        )
                    }
                }
            }

            if (dateGroups.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.empty_category_drilldown),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dateGroups.forEach { (date, dayTotals, items) ->
                        item(key = "cat_hdr_$date") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp, start = 2.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = DateUtils.formatFullDate(date),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = dayTotals.joinToString(" + ") { (c, t) ->
                                        CurrencyUtils.formatAmount(t, c)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = category.accentColor()
                                )
                            }
                        }

                        items(
                            items = items,
                            key = { "cat_exp_${it.id}" }
                        ) { expense ->
                            CategoryDrillDownRow(
                                expense = expense,
                                category = category,
                                showFolderBadge = showFolderBadge,
                                assignedWallet = expense.walletId?.let { walletMap[it] },
                                isDark = isDark,
                                onClick = { onExpenseClick(expense) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        CategoryBudgetDialog(
            category = category,
            currency = budgetStatus?.currency ?: primaryCurrency,
            initialBudget = budgetStatus?.monthlyBudget,
            onSave = { amount ->
                onSaveBudget(amount)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false }
        )
    }
}

@Composable
private fun CategoryBudgetDialog(
    category: ExpenseCategory,
    currency: String,
    initialBudget: Double?,
    onSave: (Double?) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember(initialBudget, currency) {
        mutableStateOf(
            if (initialBudget != null && initialBudget > 0.0) {
                CurrencyUtils.formatInputAmount(initialBudget, currency)
            } else {
                ""
            }
        )
    }
    val currencySymbol = remember(currency) { CurrencyUtils.currencySymbol(currency) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        R.string.dialog_category_budget_title,
                        stringResource(category.labelRes)
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.dialog_category_budget_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(stringResource(R.string.label_category_budget_field)) },
                    prefix = {
                        Text(
                            text = "$currencySymbol ",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono)
                        )
                    },
                    placeholder = { Text("0") },
                    trailingIcon = if (input.isNotBlank()) {
                        {
                            IconButton(
                                onClick = { input = "" },
                                modifier = Modifier.testTag("category_budget_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.action_clear_filters)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_budget_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = CurrencyUtils.parseAmount(input)?.takeIf { it > 0.0 }
                    onSave(parsed)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("category_budget_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (initialBudget != null && initialBudget > 0.0) {
                    TextButton(
                        onClick = { onSave(null) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("category_budget_remove_button")
                    ) {
                        Text(stringResource(R.string.action_remove))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}

@Composable
private fun CategoryDrillDownRow(
    expense: Expense,
    category: ExpenseCategory,
    showFolderBadge: Boolean,
    assignedWallet: Wallet?,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val receiptPath = remember(expense.receiptImagePath) {
        expense.receiptImagePath?.takeIf { ImageStorageUtils.hasReadableFile(it) }
    }
    val thumbnailBitmap by produceState<Bitmap?>(
        initialValue = receiptPath?.let { ReceiptThumbnailCache.get(it) },
        key1 = receiptPath
    ) {
        value = if (receiptPath != null) {
            ReceiptThumbnailCache.getOrLoad(receiptPath, maxSizePx = 128)
        } else {
            null
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("drilldown_expense_${expense.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (receiptPath != null) {
                val bmp = thumbnailBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_receipt_thumbnail),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = stringResource(R.string.cd_receipt_thumbnail),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(category.containerColor(isDark)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        tint = category.accentColor(),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = expense.merchant,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showFolderBadge) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = expense.folder.ifBlank { Expense.DEFAULT_FOLDER },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (assignedWallet != null) {
                        val walletColor = WalletColorPalette.parseColor(assignedWallet.colorHex)
                        Surface(
                            color = walletColor.copy(alpha = if (isDark) 0.24f else 0.12f),
                            border = BorderStroke(0.5.dp, walletColor.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(walletColor)
                                )
                                Text(
                                    text = assignedWallet.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (receiptPath != null) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = stringResource(R.string.label_has_receipt_photo),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (expense.notes.isNotBlank()) {
                        Text(
                            text = expense.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = CurrencyUtils.formatAmount(expense.amount, expense.currency),
                style = AmountRowStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
