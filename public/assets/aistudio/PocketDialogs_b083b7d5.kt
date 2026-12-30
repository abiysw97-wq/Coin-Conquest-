package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FolderStore
import com.example.data.model.Expense
import com.example.data.model.PocketColor
import com.example.data.model.PocketIcon
import com.example.data.model.PocketSummary
import com.example.ui.PocketDialogState
import com.example.ui.theme.JetBrainsMono
import com.example.util.CurrencyUtils

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CreateEditPocketDialog(
    dialogState: PocketDialogState,
    existingPocketNames: List<String>,
    onSave: (name: String, iconId: String, colorId: String, currency: String, monthlyBudget: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val isEditing = dialogState.editingPocketName != null

    var nameInput by remember(dialogState) { mutableStateOf(dialogState.initialName) }
    var selectedIcon by remember(dialogState) { mutableStateOf(PocketIcon.fromId(dialogState.initialIconId)) }
    var selectedColor by remember(dialogState) { mutableStateOf(PocketColor.fromId(dialogState.initialColorId)) }
    var selectedCurrency by remember(dialogState) {
        mutableStateOf(dialogState.initialCurrency.uppercase().ifBlank { "IDR" })
    }
    var currencyExpanded by remember { mutableStateOf(false) }
    var budgetInput by remember(dialogState) { mutableStateOf(dialogState.initialBudgetInput) }
    var errorText by remember(dialogState) { mutableStateOf<String?>(null) }
    var budgetError by remember(dialogState) { mutableStateOf<String?>(null) }

    val parsedBudgetPreview = remember(budgetInput, selectedCurrency) {
        val raw = budgetInput.trim()
        if (raw.isEmpty()) {
            null
        } else {
            val parsed = com.example.util.CurrencyUtils.parseAmount(raw)
            if (parsed != null && parsed > 0.0) {
                com.example.util.CurrencyUtils.formatAmount(parsed, selectedCurrency)
            } else {
                null
            }
        }
    }

    val quickPresets = remember(existingPocketNames, isEditing) {
        if (isEditing) emptyList()
        else listOf("Client Project", "Groceries", "Travel", "Bills").filter { candidate ->
            existingPocketNames.none { it.equals(candidate, ignoreCase = true) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) {
                    stringResource(R.string.dialog_edit_pocket_title)
                } else {
                    stringResource(R.string.dialog_new_pocket_title)
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live badge preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(selectedColor.containerColor(isDark)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = selectedIcon.icon,
                            contentDescription = selectedIcon.label,
                            tint = selectedColor.iconTint(isDark),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nameInput.trim().ifBlank { stringResource(R.string.dialog_new_pocket_title) },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val perMonthShort = stringResource(R.string.label_per_month_short)
                        val noLimitText = stringResource(R.string.label_no_budget_limit)
                        Text(
                            text = buildString {
                                append(selectedCurrency)
                                append(" (")
                                append(CurrencyUtils.currencySymbol(selectedCurrency))
                                append(")")
                                if (parsedBudgetPreview != null) {
                                    append(" • ")
                                    append(parsedBudgetPreview)
                                    append(perMonthShort)
                                } else {
                                    append(" • ")
                                    append(noLimitText)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.label_pocket_name)) },
                    placeholder = { Text(stringResource(R.string.hint_pocket_name)) },
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pocket_name_input")
                )

                if (quickPresets.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickPresets.forEach { preset ->
                            SuggestionChip(
                                onClick = {
                                    nameInput = preset
                                    val (autoIcon, autoColor) =
                                        com.example.data.model.PocketStyleDefaults.defaultStyleForName(preset)
                                    selectedIcon = autoIcon
                                    selectedColor = autoColor
                                    errorText = null
                                },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Multi-currency dropdown selector (all 20 currencies)
                val activeOption = CurrencyUtils.optionFor(selectedCurrency)
                ExposedDropdownMenuBox(
                    expanded = currencyExpanded,
                    onExpandedChange = { currencyExpanded = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = activeOption?.displayLabel() ?: selectedCurrency,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.label_pocket_currency)) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("pocket_currency_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = currencyExpanded,
                        onDismissRequest = { currencyExpanded = false }
                    ) {
                        CurrencyUtils.currencyOptions.forEach { option ->
                            val isSelected = selectedCurrency == option.code
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = option.displayLabel(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    selectedCurrency = option.code
                                    currencyExpanded = false
                                },
                                modifier = Modifier.testTag("pocket_currency_${option.code}")
                            )
                        }
                    }
                }

                // Optional monthly budget limit
                OutlinedTextField(
                    value = budgetInput,
                    onValueChange = {
                        budgetInput = it
                        budgetError = null
                    },
                    label = { Text(stringResource(R.string.label_pocket_budget)) },
                    placeholder = {
                        Text(
                            if (selectedCurrency == "IDR") "e.g. 3000000" else "e.g. 500"
                        )
                    },
                    prefix = {
                        Text(
                            text = "${CurrencyUtils.currencySymbol(selectedCurrency)} ",
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    isError = budgetError != null,
                    supportingText = {
                        when {
                            budgetError != null -> Text(budgetError!!)
                            parsedBudgetPreview != null -> Text(
                                stringResource(R.string.label_limit_per_month, parsedBudgetPreview)
                            )
                            else -> Text(stringResource(R.string.hint_pocket_budget_optional))
                        }
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pocket_budget_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.label_pocket_color),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PocketColor.entries.forEach { palette ->
                            val isSelected = selectedColor == palette
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            Color.Transparent
                                        },
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColor = palette }
                                    .testTag("pocket_color_${palette.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = palette.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.label_pocket_icon),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PocketIcon.entries.forEach { iconOption ->
                            val isSelected = selectedIcon == iconOption
                            Surface(
                                onClick = { selectedIcon = iconOption },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    selectedColor.containerColor(isDark)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, selectedColor.iconTint(isDark))
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("pocket_icon_${iconOption.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = iconOption.icon,
                                        contentDescription = iconOption.label,
                                        tint = if (isSelected) {
                                            selectedColor.iconTint(isDark)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val errEmptyName = stringResource(R.string.error_enter_pocket_name)
            val errExists = stringResource(R.string.error_pocket_name_exists)
            val errBudget = stringResource(R.string.error_invalid_budget)
            val errReservedTemplate = stringResource(R.string.error_pocket_name_reserved, nameInput.trim())
            Button(
                onClick = {
                    val trimmed = nameInput.trim()
                    val trimmedBudget = budgetInput.trim()
                    val parsedBudget = if (trimmedBudget.isEmpty()) {
                        0.0
                    } else {
                        CurrencyUtils.parseAmount(trimmedBudget)
                    }
                    when {
                        trimmed.isBlank() -> errorText = errEmptyName
                        trimmed.equals(FolderStore.ALL_LABEL, ignoreCase = true) ||
                            trimmed.equals(FolderStore.ALL_POCKETS_LABEL, ignoreCase = true) ->
                            errorText = errReservedTemplate
                        !isEditing && existingPocketNames.any { it.equals(trimmed, ignoreCase = true) } ->
                            errorText = errExists
                        isEditing &&
                            !trimmed.equals(dialogState.editingPocketName, ignoreCase = true) &&
                            existingPocketNames.any { it.equals(trimmed, ignoreCase = true) } ->
                            errorText = errExists
                        parsedBudget == null || parsedBudget < 0.0 ->
                            budgetError = errBudget
                        else -> onSave(trimmed, selectedIcon.id, selectedColor.id, selectedCurrency, parsedBudget)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("pocket_save_button")
            ) {
                Text(
                    text = if (isEditing) {
                        stringResource(R.string.action_save)
                    } else {
                        stringResource(R.string.action_create)
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun DeletePocketDialog(
    pocket: PocketSummary,
    moveTargetName: String = Expense.DEFAULT_FOLDER,
    onMoveToPersonalAndDelete: () -> Unit,
    onDeleteWithExpenses: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(stringResource(R.string.dialog_delete_pocket_title, pocket.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (pocket.transactionCount == 0) {
                        stringResource(R.string.dialog_delete_pocket_empty)
                    } else {
                        stringResource(R.string.dialog_delete_pocket_message, pocket.transactionCount)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (pocket.transactionCount > 0) {
                    Button(
                        onClick = onMoveToPersonalAndDelete,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_pocket_move_button")
                    ) {
                        Text(stringResource(R.string.action_move_to_pocket_and_delete, moveTargetName))
                    }
                    TextButton(
                        onClick = onDeleteWithExpenses,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_pocket_all_button")
                    ) {
                        Text(stringResource(R.string.action_delete_pocket_and_expenses))
                    }
                }
            }
        },
        confirmButton = {
            if (pocket.transactionCount == 0) {
                Button(
                    onClick = onMoveToPersonalAndDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("delete_pocket_confirm_empty")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
