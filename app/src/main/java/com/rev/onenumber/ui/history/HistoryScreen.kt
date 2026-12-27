package com.rev.onenumber.ui.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.CsvShareHelper
import com.rev.onenumber.util.CurrencyFormatter
import com.rev.onenumber.util.DateTimeUtils
import com.rev.onenumber.util.HistoryDateFilter
import com.rev.onenumber.util.HistoryFilterHelper
import com.rev.onenumber.util.HistoryFilterState
import com.rev.onenumber.util.HistoryGrouping
import com.rev.onenumber.util.HistorySortOrder
import com.rev.onenumber.util.SpendBar
import com.rev.onenumber.util.SpendChartHelper
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.ZoneId

private enum class ChartPeriod(val label: String) {
    DAY("Per day"),
    MONTH("Per month")
}

private enum class HistoryControlSheet {
    DATE_FILTER,
    PAYMENT_FILTER,
    SORT_BY
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    spends: List<SpendEntity>,
    today: LocalDate,
    localCurrency: AppCurrency = AppCurrency.INR,
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    onSuppressNextLock: () -> Unit,
    onUpdateSpend: (SpendEntity) -> Unit,
    onDeleteSpend: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val zoneId = remember { ZoneId.systemDefault() }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dateFilterName by rememberSaveable { mutableStateOf(HistoryDateFilter.ALL.name) }
    var customStartEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEndEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var paymentFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    var sortOrderName by rememberSaveable { mutableStateOf(HistorySortOrder.NEWEST_FIRST.name) }
    var activeControlSheet by remember { mutableStateOf<HistoryControlSheet?>(null) }
    var showCustomDateDialog by remember { mutableStateOf(false) }

    val dateFilter = remember(dateFilterName) {
        runCatching { HistoryDateFilter.valueOf(dateFilterName) }.getOrDefault(HistoryDateFilter.ALL)
    }
    val paymentFilter = remember(paymentFilterName) {
        paymentFilterName?.let { name -> runCatching { PaymentType.valueOf(name) }.getOrNull() }
    }
    val sortOrder = remember(sortOrderName) {
        runCatching { HistorySortOrder.valueOf(sortOrderName) }.getOrDefault(HistorySortOrder.NEWEST_FIRST)
    }
    val customStartDate = remember(customStartEpochDay) { customStartEpochDay?.let(LocalDate::ofEpochDay) }
    val customEndDate = remember(customEndEpochDay) { customEndEpochDay?.let(LocalDate::ofEpochDay) }

    val filterState = remember(
        searchVisible,
        searchQuery,
        dateFilter,
        customStartDate,
        customEndDate,
        paymentFilter,
        sortOrder
    ) {
        HistoryFilterState(
            query = if (searchVisible) searchQuery else "",
            dateFilter = dateFilter,
            customStartDate = customStartDate,
            customEndDate = customEndDate,
            paymentFilter = paymentFilter,
            sortOrder = sortOrder
        )
    }

    fun clearAllFilters() {
        searchQuery = ""
        dateFilterName = HistoryDateFilter.ALL.name
        customStartEpochDay = null
        customEndEpochDay = null
        paymentFilterName = null
        sortOrderName = HistorySortOrder.NEWEST_FIRST.name
    }

    val filteredSpends = remember(spends, filterState, today, zoneId) {
        HistoryFilterHelper.filterAndSort(
            spends = spends,
            state = filterState,
            today = today,
            zoneId = zoneId
        )
    }

