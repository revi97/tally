package com.rev.onenumber.ui.add

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.rev.onenumber.data.SpendCategory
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
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    onSaveSpend: (amountPaise: Long, paymentType: PaymentType, category: SpendCategory) -> Unit,
    onSaveMoney: (amountPaise: Long, paymentType: PaymentType) -> Unit = { _, _ -> }
) {
    var rawDigits by remember(isAddMoney) { mutableStateOf("") }
    var selectedPaymentType by remember(isAddMoney) { mutableStateOf(PaymentType.UPI) }
    var isSaving by remember(isAddMoney) { mutableStateOf(false) }
    val amountPaise = AmountInputHelper.toPaise(rawDigits)
    val canSave = amountPaise > 0L && !isSaving
    val haptic = LocalHapticFeedback.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Back + title + Settings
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

                Text(
                    text = if (isAddMoney) "Add money" else "Add spend",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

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

            // Live amount readout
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
                val localEquivalent = if (amountPaise > 0L) {
                    CurrencyConverter.formatLocalEquivalent(
                        amountPaise = amountPaise,
                        activeCurrency = currency,
                        localCurrency = localCurrency,
                        snapshot = fxRates
                    )
                } else {
                    null
                }
                if (localEquivalent != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$localEquivalent (${localCurrency.code})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Custom large numeric keypad scaled across available height
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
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
                            .weight(1f),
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
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.weight(1f))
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

            // Payment type + Save action(s)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp)
            ) {
                Text(
                    text = if (isAddMoney) "Added via" else "Paid by",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaymentType.entries.forEach { type ->
                        val selected = selectedPaymentType == type
                        Surface(
                            onClick = { selectedPaymentType = type },
                            shape = RoundedCornerShape(16.dp),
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

                Spacer(modifier = Modifier.height(14.dp))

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
                            contentColor = Color.White,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                    ) {
                        Text(
                            text = "Add to balance",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                } else {
                    val categoryRows = listOf(
                        listOf(SpendCategory.FOOD, SpendCategory.TRAVEL),
                        listOf(SpendCategory.SHOPPING, SpendCategory.OTHER)
                    )
                    categoryRows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { category ->
                                Button(
                                    onClick = {
                                        if (canSave) {
                                            isSaving = true
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSaveSpend(amountPaise, selectedPaymentType, category)
                                        }
                                    },
                                    enabled = canSave,
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(56.dp)
                                ) {
                                    Text(
                                        text = category.label,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        }
                        if (idx == 0) Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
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
        modifier = modifier.heightIn(min = 48.dp, max = 72.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 28.sp,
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
            .heightIn(min = 48.dp, max = 72.dp)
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
