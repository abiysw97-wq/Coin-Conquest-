package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.ExchangeRateRepository
import com.example.util.CurrencyUtils

/**
 * Contextual inline conversion banner shown whenever a transaction's detected/selected currency
 * differs from the active/selected Pocket's primary currency.
 */
@Composable
fun CurrencyConversionPill(
    receiptCurrency: String,
    pocketCurrency: String,
    amountInput: String,
    existingNotes: String,
    exchangeRates: Map<String, Double>,
    onApplyConversion: (convertedAmountInput: String, targetCurrency: String, updatedNotes: String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "currency_convert"
) {
    val fromCurr = receiptCurrency.trim().uppercase()
    val toCurr = pocketCurrency.trim().uppercase()
    if (fromCurr.isBlank() || toCurr.isBlank() || fromCurr == toCurr) return

    var customRate by remember(fromCurr, toCurr) { mutableStateOf<Double?>(null) }
    var showEditRateDialog by remember { mutableStateOf(false) }

    val cachedRate = remember(exchangeRates, fromCurr, toCurr) {
        ExchangeRateRepository.computeCrossRate(exchangeRates, fromCurr, toCurr)
    }
    val effectiveRate = customRate ?: cachedRate
    val parsedAmount = remember(amountInput) { CurrencyUtils.parseAmount(amountInput) }
    val convertedAmount = remember(parsedAmount, effectiveRate) {
        if (parsedAmount != null && parsedAmount > 0.0 && effectiveRate != null && effectiveRate > 0.0) {
            parsedAmount * effectiveRate
        } else {
            null
        }
    }

    fun applyWithRate(rate: Double) {
        val original = parsedAmount ?: return
        if (original <= 0.0 || !rate.isFinite() || rate <= 0.0) return
        val converted = original * rate
        val convertedInput = CurrencyUtils.formatInputAmount(converted, toCurr)
        val suffix = ExchangeRateRepository.buildOrigNoteSuffix(original, fromCurr, rate)
        val updatedNotes = ExchangeRateRepository.appendNotePreservingOriginal(existingNotes, suffix)
        onApplyConversion(convertedInput, toCurr, updatedNotes)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .let { base ->
                if (effectiveRate == null) {
                    base.clickable { showEditRateDialog = true }
                } else {
                    base
                }
            }
            .testTag("${testTagPrefix}_pill"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.CurrencyExchange,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (effectiveRate != null && convertedAmount != null) {
                    val formattedConverted = CurrencyUtils.formatAmount(convertedAmount, toCurr)
                    val formattedRate = ExchangeRateRepository.formatRate(effectiveRate)
                    Text(
                        text = stringResource(
                            R.string.currency_convert_suggestion,
                            toCurr,
                            formattedConverted,
                            fromCurr,
                            formattedRate,
                            toCurr
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (effectiveRate != null) {
                    val formattedRate = ExchangeRateRepository.formatRate(effectiveRate)
                    Text(
                        text = "1 $fromCurr = $formattedRate $toCurr",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = stringResource(R.string.currency_convert_offline_hint, toCurr),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (effectiveRate != null && convertedAmount != null) {
                IconButton(
                    onClick = { showEditRateDialog = true },
                    modifier = Modifier.testTag("${testTagPrefix}_edit_rate_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_edit_rate),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                FilledTonalButton(
                    onClick = { applyWithRate(effectiveRate) },
                    modifier = Modifier.testTag("${testTagPrefix}_apply_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_convert),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            } else {
                TextButton(
                    onClick = { showEditRateDialog = true },
                    modifier = Modifier.testTag("${testTagPrefix}_enter_rate_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_convert),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showEditRateDialog) {
        EditExchangeRateDialog(
            fromCurrency = fromCurr,
            toCurrency = toCurr,
            initialRate = effectiveRate,
            canConvertImmediately = parsedAmount != null && parsedAmount > 0.0,
            onDismiss = { showEditRateDialog = false },
            onSave = { newRate ->
                customRate = newRate
                showEditRateDialog = false
                if (parsedAmount != null && parsedAmount > 0.0) {
                    applyWithRate(newRate)
                }
            }
        )
    }
}

@Composable
private fun EditExchangeRateDialog(
    fromCurrency: String,
    toCurrency: String,
    initialRate: Double?,
    canConvertImmediately: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var rateInput by remember {
        mutableStateOf(
            initialRate?.let { ExchangeRateRepository.formatPlainRateInput(it) }.orEmpty()
        )
    }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_edit_rate_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1 $fromCurrency = ? $toCurrency",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedTextField(
                    value = rateInput,
                    onValueChange = {
                        rateInput = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.label_exchange_rate_field, fromCurrency, toCurrency)) },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        { Text(stringResource(R.string.error_invalid_rate)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_rate_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = ExchangeRateRepository.parseUserRate(rateInput)
                    if (parsed == null) {
                        showError = true
                    } else {
                        onSave(parsed)
                    }
                },
                modifier = Modifier.testTag("edit_rate_confirm_button")
            ) {
                Text(
                    stringResource(
                        if (canConvertImmediately) R.string.action_convert else R.string.action_save
                    )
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