    val groups = remember(filteredSpends, today, sortOrder, zoneId) {
        if (sortOrder.isAmountSort) {
            emptyList()
        } else {
            HistoryGrouping.groupByDay(filteredSpends, today, zoneId)
        }
    }
    var editingSpend by remember { mutableStateOf<SpendEntity?>(null) }
    var showGraph by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showGraph) {
        showGraph = false
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (showGraph) {
                                showGraph = false
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = if (showGraph) "Spend graph" else "History",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!showGraph) {
                        IconButton(
                            onClick = {
                                if (searchVisible) {
                                    searchVisible = false
                                    searchQuery = ""
                                } else {
                                    searchVisible = true
                                }
                            },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                                contentDescription = if (searchVisible) "Close search" else "Search history",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val entriesToExport = if (showGraph) spends else filteredSpends
                            scope.launch {
                                if (entriesToExport.isEmpty()) {
                                    snackbarHostState.showSnackbar("No entries to export")
                                    return@launch
                                }
                                val result = CsvShareHelper.exportCsvToDefaultFolder(
                                    context = context,
                                    entries = entriesToExport,
                                    currency = localCurrency
                                )
                                if (result != null) {
                                    val noun = if (result.entryCount == 1) "entry" else "entries"
                                    val action = snackbarHostState.showSnackbar(
                                        message = "Saved ${result.entryCount} $noun to ${result.displayPath}",
                                        actionLabel = "Share",
                                        duration = SnackbarDuration.Long
                                    )
                                    if (action == SnackbarResult.ActionPerformed) {
                                        onSuppressNextLock()
                                        val shareIntent = CsvShareHelper.buildShareIntentForUri(
                                            uri = result.uri,
                                            filename = result.filename
                                        )
                                        runCatching { context.startActivity(shareIntent) }
                                    }
                                } else {
                                    snackbarHostState.showSnackbar("Could not save CSV file")
                                }
                            }
                        },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = "Export to CSV",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = { showGraph = !showGraph },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = if (showGraph) Icons.AutoMirrored.Outlined.FormatListBulleted else Icons.AutoMirrored.Outlined.ShowChart,
                            contentDescription = if (showGraph) "Show list" else "Show spend graph",
                            tint = if (showGraph) {
                                MaterialTheme.colorScheme.onBackground
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!showGraph && searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = { Text("Search paid for, card, currency...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(imageVector = Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp)
                )
            }

            if (!showGraph) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SymbolControlPill(
                        icon = Icons.Outlined.DateRange,
                        contentDescription = "Filter by date",
                        active = dateFilter != HistoryDateFilter.ALL,
                        onClick = { activeControlSheet = HistoryControlSheet.DATE_FILTER }
                    )

                    SymbolControlPill(
                        icon = paymentFilterIcon(paymentFilter),
                        contentDescription = "Filter by payment",
                        active = paymentFilter != null,
                        onClick = { activeControlSheet = HistoryControlSheet.PAYMENT_FILTER }
                    )

                    SymbolControlPill(
                        icon = Icons.Outlined.SwapVert,
                        contentDescription = "Sort entries",
                        active = sortOrder != HistorySortOrder.NEWEST_FIRST,
                        onClick = { activeControlSheet = HistoryControlSheet.SORT_BY }
                    )

                    if (filterState.hasNonDefaultFilters) {
                        SymbolControlPill(
                            icon = Icons.Outlined.Close,
                            contentDescription = "Clear filters",
                            active = false,
                            onClick = ::clearAllFilters
                        )
                    }
                }
            }

            if (showGraph) {
                SpendGraphSection(
                    spends = spends,
                    today = today,
                    localCurrency = localCurrency,
                    zoneId = zoneId
                )
            } else if (filteredSpends.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (filterState.hasNonDefaultFilters) {
                                "No matching entries"
                            } else {
                                "No entries yet"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (filterState.hasNonDefaultFilters) {
                            Spacer(modifier = Modifier.height(8.dp))
                            IconButton(onClick = ::clearAllFilters) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Reset filters",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            } else if (sortOrder.isAmountSort) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(
                        items = filteredSpends,
                        key = { it.id }
                    ) { spend ->
                        val dateLabel = DateTimeUtils.formatGroupHeader(
                            date = DateTimeUtils.localDateOf(spend.timestampMillis, zoneId),
                            today = today
                        )
                        val timeLabel = DateTimeUtils.formatTime(spend.timestampMillis, zoneId)
                        HistoryRow(
                            spend = spend,
                            timeText = "$dateLabel · $timeLabel",
                            onClick = { editingSpend = spend }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    groups.forEach { group ->
                        item(key = "header_${group.header}") {
                            Text(
                                text = group.header,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = 20.dp,
                                    bottom = 8.dp
                                )
                            )
                        }
                        items(
                            items = group.items,
                            key = { it.id }
                        ) { spend ->
                            HistoryRow(
                                spend = spend,
                                timeText = DateTimeUtils.formatTime(spend.timestampMillis, zoneId),
                                onClick = { editingSpend = spend }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 24.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            )
                        }
                    }
                }
            }
        }
    }

    val controlSheet = activeControlSheet
    if (controlSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeControlSheet = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            when (controlSheet) {
                HistoryControlSheet.DATE_FILTER -> {
                    DateFilterSheetContent(
                        selectedFilter = dateFilter,
                        customRangeSummary = if (dateFilter == HistoryDateFilter.CUSTOM && customStartDate != null) {
                            HistoryFilterHelper.formatRangeSummary(customStartDate, customEndDate)
                        } else {
                            null
                        },
                        onSelectPreset = { chosen ->
                            dateFilterName = chosen.name
                            customStartEpochDay = null
                            customEndEpochDay = null
                            activeControlSheet = null
                        },
                        onOpenCustomPicker = {
                            activeControlSheet = null
                            showCustomDateDialog = true
                        }
                    )
                }

                HistoryControlSheet.PAYMENT_FILTER -> {
                    val options = listOf<PaymentType?>(null) + PaymentType.entries
                    OptionSelectionSheetContent(
                        title = "Filter by payment",
                        options = options.map { option ->
                            Triple(option, option?.label ?: "All payments", null)
                        },
                        selected = paymentFilter,
                        onSelect = { chosen ->
                            paymentFilterName = chosen?.name
                            activeControlSheet = null
                        }
                    )
                }

                HistoryControlSheet.SORT_BY -> {
                    OptionSelectionSheetContent(
                        title = "Sort by",
                        options = HistorySortOrder.entries.map { option ->
                            Triple(option, option.label, null)
                        },
                        selected = sortOrder,
                        onSelect = { chosen ->
                            sortOrderName = chosen.name
                            activeControlSheet = null
                        }
                    )
                }
            }
        }
    }

    if (showCustomDateDialog) {
        CustomDateRangeDialog(
            initialStartDate = if (dateFilter == HistoryDateFilter.CUSTOM) customStartDate else null,
            initialEndDate = if (dateFilter == HistoryDateFilter.CUSTOM) customEndDate else null,
            onDismiss = { showCustomDateDialog = false },
            onApply = { start, end ->
                customStartEpochDay = start.toEpochDay()
                customEndEpochDay = end.toEpochDay()
                dateFilterName = HistoryDateFilter.CUSTOM.name
                showCustomDateDialog = false
            },
            onResetToAll = {
                dateFilterName = HistoryDateFilter.ALL.name
                customStartEpochDay = null
                customEndEpochDay = null
                showCustomDateDialog = false
            }
        )
    }

    val target = editingSpend
    if (target != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingSpend = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            EditSpendSheetContent(
                spend = target,
                onSave = { updated ->
                    onUpdateSpend(updated)
                    editingSpend = null
                },
                onDelete = {
                    onDeleteSpend(target.id)
                    editingSpend = null
                }
            )
        }
    }
}

