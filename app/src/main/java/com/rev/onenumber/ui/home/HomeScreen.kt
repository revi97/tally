package com.rev.onenumber.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.SpendTotals
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.CurrencyConverter
import com.rev.onenumber.util.CurrencyFormatter
import com.rev.onenumber.util.FxRatesSnapshot

@Composable
fun HomeScreen(
    totals: SpendTotals,
    currency: AppCurrency,
    localCurrency: AppCurrency = currency,
    fxRates: FxRatesSnapshot = FxRatesSnapshot(),
    isDarkTheme: Boolean,
    snackbarHostState: SnackbarHostState,
    onToggleDarkMode: () -> Unit,
    onAddSpendClick: () -> Unit,
    onAddMoneyClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val creditColor = OneNumberTheme.colors.credit
    val debitColor = OneNumberTheme.colors.debit

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleDarkMode,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.weight(1f))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Spent this month",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = CurrencyFormatter.formatPaise(totals.monthPaise, currency),
                        style = MaterialTheme.typography.displayLarge,
                        color = if (totals.monthPaise > 0L) debitColor else MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    val monthLocalEq = CurrencyConverter.formatLocalEquivalent(
                        amountPaise = totals.monthPaise,
                        activeCurrency = currency,
                        localCurrency = localCurrency,
                        snapshot = fxRates
                    )
                    if (monthLocalEq != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = monthLocalEq,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "Today ${CurrencyFormatter.formatPaise(totals.todayPaise, currency)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (totals.todayPaise > 0L) debitColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (totals.todayPaise > 0L) {
                        val todayLocalEq = CurrencyConverter.formatLocalEquivalent(
                            amountPaise = totals.todayPaise,
                            activeCurrency = currency,
                            localCurrency = localCurrency,
                            snapshot = fxRates
                        )
                        if (todayLocalEq != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Today $todayLocalEq",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    if (totals.hasAddedMoney) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val balanceColor = if (totals.balancePaise >= 0L) creditColor else debitColor
                        val balanceAnnotated = buildAnnotatedString {
                            withStyle(SpanStyle(color = balanceColor, fontWeight = FontWeight.Medium)) {
                                append("Balance ${CurrencyFormatter.formatPaise(totals.balancePaise, currency)}")
                            }
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append(" · ")
                            }
                            withStyle(SpanStyle(color = creditColor)) {
                                append("Added ${CurrencyFormatter.formatPaise(totals.addedTotalPaise, currency)}")
                            }
                        }
                        Text(
                            text = balanceAnnotated,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        val balanceLocalEq = CurrencyConverter.formatLocalEquivalent(
                            amountPaise = totals.balancePaise,
                            activeCurrency = currency,
                            localCurrency = localCurrency,
                            snapshot = fxRates
                        )
                        if (balanceLocalEq != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Balance $balanceLocalEq",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(0.65f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = onAddSpendClick,
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(58.dp)
                    ) {
                        Text(
                            text = "+ I spent",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = onAddMoneyClick,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, creditColor.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = "+ Add money",
                            style = MaterialTheme.typography.bodyLarge,
                            color = creditColor
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(
                        onClick = onHistoryClick,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = "History",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(0.35f))
            }
        }
    }
}
