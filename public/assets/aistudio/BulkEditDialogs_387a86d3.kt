package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Folder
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExpenseCategory
import com.example.data.model.Wallet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkEditDialog(
    selectedCount: Int,
    availableFolders: List<String>,
    activePocketName: String?,
    walletsByPocket: Map<String, List<Wallet>>,
    onDismiss: () -> Unit,
    onApply: (
        newFolder: String?,
        updateWallet: Boolean,
        newWalletId: Long?,
        newCategory: ExpenseCategory?
    ) -> Unit
) {
    val keepCurrentLabel = stringResource(R.string.label_keep_current)
    val noneWalletLabel = stringResource(R.string.label_wallet_none)

    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var pocketExpanded by remember { mutableStateOf(false) }

    var updateWallet by remember { mutableStateOf(false) }
    var selectedWalletId by remember { mutableStateOf<Long?>(null) }
    var walletExpanded by remember { mutableStateOf(false) }

    var selectedCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var categoryExpanded by remember { mutableStateOf(false) }

    val targetPocketForWallets = selectedFolder ?: activePocketName
    val availableWallets = remember(targetPocketForWallets, walletsByPocket) {
        if (!targetPocketForWallets.isNullOrBlank()) {
            walletsByPocket[targetPocketForWallets.trim().lowercase()].orEmpty()
        } else {
            emptyList()
        }
    }

    val walletDisplayText = when {
        !updateWallet -> keepCurrentLabel
        selectedWalletId == null -> noneWalletLabel
        else -> availableWallets.firstOrNull { it.id == selectedWalletId }?.name ?: noneWalletLabel
    }

    val hasAnyChange = selectedFolder != null || updateWallet || selectedCategory != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_bulk_edit_title, selectedCount),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.dialog_bulk_edit_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Pocket Selector
                ExposedDropdownMenuBox(
                    expanded = pocketExpanded,
                    onExpandedChange = { pocketExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedFolder ?: keepCurrentLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Folder, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.label_pocket_prefix).removeSuffix(":"))
                            }
                        },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = pocketExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .testTag("bulk_edit_pocket_field")
                    )
                    ExposedDropdownMenu(
                        expanded = pocketExpanded,
                        onDismissRequest = { pocketExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(keepCurrentLabel) },
                            onClick = {
                                selectedFolder = null
                                if (updateWallet) {
                                    selectedWalletId = null
                                }
                                pocketExpanded = false
                            }
                        )
                        availableFolders.forEach { folder ->
                            DropdownMenuItem(
                                text = { Text(folder) },
                                onClick = {
                                    selectedFolder = folder
                                    if (updateWallet) {
                                        val valid = walletsByPocket[folder.trim().lowercase()]
                                            .orEmpty()
                                            .any { it.id == selectedWalletId }
                                        if (!valid) selectedWalletId = null
                                    }
                                    pocketExpanded = false
                                }
                            )
                        }
                    }
                }

                // Wallet Selector (when a specific Pocket is targeted)
                if (!targetPocketForWallets.isNullOrBlank()) {
                    ExposedDropdownMenuBox(
                        expanded = walletExpanded,
                        onExpandedChange = { walletExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = walletDisplayText,
                            onValueChange = {},
                            readOnly = true,
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.CreditCard, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.label_wallet_prefix).removeSuffix(":"))
                                }
                            },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = walletExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .testTag("bulk_edit_wallet_field")
                        )
                        ExposedDropdownMenu(
                            expanded = walletExpanded,
                            onDismissRequest = { walletExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(keepCurrentLabel) },
                                onClick = {
                                    updateWallet = false
                                    selectedWalletId = null
                                    walletExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(noneWalletLabel) },
                                onClick = {
                                    updateWallet = true
                                    selectedWalletId = null
                                    walletExpanded = false
                                }
                            )
                            availableWallets.forEach { wallet ->
                                DropdownMenuItem(
                                    text = { Text(wallet.name) },
                                    onClick = {
                                        updateWallet = true
                                        selectedWalletId = wallet.id
                                        walletExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Category Selector
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedCategory?.let { stringResource(it.labelRes) } ?: keepCurrentLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Category, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.form_category))
                            }
                        },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .testTag("bulk_edit_category_field")
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(keepCurrentLabel) },
                            onClick = {
                                selectedCategory = null
                                categoryExpanded = false
                            }
                        )
                        ExpenseCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(stringResource(cat.labelRes)) },
                                onClick = {
                                    selectedCategory = cat
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(selectedFolder, updateWallet, selectedWalletId, selectedCategory)
                },
                enabled = hasAnyChange,
                modifier = Modifier.testTag("bulk_edit_apply_button")
            ) {
                Text(stringResource(R.string.action_save))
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
fun BulkDeleteConfirmDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_bulk_delete_title, count),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = stringResource(R.string.dialog_bulk_delete_message, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("bulk_delete_confirm_button")
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
