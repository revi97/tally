package com.rev.onenumber.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.CapturedDraftEntity
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.SpendTotals
import com.rev.onenumber.ui.components.MonthlyCapDialog
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.CurrencyFormatter
import com.rev.onenumber.util.DateTimeUtils
import com.rev.onenumber.util.PaceGuardrailStatus
import com.rev.onenumber.util.SmartPaceCalculator
import com.rev.onenumber.util.SmartPaceSummary
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    totals: SpendTotals,
    localCurrency: AppCurrency,
    isDarkTheme: Boolean,
    snackbarHostState: SnackbarHostState,
    pendingDrafts: List<CapturedDraftEntity> = emptyList(),
    paceSummary: SmartPaceSummary? = null,
    onSetMonthlyCap: (Long) -> Unit = {},
    onConfirmDraft: (CapturedDraftEntity) -> Unit = {},
    onEditDraft: (CapturedDraftEntity) -> Unit = {},
    onDismissDraft: (Long) -> Unit = {},
    onDismissAllDrafts: () -> Unit = {},
    onToggleDarkMode: () -> Unit,
    onAddSpendClick: () -> Unit,
    onAddMoneyClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val creditColor = OneNumberTheme.colors.credit
    val debitColor = OneNumberTheme.colors.debit
    var showDraftsSheet by remember { mutableStateOf(false) }
    var showCapDialog by remember { mutableStateOf(false) }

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
                        text = CurrencyFormatter.formatPaise(totals.monthPaise, localCurrency),
                        style = MaterialTheme.typography.displayLarge,
                        color = if (totals.monthPaise > 0L) debitColor else MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "Today ${CurrencyFormatter.formatPaise(totals.todayPaise, localCurrency)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (totals.todayPaise > 0L) debitColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (totals.hasAddedMoney) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val balanceColor = if (totals.balancePaise >= 0L) creditColor else debitColor
                        val balanceAnnotated = buildAnnotatedString {
                            withStyle(SpanStyle(color = balanceColor, fontWeight = FontWeight.Medium)) {
                                append("Balance ${CurrencyFormatter.formatPaise(totals.balancePaise, localCurrency)}")
                            }
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append(" · ")
                            }
                            withStyle(SpanStyle(color = creditColor)) {
                                append("Added ${CurrencyFormatter.formatPaise(totals.addedTotalPaise, localCurrency)}")
                            }
                        }
                        Text(
                            text = balanceAnnotated,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (paceSummary != null && paceSummary.shouldShow) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val paceColor = when (paceSummary.status) {
                            PaceGuardrailStatus.ON_TRACK -> creditColor
                            PaceGuardrailStatus.OVER_CAP -> debitColor
                            PaceGuardrailStatus.NEAR_LIMIT, PaceGuardrailStatus.NO_CAP ->
                                MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .clickable { showCapDialog = true }
                        ) {
                            Text(
                                text = SmartPaceCalculator.formatHomeLine(paceSummary, localCurrency),
                                style = MaterialTheme.typography.bodySmall,
                                color = paceColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(0.65f))

                if (pendingDrafts.isNotEmpty()) {
                    CapturedDraftBanner(
                        draft = pendingDrafts.first(),
                        totalCount = pendingDrafts.size,
                        onConfirm = { onConfirmDraft(pendingDrafts.first()) },
                        onEdit = { onEditDraft(pendingDrafts.first()) },
                        onDismiss = { onDismissDraft(pendingDrafts.first().id) },
                        onViewAll = { showDraftsSheet = true }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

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

    if (showDraftsSheet && pendingDrafts.isNotEmpty()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDraftsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Captured alerts (${pendingDrafts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = {
                            showDraftsSheet = false
                            onDismissAllDrafts()
                        }
                    ) {
                        Text("Clear all")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(pendingDrafts, key = { it.id }) { draft ->
                        CapturedDraftSheetRow(
                            draft = draft,
                            onConfirm = { onConfirmDraft(draft) },
                            onEdit = {
                                showDraftsSheet = false
                                onEditDraft(draft)
                            },
                            onDismiss = { onDismissDraft(draft.id) }
                        )
                    }
                }
            }
        }
    }

    if (showCapDialog) {
        MonthlyCapDialog(
            currentCapPaise = paceSummary?.monthlyCapPaise ?: 0L,
            localCurrency = localCurrency,
            onSave = onSetMonthlyCap,
            onDismiss = { showCapDialog = false }
        )
    }
}

@Composable
private fun CapturedDraftBanner(
    draft: CapturedDraftEntity,
    totalCount: Int,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    onViewAll: () -> Unit
) {
    val accent = if (draft.entryType == EntryType.ADD_MONEY) {
        OneNumberTheme.colors.credit
    } else {
        OneNumberTheme.colors.debit
    }
    val amountLabel = CurrencyFormatter.formatPaise(draft.amountPaise, draft.effectiveCurrency)
    val prefix = if (draft.entryType == EntryType.ADD_MONEY) "Received" else "Spent"
    val detailLine = buildString {
        if (draft.merchantNote.isNotBlank()) {
            append(draft.merchantNote)
            append(" · ")
        }
        append(draft.paymentType.label)
        if (draft.sourceLabel.isNotBlank()) {
            append(" · ")
            append(draft.sourceLabel)
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(0.92f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$prefix $amountLabel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss captured alert",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = detailLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(12.dp),
                    color = OneNumberTheme.colors.credit,
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                ) {
                    Text(
                        text = "Confirm",
                        style = MaterialTheme.typography.labelLarge,
                        color = OneNumberTheme.colors.onCredit,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Surface(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (totalCount > 1) {
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = onViewAll,
                        modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                    ) {
                        Text("All ($totalCount)")
                    }
                }
            }
        }
    }
}

@Composable
private fun CapturedDraftSheetRow(
    draft: CapturedDraftEntity,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = if (draft.entryType == EntryType.ADD_MONEY) {
        OneNumberTheme.colors.credit
    } else {
        OneNumberTheme.colors.debit
    }
    val amountLabel = CurrencyFormatter.formatPaise(draft.amountPaise, draft.effectiveCurrency)
    val prefix = if (draft.entryType == EntryType.ADD_MONEY) "Received" else "Spent"
    val timeLabel = DateTimeUtils.formatTime(draft.timestampMillis, ZoneId.systemDefault())
    val metaLine = listOfNotNull(
        draft.merchantNote.takeIf { it.isNotBlank() },
        draft.paymentType.label,
        draft.sourceLabel.takeIf { it.isNotBlank() },
        timeLabel
    ).joinToString(" · ")

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$prefix $amountLabel",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(12.dp),
                    color = OneNumberTheme.colors.credit,
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                ) {
                    Text(
                        text = "Confirm",
                        style = MaterialTheme.typography.labelLarge,
                        color = OneNumberTheme.colors.onCredit,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                ) {
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
