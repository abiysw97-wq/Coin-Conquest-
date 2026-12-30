package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Button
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ExpenseCategory
import com.example.data.model.PocketSummary
import com.example.data.model.Wallet
import com.example.data.model.WalletColorPalette
import com.example.ui.ExpenseFormState
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldOnContainerDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldPrimaryDark
import com.example.ui.theme.JetBrainsMono
import com.example.util.CurrencyUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseFormSheet(
    formState: ExpenseFormState,
    availableFolders: List<String>,
    pockets: List<PocketSummary> = emptyList(),
    walletsByPocket: Map<String, List<Wallet>> = emptyMap(),
    exchangeRates: Map<String, Double> = emptyMap(),
    onViewReceiptPhoto: (() -> Unit)? = null,
    onAddNewPocket: () -> Unit = {},
    onAddNewWallet: (String) -> Unit = {},
    onUpdate: ((ExpenseFormState) -> ExpenseFormState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    var currencyExpanded by remember { mutableStateOf(false) }
    var pocketExpanded by remember { mutableStateOf(false) }
    var walletExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val selectedPocket = pockets.firstOrNull { it.name.equals(formState.folder, ignoreCase = true) }
    val pocketWallets = remember(walletsByPocket, formState.folder) {
        walletsByPocket[formState.folder.trim().lowercase()].orEmpty()
    }
    val selectedWallet = remember(pocketWallets, formState.walletId) {
        formState.walletId?.let { id -> pocketWallets.firstOrNull { it.id == id } }
    }

    val parsedPreview = remember(formState.amountInput, formState.currency) {
        val parsed = CurrencyUtils.parseAmount(formState.amountInput)
        if (parsed != null && formState.amountInput.isNotBlank()) {
            CurrencyUtils.formatAmount(parsed, formState.currency)
        } else {
            null
        }
    }

    val titleRes = when {
        formState.editingId > 0L -> if (formState.isIncome) R.string.form_title_edit_income else R.string.form_title_edit
        formState.isFromScan -> R.string.form_title_review
        else -> R.string.form_title_manual
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("expense_form_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Expense / Income segmented toggle
            val incomeSelected = formState.isIncome
            val incomeActiveBg = if (isDark) EmeraldContainerDark else EmeraldContainer
            val incomeActiveFg = if (isDark) EmeraldOnContainerDark else EmeraldOnContainer
            val incomeBorder = if (isDark) EmeraldPrimaryDark else EmeraldPrimary
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_type_toggle_row")
            ) {
                SegmentedButton(
                    selected = !incomeSelected,
                    onClick = {
                        if (incomeSelected) {
                            onUpdate { current ->
                                current.copy(
                                    isIncome = false,
                                    category = ExpenseCategory.fromLabel(current.category.label, isIncome = false)
                                )
                            }
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2, baseShape = RoundedCornerShape(12.dp)),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("form_type_expense")
                ) {
                    Text(
                        text = stringResource(R.string.type_expense),
                        fontWeight = if (!incomeSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
                SegmentedButton(
                    selected = incomeSelected,
                    onClick = {
                        if (!incomeSelected) {
                            onUpdate { current ->
                                current.copy(
                                    isIncome = true,
                                    category = ExpenseCategory.fromLabel(current.category.label, isIncome = true)
                                )
                            }
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2, baseShape = RoundedCornerShape(12.dp)),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = incomeActiveBg,
                        activeContentColor = incomeActiveFg,
                        activeBorderColor = incomeBorder
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("form_type_income")
                ) {
                    Text(
                        text = stringResource(R.string.type_income),
                        fontWeight = if (incomeSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            // Prominent Pocket & Wallet dropdown selectors side-by-side (wrapping on narrow screens)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                // Pocket dropdown
                Box {
                    val pillBg = selectedPocket?.color?.containerColor(isDark)
                        ?: MaterialTheme.colorScheme.primaryContainer
                    val pillTint = selectedPocket?.color?.iconTint(isDark)
                        ?: MaterialTheme.colorScheme.onPrimaryContainer
                    val pillIcon = selectedPocket?.icon?.icon ?: Icons.Outlined.Folder

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_pocket_prefix),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            onClick = { pocketExpanded = true },
                            shape = RoundedCornerShape(999.dp),
                            color = pillBg,
                            border = BorderStroke(1.dp, pillTint.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("form_pocket_dropdown_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = pillIcon,
                                    contentDescription = null,
                                    tint = pillTint,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = formState.folder,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillTint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selectedPocket != null) {
                                    Text(
                                        text = selectedPocket.currency,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = pillTint.copy(alpha = 0.8f)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.cd_switch_pocket),
                                    tint = pillTint,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = pocketExpanded,
                        onDismissRequest = { pocketExpanded = false }
                    ) {
                        val entries = if (pockets.isNotEmpty()) pockets else emptyList()
                        if (entries.isNotEmpty()) {
                            entries.forEach { pocket ->
                                val isSelected = formState.folder.equals(pocket.name, ignoreCase = true)
                                val tint = pocket.color.iconTint(isDark)
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = pocket.name,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                            )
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
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(pocket.color.containerColor(isDark)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = pocket.icon.icon,
                                                contentDescription = null,
                                                tint = tint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Selected",
                                                tint = tint,
                                                modifier = Modifier.size(18.dp)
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
                            modifier = Modifier.testTag("form_new_pocket_menu_item")
                        )
                    }
                }

                // Wallet dropdown (dynamically scoped to selected Pocket)
                Box {
                    val walletColor = selectedWallet?.let { WalletColorPalette.parseColor(it.colorHex) }
                    val walletBg = walletColor?.copy(alpha = if (isDark) 0.24f else 0.13f)
                        ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    val walletBorder = walletColor?.copy(alpha = 0.50f)
                        ?: MaterialTheme.colorScheme.outlineVariant

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_wallet_prefix),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            onClick = { walletExpanded = true },
                            shape = RoundedCornerShape(999.dp),
                            color = walletBg,
                            border = BorderStroke(1.dp, walletBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("form_wallet_dropdown_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selectedWallet != null) FontWeight.SemiBold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.label_wallet_prefix),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = walletExpanded,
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
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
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
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(wColor)
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Selected",
                                            tint = wColor,
                                            modifier = Modifier.size(18.dp)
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
                                onAddNewWallet(formState.folder)
                            },
                            modifier = Modifier.testTag("form_new_wallet_menu_item")
                        )
                    }
                }
            }

            if (formState.previewUri != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .then(
                            if (onViewReceiptPhoto != null) {
                                Modifier
                                    .clickable(onClick = onViewReceiptPhoto)
                                    .testTag("form_receipt_preview_button")
                            } else {
                                Modifier
                            }
                        )
                ) {
                    AsyncImage(
                        model = formState.previewUri,
                        contentDescription = "Uploaded receipt preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (onViewReceiptPhoto != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ZoomIn,
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.label_zoom_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = androidx.compose.ui.graphics.Color.White
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = formState.merchant,
                onValueChange = { value ->
                    onUpdate { it.copy(merchant = value, merchantError = null) }
                },
                label = { Text(stringResource(R.string.form_merchant)) },
                isError = formState.merchantError != null,
                supportingText = formState.merchantError?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_merchant_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = formState.amountInput,
                    onValueChange = { value ->
                        onUpdate { it.copy(amountInput = value, amountError = null) }
                    },
                    label = { Text(stringResource(R.string.form_amount)) },
                    placeholder = { Text(stringResource(R.string.form_amount_hint)) },
                    isError = formState.amountError != null,
                    supportingText = {
                        when {
                            formState.amountError != null -> Text(formState.amountError)
                            parsedPreview != null -> Text(
                                text = stringResource(R.string.label_parsed_prefix, parsedPreview),
                                fontFamily = JetBrainsMono
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("form_amount_input")
                )

                ExposedDropdownMenuBox(
                    expanded = currencyExpanded,
                    onExpandedChange = { currencyExpanded = it },
                    modifier = Modifier.width(122.dp)
                ) {
                    OutlinedTextField(
                        value = formState.currency,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.form_currency)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("form_currency_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = currencyExpanded,
                        onDismissRequest = { currencyExpanded = false },
                        matchAnchorWidth = false
                    ) {
                        CurrencyUtils.currencyOptions.forEach { option ->
                            val isSelected = formState.currency.equals(option.code, ignoreCase = true)
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = option.displayLabel(),
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    onUpdate { it.copy(currency = option.code) }
                                    currencyExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            if (selectedPocket != null && !formState.currency.equals(selectedPocket.currency, ignoreCase = true)) {
                CurrencyConversionPill(
                    receiptCurrency = formState.currency,
                    pocketCurrency = selectedPocket.currency,
                    amountInput = formState.amountInput,
                    existingNotes = formState.notes,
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
                    testTagPrefix = "form_currency_convert"
                )
            }

            OutlinedTextField(
                value = formState.date,
                onValueChange = { value ->
                    onUpdate { it.copy(date = value, dateError = null) }
                },
                label = { Text(stringResource(R.string.form_date)) },
                isError = formState.dateError != null,
                supportingText = formState.dateError?.let { msg -> { Text(msg) } },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = "Pick date"
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_date_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.form_category),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entriesForType(formState.isIncome).forEach { category ->
                        val selected = formState.category == category
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdate { it.copy(category = category) } },
                            label = { Text(stringResource(category.labelRes)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = category.containerColor(isDark),
                                selectedLabelColor = category.accentColor(),
                                selectedLeadingIconColor = category.accentColor()
                            ),
                            modifier = Modifier.testTag("form_category_${category.name.lowercase()}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = formState.notes,
                onValueChange = { value -> onUpdate { it.copy(notes = value) } },
                label = { Text(stringResource(R.string.form_notes)) },
                placeholder = { Text(stringResource(R.string.form_notes_hint)) },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_notes_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("form_cancel_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("form_save_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (formState.editingId > 0L) {
                            stringResource(R.string.action_update_expense)
                        } else {
                            stringResource(R.string.action_save_expense)
                        }
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onUpdate { it.copy(date = fmt.format(Date(millis)), dateError = null) }
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
