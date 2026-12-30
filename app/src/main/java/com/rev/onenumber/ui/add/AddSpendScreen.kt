package com.rev.onenumber.ui.add

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.ui.components.CurrencyPickerSheet
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.AmountInputHelper
import com.rev.onenumber.util.CurrencyConverter
import com.rev.onenumber.util.CurrencyFormatter
import com.rev.onenumber.util.FxRatesSnapshot

@Composable
fun AddSpendScreen(
    currency: AppCurrency = AppCurrency.INR,
    localCurrency: AppCurrency = currency,
    fxRates: FxRatesSnapshot = FxRatesSnapshot(),
    isAddMoney: Boolean = false,
    initialAmountPaise: Long = 0L,
    initialPaymentType: PaymentType = PaymentType.UPI,
    initialPaidFor: String = "",
    prefillKey: Long = 0L,
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    onSelectAddingCurrency: (AppCurrency) -> Unit = {},
    onSaveSpend: (amountPaise: Long, paymentType: PaymentType, paidFor: String) -> Unit,
    onSaveMoney: (amountPaise: Long, paymentType: PaymentType) -> Unit = { _, _ -> }
) {
    var rawDigits by remember(isAddMoney, prefillKey) {
        mutableStateOf(AmountInputHelper.fromPaise(initialAmountPaise))
    }
    var selectedPaymentType by remember(isAddMoney, prefillKey) { mutableStateOf(initialPaymentType) }
    var paidForText by remember(isAddMoney, prefillKey) { mutableStateOf(initialPaidFor.take(60)) }
    var isSaving by remember(isAddMoney, prefillKey) { mutableStateOf(false) }
    var showAddingCurrencyPicker by remember { mutableStateOf(false) }

    val amountPaise = AmountInputHelper.toPaise(rawDigits)
    val convertedLocalPaise = if (amountPaise > 0L) {
        CurrencyConverter.convertPaise(amountPaise, currency, localCurrency, fxRates)
    } else {
        0L
    }
    val canConvert = currency.code == localCurrency.code || convertedLocalPaise != null
    val canSave = amountPaise > 0L && canConvert && !isSaving
    val haptic = LocalHapticFeedback.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            val fixedHeightDp = if (isAddMoney) 356f else 442f
            val keypadRowHeight = (((maxHeight.value - fixedHeightDp) / 4f).coerceIn(44f, 64f)).dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top bar: Back + title + quick adding-currency chip + Settings
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isAddMoney) "Add money" else "Add spend",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            onClick = { showAddingCurrencyPicker = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${currency.code} · ${currency.symbol}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Change adding currency",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live amount readout + clear local currency conversion preview
                val semanticAccent = if (isAddMoney) OneNumberTheme.colors.credit else OneNumberTheme.colors.debit
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = CurrencyFormatter.formatInputRupees(rawDigits, currency),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp),
                        color = if (canSave) {
                            semanticAccent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (currency.code != localCurrency.code) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val subtitle = when {
                            amountPaise <= 0L -> {
                                val rateLine = CurrencyConverter.formatUnitRate(currency, localCurrency, fxRates)
                                if (rateLine != null) {
                                    "Entering in ${currency.code} · Saves in ${localCurrency.code} ($rateLine)"
                                } else {
                                    "Entering in ${currency.code} · Refresh rates in Settings"
                                }
                            }
                            convertedLocalPaise != null -> {
                                val verb = if (isAddMoney) "Adds" else "Saves"
                                "$verb ${CurrencyFormatter.formatPaise(convertedLocalPaise, localCurrency)} in ${localCurrency.code}"
                            }
                            else -> "Exchange rate unavailable for ${currency.code} → ${localCurrency.code}"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Numeric keypad with decimal key
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val rows = listOf(
                        listOf('1', '2', '3'),
                        listOf('4', '5', '6'),
                        listOf('7', '8', '9')
                    )
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(keypadRowHeight),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { digit ->
                                KeypadDigitButton(
                                    label = digit.toString(),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        rawDigits = AmountInputHelper.appendDigit(rawDigits, digit)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(keypadRowHeight),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KeypadDigitButton(
                            label = ".",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                rawDigits = AmountInputHelper.appendDecimal(rawDigits)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        )
                        KeypadDigitButton(
                            label = "0",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                rawDigits = AmountInputHelper.appendDigit(rawDigits, '0')
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        )
                        KeypadBackspaceButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                rawDigits = AmountInputHelper.backspace(rawDigits)
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                rawDigits = ""
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        )
                    }
                }

                // Payment type + Paid for + Save
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 10.dp)
                ) {
                    Text(
                        text = if (isAddMoney) "Added via" else "Paid by",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                    )

                    val paymentRows = listOf(
                        listOf(PaymentType.UPI, PaymentType.CASH),
                        listOf(PaymentType.DEBIT_CARD, PaymentType.CREDIT_CARD)
                    )
                    paymentRows.forEachIndexed { pIdx, pRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pRow.forEach { type ->
                                val selected = selectedPaymentType == type
                                Surface(
                                    onClick = { selectedPaymentType = type },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (selected) "● ${type.label}" else type.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        if (pIdx == 0) Spacer(modifier = Modifier.height(8.dp))
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (isAddMoney) {
                        Button(
                            onClick = {
                                if (canSave) {
                                    isSaving = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSaveMoney(amountPaise, selectedPaymentType)
                                }
                            },
                            enabled = canSave,
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OneNumberTheme.colors.credit,
                                contentColor = OneNumberTheme.colors.onCredit,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            Text(
                                text = "Add to balance",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = paidForText,
                            onValueChange = { if (it.length <= 60) paidForText = it },
                            label = { Text("Paid for") },
                            placeholder = { Text("Coffee, groceries, cab... (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                if (canSave) {
                                    isSaving = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSaveSpend(amountPaise, selectedPaymentType, paidForText.trim())
                                }
                            },
                            enabled = canSave,
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Text(
                                text = "Save spend",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddingCurrencyPicker) {
        CurrencyPickerSheet(
            title = "Adding currency",
            selectedCurrency = currency,
            priorityCodes = listOf(currency.code, localCurrency.code),
            onSelect = { chosen ->
                onSelectAddingCurrency(chosen)
                showAddingCurrencyPicker = false
            },
            onDismiss = { showAddingCurrencyPicker = false }
        )
    }
}

@Composable
private fun KeypadDigitButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadBackspaceButton(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.Backspace,
            contentDescription = "Backspace",
            tint = MaterialTheme.colorScheme.onBackground
        )
    }
}