private fun paymentFilterIcon(paymentType: PaymentType?): ImageVector {
    return when (paymentType) {
        null -> Icons.Outlined.AccountBalanceWallet
        PaymentType.UPI -> Icons.Outlined.QrCode2
        PaymentType.CASH -> Icons.Outlined.Payments
        PaymentType.DEBIT_CARD, PaymentType.CREDIT_CARD -> Icons.Outlined.CreditCard
    }
}

@Composable
private fun SymbolControlPill(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        border = if (active) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.size(width = 50.dp, height = 40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateFilterSheetContent(
    selectedFilter: HistoryDateFilter,
    customRangeSummary: String?,
    onSelectPreset: (HistoryDateFilter) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    val presets = remember {
        listOf(
            HistoryDateFilter.ALL,
            HistoryDateFilter.TODAY,
            HistoryDateFilter.YESTERDAY,
            HistoryDateFilter.LAST_7_DAYS,
            HistoryDateFilter.THIS_MONTH,
            HistoryDateFilter.LAST_30_DAYS
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = "Filter by date",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { preset ->
                val isSelected = selectedFilter == preset
                Surface(
                    onClick = { onSelectPreset(preset) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            onClick = onOpenCustomPicker,
            shape = RoundedCornerShape(16.dp),
            color = if (selectedFilter == HistoryDateFilter.CUSTOM) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            border = BorderStroke(
                1.dp,
                if (selectedFilter == HistoryDateFilter.CUSTOM) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                    Column {
                        Text(
                            text = "Custom date range",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = customRangeSummary ?: "Choose start & end dates on calendar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (selectedFilter == HistoryDateFilter.CUSTOM) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomDateRangeDialog(
    initialStartDate: LocalDate?,
    initialEndDate: LocalDate?,
    onDismiss: () -> Unit,
    onApply: (LocalDate, LocalDate) -> Unit,
    onResetToAll: () -> Unit
) {
    val dateRangePickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartDate?.let(HistoryFilterHelper::localDateToUtcMillis),
        initialSelectedEndDateMillis = initialEndDate?.let(HistoryFilterHelper::localDateToUtcMillis)
    )
    val startDate = dateRangePickerState.selectedStartDateMillis?.let(HistoryFilterHelper::utcMillisToLocalDate)
    val endDate = dateRangePickerState.selectedEndDateMillis?.let(HistoryFilterHelper::utcMillisToLocalDate)
    val rangeSummary = HistoryFilterHelper.formatRangeSummary(startDate, endDate)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 12.dp)
            ) {
                Text(
                    text = rangeSummary,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                DateRangePicker(
                    state = dateRangePickerState,
                    title = null,
                    headline = null,
                    showModeToggle = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 470.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            if (startDate != null) {
                                dateRangePickerState.setSelection(null, null)
                            } else {
                                onResetToAll()
                            }
                        }
                    ) {
                        Text(if (startDate != null) "Clear" else "All dates")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val resolvedStart = startDate ?: return@Button
                                val resolvedEnd = endDate ?: resolvedStart
                                val normalizedStart = if (resolvedStart.isAfter(resolvedEnd)) resolvedEnd else resolvedStart
                                val normalizedEnd = if (resolvedStart.isAfter(resolvedEnd)) resolvedStart else resolvedEnd
                                onApply(normalizedStart, normalizedEnd)
                            },
                            enabled = startDate != null,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Apply")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> OptionSelectionSheetContent(
    title: String,
    options: List<Triple<T, String, String?>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
        )
        options.forEachIndexed { index, (value, label, subtitle) ->
            val isSelected = value == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(value) }
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (subtitle != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isSelected) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (index < options.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun SpendGraphSection(
    spends: List<SpendEntity>,
    today: LocalDate,
    localCurrency: AppCurrency,
    zoneId: ZoneId
) {
    var period by remember { mutableStateOf(ChartPeriod.DAY) }
    val bars = remember(spends, today, period, localCurrency.code) {
        when (period) {
            ChartPeriod.DAY -> SpendChartHelper.buildDailyBars(
                spends = spends,
                today = today,
                daysCount = 14,
                zoneId = zoneId,
                localCurrencyCode = localCurrency.code
            )
            ChartPeriod.MONTH -> SpendChartHelper.buildMonthlyBars(
                spends = spends,
                today = today,
                monthsCount = 6,
                zoneId = zoneId,
                localCurrencyCode = localCurrency.code
            )
        }
    }
    var selectedIndex by remember(period, bars.size) {
        mutableIntStateOf((bars.size - 1).coerceAtLeast(0))
    }

    val totalPaise = remember(bars) { bars.sumOf { it.amountPaise } }
    val selectedBar = bars.getOrNull(selectedIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChartPeriod.entries.forEach { option ->
                val selected = period == option
                Surface(
                    onClick = { period = option },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = option.label,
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

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = if (period == ChartPeriod.DAY) "Last 14 days" else "Last 6 months",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = CurrencyFormatter.formatPaise(totalPaise, localCurrency),
            style = MaterialTheme.typography.headlineMedium,
            color = if (totalPaise > 0L) OneNumberTheme.colors.debit else MaterialTheme.colorScheme.onBackground
        )

        if (selectedBar != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${selectedBar.fullLabel} · ${CurrencyFormatter.formatPaise(selectedBar.amountPaise, localCurrency)}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        if (totalPaise == 0L) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No spends in this period",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            SpendLineChart(
                bars = bars,
                selectedIndex = selectedIndex,
                onSelectIndex = { selectedIndex = it }
            )
        }
    }
}

@Composable
private fun SpendLineChart(
    bars: List<SpendBar>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val maxPaise = remember(bars) { bars.maxOfOrNull { it.amountPaise }?.coerceAtLeast(1L) ?: 1L }
    val lineColor = OneNumberTheme.colors.debit
    val pointSurfaceColor = MaterialTheme.colorScheme.background
    val baselineColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .pointerInput(bars) {
                    detectTapGestures { offset ->
                        if (bars.isNotEmpty() && size.width > 0) {
                            val slotWidth = size.width.toFloat() / bars.size
                            val idx = (offset.x / slotWidth).toInt().coerceIn(0, bars.lastIndex)
                            onSelectIndex(idx)
                        }
                    }
                }
        ) {
            val count = bars.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val chartTop = 16f
            val chartBottom = size.height - 8f
            val usableHeight = (chartBottom - chartTop).coerceAtLeast(1f)

            drawLine(
                color = baselineColor,
                start = Offset(0f, chartBottom),
                end = Offset(size.width, chartBottom),
                strokeWidth = 2f
            )

            val points = bars.mapIndexed { index, bar ->
                val x = index * slotWidth + slotWidth / 2f
                val ratio = bar.amountPaise.toFloat() / maxPaise.toFloat()
                val y = chartBottom - (usableHeight * ratio)
                Offset(x, y)
            }

            if (points.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(points.first().x, chartBottom)
                    points.forEach { pt -> lineTo(pt.x, pt.y) }
                    lineTo(points.last().x, chartBottom)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.20f), lineColor.copy(alpha = 0.0f)),
                        startY = chartTop,
                        endY = chartBottom
                    )
                )

                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            points.forEachIndexed { index, pt ->
                if (index == selectedIndex) {
                    drawLine(
                        color = lineColor.copy(alpha = 0.25f),
                        start = Offset(pt.x, chartTop),
                        end = Offset(pt.x, chartBottom),
                        strokeWidth = 2f
                    )
                    drawCircle(color = lineColor, radius = 11f, center = pt)
                    drawCircle(color = pointSurfaceColor, radius = 5f, center = pt)
                } else {
                    drawCircle(color = lineColor.copy(alpha = 0.7f), radius = 5.5f, center = pt)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEachIndexed { index, bar ->
                val showLabel = bars.size <= 7 || index == 0 || index == bars.lastIndex || index == selectedIndex || index % 3 == 0
                Text(
                    text = if (showLabel) bar.label else "",
                    fontSize = 11.sp,
                    color = if (index == selectedIndex) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HistoryRow(
    spend: SpendEntity,
    timeText: String,
    onClick: () -> Unit
) {
    val isAddMoney = spend.entryType == EntryType.ADD_MONEY
    val entryLocalCurrency = spend.effectiveLocalCurrency
    val title = if (isAddMoney) {
        "Money added · ${spend.paymentType.label}"
    } else {
        "${spend.note.ifBlank { "Spend" }} · ${spend.paymentType.label}"
    }
    val amountText = if (isAddMoney) {
        "+${CurrencyFormatter.formatPaise(spend.amountPaise, entryLocalCurrency)}"
    } else {
        CurrencyFormatter.formatPaise(spend.amountPaise, entryLocalCurrency)
    }
    val foreignEntryLine = if (spend.hasDifferentEntryCurrency) {
        val verb = if (isAddMoney) "Added" else "Paid"
        "$verb ${CurrencyFormatter.formatPaise(spend.effectiveEntryAmountPaise, spend.effectiveEntryCurrency)} ${spend.effectiveEntryCurrency.code}"
    } else {
        null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleMedium,
                color = if (isAddMoney) OneNumberTheme.colors.credit else OneNumberTheme.colors.debit
            )
            if (foreignEntryLine != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = foreignEntryLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EditSpendSheetContent(
    spend: SpendEntity,
    onSave: (SpendEntity) -> Unit,
    onDelete: () -> Unit
) {
    val isAddMoney = spend.entryType == EntryType.ADD_MONEY
    val entryLocalCurrency = spend.effectiveLocalCurrency
    var amountText by remember(spend) {
        mutableStateOf(
            if (spend.amountPaise % 100L == 0L) {
                (spend.amountPaise / 100L).toString()
            } else {
                BigDecimal(spend.amountPaise).divide(BigDecimal(100)).toPlainString()
            }
        )
    }
    var paymentType by remember(spend) { mutableStateOf(spend.paymentType) }
    var paidForText by remember(spend) { mutableStateOf(spend.note) }

    val parsedPaise = parseRupeesToPaise(amountText)
    val canSave = parsedPaise != null && parsedPaise > 0L

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = if (isAddMoney) "Edit added money" else "Edit spend",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = amountText,
            onValueChange = { next ->
                if (next.length <= 10 && next.all { it.isDigit() || it == '.' } && next.count { it == '.' } <= 1) {
                    amountText = next
                }
            },
            prefix = { Text("${entryLocalCurrency.symbol} ") },
            label = { Text("Amount (${entryLocalCurrency.code})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isAddMoney) "Added via" else "Paid by",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        val paymentRows = listOf(
            listOf(PaymentType.UPI, PaymentType.CASH),
            listOf(PaymentType.DEBIT_CARD, PaymentType.CREDIT_CARD)
        )
        paymentRows.forEachIndexed { pIdx, pRow ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pRow.forEach { option ->
                    val selected = paymentType == option
                    Surface(
                        onClick = { paymentType = option },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (selected) "● ${option.label}" else option.label,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (pIdx == 0) Spacer(modifier = Modifier.height(8.dp))
        }

        if (!isAddMoney) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = paidForText,
                onValueChange = { if (it.length <= 60) paidForText = it },
                label = { Text("Paid for") },
                placeholder = { Text("Coffee, groceries, cab... (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDelete) {
                Text(
                    text = "Delete",
                    style = MaterialTheme.typography.labelLarge,
                    color = OneNumberTheme.colors.debit
                )
            }

            Button(
                onClick = {
                    val paise = parsedPaise ?: return@Button
                    if (paise > 0L) {
                        val cleanNote = if (!isAddMoney) paidForText.trim() else ""
                        onSave(
                            spend.copy(
                                amountPaise = paise,
                                paymentType = paymentType,
                                note = cleanNote
                            )
                        )
                    }
                },
                enabled = canSave,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Save")
            }
        }
    }
}

internal fun parseRupeesToPaise(input: String): Long? {
    val trimmed = input.trim()
    if (trimmed.isEmpty() || trimmed == ".") return null
    return try {
        val paise = BigDecimal(trimmed)
            .multiply(BigDecimal(100))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        if (paise > 0L) paise else null
    } catch (_: NumberFormatException) {
        null
    } catch (_: ArithmeticException) {
        null
    }
}
