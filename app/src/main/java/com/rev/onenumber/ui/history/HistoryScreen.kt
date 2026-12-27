package com.rev.onenumber.ui.history

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.CsvShareHelper
import com.rev.onenumber.util.CurrencyFormatter
import com.rev.onenumber.util.DateTimeUtils
import com.rev.onenumber.util.HistoryGrouping
import com.rev.onenumber.util.SpendBar
import com.rev.onenumber.util.SpendChartHelper
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private enum class ChartPeriod(val label: String) {
    DAY("Per day"),
    MONTH("Per month")
}

@OptIn(ExperimentalMaterial3Api::class)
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

    val filteredSpends = remember(spends, searchQuery, searchVisible) {
        val q = if (searchVisible) searchQuery.trim().lowercase(Locale.US) else ""
        if (q.isEmpty()) {
            spends
        } else {
            spends.filter { spend ->
                spend.note.lowercase(Locale.US).contains(q) ||
                    spend.paymentType.label.lowercase(Locale.US).contains(q) ||
                    spend.effectiveLocalCurrency.code.lowercase(Locale.US).contains(q) ||
                    spend.effectiveEntryCurrency.code.lowercase(Locale.US).contains(q) ||
                    (spend.entryType == EntryType.ADD_MONEY && "money added".contains(q))
            }
        }
    }

    val groups = remember(filteredSpends, today) {
        HistoryGrouping.groupByDay(filteredSpends, today, zoneId)
    }
    var editingSpend by remember { mutableStateOf<SpendEntity?>(null) }
    var showGraph by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showGraph) {
        showGraph = false
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val wrote = CsvShareHelper.writeCsvToUri(context, uri, spends, localCurrency)
            if (wrote) {
                val noun = if (spends.size == 1) "entry" else "entries"
                snackbarHostState.showSnackbar("Exported ${spends.size} $noun")
            } else {
                snackbarHostState.showSnackbar("Could not save CSV file")
            }
        }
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
                            onSuppressNextLock()
                            exportCsvLauncher.launch(CsvShareHelper.defaultFilename())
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

            if (showGraph) {
                SpendGraphSection(
                    spends = spends,
                    today = today,
                    localCurrency = localCurrency,
                    zoneId = zoneId
                )
            } else if (groups.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchVisible && searchQuery.isNotBlank()) {
                            "No matching entries"
                        } else {
                            "No entries yet"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
