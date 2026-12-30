package com.rev.onenumber.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rev.onenumber.capture.NotificationAccessHelper
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.AppUpdateRelease
import com.rev.onenumber.data.ReminderTime
import com.rev.onenumber.data.SecuritySettings
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.data.SpendRepository
import com.rev.onenumber.data.UpdateCheckOutcome
import com.rev.onenumber.reminder.ReminderScheduler
import com.rev.onenumber.reminder.ReminderWorker
import com.rev.onenumber.ui.components.CurrencyPickerSheet
import com.rev.onenumber.ui.components.MonthlyCapDialog
import com.rev.onenumber.ui.lock.PinDotsRow
import com.rev.onenumber.ui.lock.PinKeypad
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.BiometricHelper
import com.rev.onenumber.util.BiometricStatus
import com.rev.onenumber.util.CsvImporter
import com.rev.onenumber.util.CsvShareHelper
import com.rev.onenumber.util.CurrencyConverter
import com.rev.onenumber.util.CurrencyFormatter
import com.rev.onenumber.util.FxRatesSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class PinFlowMode {
    CREATE,
    CONFIRM_CREATE,
    VERIFY_DISABLE,
    VERIFY_FOR_CHANGE
}

private enum class CurrencyPickerTarget {
    ACTIVE,
    LOCAL
}

@Composable
private fun calmSwitchColors(): SwitchColors {
    val isDark = OneNumberTheme.colors.isDark
    val credit = OneNumberTheme.colors.credit
    return SwitchDefaults.colors(
        checkedThumbColor = if (isDark) Color(0xFF0D0D0D) else Color(0xFFF3F1ED),
        checkedTrackColor = credit,
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = if (isDark) Color(0xFFD4D4D4) else Color(0xFFF3F1ED),
        uncheckedTrackColor = if (isDark) Color(0xFF2C2C2C) else Color(0xFFCCCAC3),
        uncheckedBorderColor = if (isDark) Color(0xFF5A5A5A) else Color(0xFF83817A),
        disabledCheckedThumbColor = if (isDark) Color(0xFF0D0D0D) else Color(0xFFF3F1ED),
        disabledCheckedTrackColor = credit.copy(alpha = 0.5f),
        disabledUncheckedThumbColor = if (isDark) Color(0xFF707070) else Color(0xFFE5E3DE),
        disabledUncheckedTrackColor = if (isDark) Color(0xFF1F1F1F) else Color(0xFFDCDAD4),
        disabledUncheckedBorderColor = if (isDark) Color(0xFF3A3A3A) else Color(0xFFA8A69F)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    reminderEnabled: Boolean,
    reminderTime: ReminderTime = ReminderTime(),
    notificationPermissionAsked: Boolean = false,
    currency: AppCurrency,
    localCurrency: AppCurrency = currency,
    fxRates: FxRatesSnapshot = FxRatesSnapshot(),
    isRefreshingRates: Boolean = false,
    securitySettings: SecuritySettings,
    autoCaptureEnabled: Boolean = false,
    monthlyCapPaise: Long = 0L,
    currentVersionName: String = "1.2.0",
    autoUpdateCheckEnabled: Boolean = false,
    availableUpdate: AppUpdateRelease? = null,
    isCheckingUpdate: Boolean = false,
    onBack: () -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onSetReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onMarkNotificationPermissionAsked: () -> Unit = {},
    onSetAutoCaptureEnabled: (Boolean) -> Unit = {},
    onSetMonthlyCap: (Long) -> Unit = {},
    onSetAutoUpdateCheckEnabled: (Boolean) -> Unit = {},
    onCheckForUpdates: suspend () -> UpdateCheckOutcome = { UpdateCheckOutcome.UpToDate },
    onSetCurrency: (AppCurrency) -> Unit,
    onSetLocalCurrency: (AppCurrency) -> Unit = {},
    onRefreshRates: suspend () -> Boolean = { false },
    onSetPin: (String) -> Unit,
    onClearPin: () -> Unit,
    onVerifyPin: suspend (String) -> Boolean,
    onSetFingerprintEnabled: (Boolean) -> Unit,
    onSuppressNextLock: () -> Unit,
    onLoadSpendsForExport: suspend () -> List<SpendEntity>,
    onImportCsv: suspend (List<SpendEntity>) -> SpendRepository.CsvImportSummary = { SpendRepository.CsvImportSummary(0, 0) }
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val biometricStatus = remember { BiometricHelper.getStatus(context) }

    var activeCurrencyPicker by remember { mutableStateOf<CurrencyPickerTarget?>(null) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var showNotificationSettingsDialog by remember { mutableStateOf(false) }
    var channelOnlyBlockedInDialog by remember { mutableStateOf(false) }
    var enableReminderAfterPermission by remember { mutableStateOf(false) }
    var pendingEnableReminderFromSettings by rememberSaveable { mutableStateOf(false) }
    var notificationsAllowed by remember {
        mutableStateOf(ReminderWorker.areNotificationsEnabled(context))
    }
    var notificationAccessGranted by remember {
        mutableStateOf(NotificationAccessHelper.hasNotificationAccess(context))
    }
    var showAutoCaptureAccessDialog by remember { mutableStateOf(false) }
    var pendingEnableAutoCaptureFromSettings by rememberSaveable { mutableStateOf(false) }
    var showCapDialog by remember { mutableStateOf(false) }
    var showUpdateReleaseDialog by remember { mutableStateOf(false) }
    var activePinFlow by remember { mutableStateOf<PinFlowMode?>(null) }
    var firstEntryPin by remember { mutableStateOf("") }
    var pinDigits by remember { mutableStateOf("") }
    var pinHint by remember { mutableStateOf("") }

    fun enableReminderAndNotify() {
        notificationsAllowed = ReminderWorker.areNotificationsEnabled(context)
        onSetReminderEnabled(true)
        ReminderScheduler.scheduleDaily(context, reminderTime.hour, reminderTime.minute)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Reminder set for ${reminderTime.formatLabel()}",
                actionLabel = "Test"
            )
            if (result == SnackbarResult.ActionPerformed) {
                ReminderWorker.postReminderNotification(context)
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowAllowed = ReminderWorker.areNotificationsEnabled(context)
                notificationsAllowed = nowAllowed
                if (nowAllowed && pendingEnableReminderFromSettings) {
                    pendingEnableReminderFromSettings = false
                    enableReminderAndNotify()
                }
                val nowAccessGranted = NotificationAccessHelper.hasNotificationAccess(context)
                notificationAccessGranted = nowAccessGranted
                if (nowAccessGranted && pendingEnableAutoCaptureFromSettings) {
                    pendingEnableAutoCaptureFromSettings = false
                    onSetAutoCaptureEnabled(true)
                    scope.launch {
                        snackbarHostState.showSnackbar("Offline auto-capture enabled")
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openAppNotificationSettings(channelOnly: Boolean = false) {
        onSuppressNextLock()
        val channelIntent = if (channelOnly) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, ReminderWorker.CHANNEL_ID)
            }
        } else {
            null
        }
        val appIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        if (channelIntent != null && runCatching { context.startActivity(channelIntent) }.isSuccess) {
            return
        }
        runCatching { context.startActivity(appIntent) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val nowAllowed = granted && ReminderWorker.areNotificationsEnabled(context)
        notificationsAllowed = nowAllowed
        val shouldEnableReminder = enableReminderAfterPermission
        enableReminderAfterPermission = false

        if (nowAllowed) {
            pendingEnableReminderFromSettings = false
            if (shouldEnableReminder) {
                enableReminderAndNotify()
            } else {
                scope.launch { snackbarHostState.showSnackbar("Notifications allowed") }
            }
        } else {
            if (shouldEnableReminder) {
                onSetReminderEnabled(false)
                ReminderScheduler.cancel(context)
            }
            pendingEnableReminderFromSettings = shouldEnableReminder
            channelOnlyBlockedInDialog = ReminderWorker.isChannelBlocked(context)
            showNotificationSettingsDialog = true
        }
    }

    fun requestNotificationPermission(enableReminderOnGrant: Boolean) {
        enableReminderAfterPermission = enableReminderOnGrant
        if (ReminderWorker.areNotificationsEnabled(context)) {
            notificationsAllowed = true
            enableReminderAfterPermission = false
            pendingEnableReminderFromSettings = false
            if (enableReminderOnGrant) {
                enableReminderAndNotify()
            } else {
                openAppNotificationSettings()
            }
            return
        }

        val hasRuntimePermission = ReminderWorker.hasPostNotificationPermission(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasRuntimePermission) {
            val canShowSystemPrompt = !notificationPermissionAsked ||
                (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS
                ))
            if (canShowSystemPrompt) {
                onMarkNotificationPermissionAsked()
                onSuppressNextLock()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                enableReminderAfterPermission = false
                pendingEnableReminderFromSettings = enableReminderOnGrant
                channelOnlyBlockedInDialog = false
                showNotificationSettingsDialog = true
            }
        } else {
            enableReminderAfterPermission = false
            pendingEnableReminderFromSettings = enableReminderOnGrant
            channelOnlyBlockedInDialog = ReminderWorker.isChannelBlocked(context)
            showNotificationSettingsDialog = true
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val rawCsv = CsvShareHelper.readTextFromUri(context, uri)
            if (rawCsv == null) {
                snackbarHostState.showSnackbar("Could not read CSV file")
                return@launch
            }
            val parsed = withContext(Dispatchers.Default) {
                CsvImporter.parseCsv(rawCsv, defaultLocalCurrency = localCurrency)
            }
            if (parsed.entries.isEmpty()) {
                val msg = if (parsed.skippedInvalidRows > 0) {
                    "No valid entries found in CSV"
                } else {
                    "CSV file has no entries"
                }
                snackbarHostState.showSnackbar(msg)
                return@launch
            }
            val summary = onImportCsv(parsed.entries)
            val message = when {
                summary.importedCount > 0 -> {
                    val noun = if (summary.importedCount == 1) "entry" else "entries"
                    buildString {
                        append("Imported ${summary.importedCount} $noun")
                        if (summary.duplicateCount > 0) append(" · ${summary.duplicateCount} duplicates skipped")
                        if (parsed.skippedInvalidRows > 0) append(" · ${parsed.skippedInvalidRows} invalid skipped")
                    }
                }
                summary.duplicateCount > 0 -> {
                    val noun = if (summary.duplicateCount == 1) "entry" else "entries"
                    "All ${summary.duplicateCount} $noun already in history"
                }
                else -> "No entries imported"
            }
            snackbarHostState.showSnackbar(message)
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
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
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
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Reminders Card
                val effectiveReminderChecked = reminderEnabled && notificationsAllowed
                SettingsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Reminders",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            onClick = {
                                if (notificationsAllowed) {
                                    openAppNotificationSettings()
                                } else {
                                    requestNotificationPermission(enableReminderOnGrant = false)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (notificationsAllowed) {
                                OneNumberTheme.colors.credit.copy(alpha = 0.12f)
                            } else {
                                OneNumberTheme.colors.debit.copy(alpha = 0.12f)
                            },
                            modifier = Modifier.semantics { contentDescription = "Reminder alerts" }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = null,
                                    tint = if (notificationsAllowed) OneNumberTheme.colors.credit else OneNumberTheme.colors.debit,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (notificationsAllowed) "Allowed" else "Blocked · Allow",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (notificationsAllowed) OneNumberTheme.colors.credit else OneNumberTheme.colors.debit
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = effectiveReminderChecked,
                                role = Role.Switch,
                                onValueChange = { wantEnabled ->
                                    if (wantEnabled) {
                                        requestNotificationPermission(enableReminderOnGrant = true)
                                    } else {
                                        pendingEnableReminderFromSettings = false
                                        onSetReminderEnabled(false)
                                        ReminderScheduler.cancel(context)
                                    }
                                }
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Daily check-in at ${reminderTime.formatLabel()}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (reminderEnabled && !notificationsAllowed) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Notifications blocked · Tap to allow",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OneNumberTheme.colors.debit
                                )
                            }
                        }

                        Switch(
                            checked = effectiveReminderChecked,
                            onCheckedChange = null,
                            colors = calmSwitchColors()
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, bottom = 16.dp, top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { showReminderTimePicker = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = "Change check-in time",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Check-in time · ${reminderTime.formatLabel()}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (effectiveReminderChecked) {
                            Surface(
                                onClick = {
                                    val posted = ReminderWorker.postReminderNotification(context)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (posted) "Sample reminder sent" else "Could not post notification"
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Test",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // 1b. Auto-capture Card (opt-in offline UPI/bank alert staging)
                val effectiveAutoCaptureChecked = autoCaptureEnabled && notificationAccessGranted
                SettingsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Auto-capture",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            onClick = {
                                if (notificationAccessGranted) {
                                    onSuppressNextLock()
                                    runCatching {
                                        context.startActivity(NotificationAccessHelper.buildNotificationAccessIntent())
                                    }
                                } else {
                                    showAutoCaptureAccessDialog = true
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (notificationAccessGranted) {
                                OneNumberTheme.colors.credit.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = if (notificationAccessGranted) "Access on" else "Off · Allow",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (notificationAccessGranted) {
                                    OneNumberTheme.colors.credit
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = effectiveAutoCaptureChecked,
                                role = Role.Switch,
                                onValueChange = { wantEnabled ->
                                    if (!wantEnabled) {
                                        pendingEnableAutoCaptureFromSettings = false
                                        onSetAutoCaptureEnabled(false)
                                    } else if (NotificationAccessHelper.hasNotificationAccess(context)) {
                                        notificationAccessGranted = true
                                        onSetAutoCaptureEnabled(true)
                                    } else {
                                        pendingEnableAutoCaptureFromSettings = true
                                        showAutoCaptureAccessDialog = true
                                    }
                                }
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Read payment alerts",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "100% offline · Stages UPI, bank & card drafts on Home",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = effectiveAutoCaptureChecked,
                            onCheckedChange = null,
                            colors = calmSwitchColors()
                        )
                    }
                }

                // 2. Currencies Card
                SettingsCard {
                    Text(
                        text = "Currencies",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 4.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeCurrencyPicker = CurrencyPickerTarget.LOCAL }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Local currency (Home)",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Spent this month & History",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatCurrencyBadge(localCurrency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    CardInnerDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeCurrencyPicker = CurrencyPickerTarget.ACTIVE }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Adding currency",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Add spend & Add money",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatCurrencyBadge(currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    CardInnerDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isRefreshingRates) {
                                scope.launch {
                                    val ok = onRefreshRates()
                                    snackbarHostState.showSnackbar(
                                        if (ok) "Exchange rates updated" else "Offline — using cached rates"
                                    )
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val rateLabel = if (isRefreshingRates) {
                            "Updating live rates..."
                        } else {
                            val unitLine = if (currency != localCurrency) {
                                CurrencyConverter.formatUnitRate(currency, localCurrency, fxRates)
                            } else {
                                null
                            }
                            val cacheLabel = if (fxRates.isLive) "Live cached" else "Offline baseline"
                            if (unitLine != null) "$unitLine · $cacheLabel" else "$cacheLabel · Tap to refresh"
                        }
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Exchange rates",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = rateLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh exchange rates",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 2b. Smart Pace Card (Optional monthly guardrail)
                SettingsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Smart pace",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (monthlyCapPaise > 0L) {
                                OneNumberTheme.colors.credit.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = if (monthlyCapPaise > 0L) {
                                    "Cap ${CurrencyFormatter.formatPaise(monthlyCapPaise, localCurrency)}"
                                } else {
                                    "Off"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (monthlyCapPaise > 0L) {
                                    OneNumberTheme.colors.credit
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCapDialog = true }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Monthly spend cap",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Optional guardrail · Shows pace & month-end forecast",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (monthlyCapPaise > 0L) {
                                CurrencyFormatter.formatPaise(monthlyCapPaise, localCurrency)
                            } else {
                                "Set"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // 3. CSV Data Backup Card (Export / Share / Import in one clean bar)
                SettingsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Data backup (CSV)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Documents/Tally",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CsvActionTile(
                            label = "Export",
                            icon = Icons.Outlined.FileDownload,
                            onClick = {
                                scope.launch {
                                    val spends = onLoadSpendsForExport()
                                    if (spends.isEmpty()) {
                                        snackbarHostState.showSnackbar("No entries to export")
                                        return@launch
                                    }
                                    val result = CsvShareHelper.exportCsvToDefaultFolder(
                                        context = context,
                                        entries = spends,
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
                                                .onFailure { snackbarHostState.showSnackbar("No app available to share CSV") }
                                        }
                                    } else {
                                        snackbarHostState.showSnackbar("Could not save CSV file")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )

                        CsvActionTile(
                            label = "Share",
                            icon = Icons.Outlined.Share,
                            onClick = {
                                scope.launch {
                                    val spends = onLoadSpendsForExport()
                                    val shareIntent = CsvShareHelper.buildShareIntent(context, spends, localCurrency)
                                    onSuppressNextLock()
                                    runCatching { context.startActivity(shareIntent) }
                                        .onFailure { snackbarHostState.showSnackbar("No app available to share CSV") }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )

                        CsvActionTile(
                            label = "Import",
                            icon = Icons.Outlined.FileUpload,
                            onClick = {
                                onSuppressNextLock()
                                importCsvLauncher.launch(
                                    arrayOf(
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "application/csv",
                                        "text/plain",
                                        "application/octet-stream"
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 4. App Lock Card
                SettingsCard {
                    Text(
                        text = "App lock",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 4.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = securitySettings.pinEnabled,
                                role = Role.Switch,
                                onValueChange = { wantPin ->
                                    pinDigits = ""
                                    firstEntryPin = ""
                                    if (wantPin) {
                                        pinHint = "Choose a 4-digit PIN"
                                        activePinFlow = PinFlowMode.CREATE
                                    } else {
                                        pinHint = "Enter current PIN to turn off"
                                        activePinFlow = PinFlowMode.VERIFY_DISABLE
                                    }
                                }
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "PIN lock",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (securitySettings.pinEnabled) "4-digit PIN is on" else "Require 4-digit PIN to open",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = securitySettings.pinEnabled,
                            onCheckedChange = null,
                            colors = calmSwitchColors()
                        )
                    }

                    if (securitySettings.pinEnabled) {
                        CardInnerDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    pinDigits = ""
                                    firstEntryPin = ""
                                    pinHint = "Enter current PIN"
                                    activePinFlow = PinFlowMode.VERIFY_FOR_CHANGE
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = "Change PIN",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    CardInnerDivider()

                    val fpToggleEnabled = biometricStatus == BiometricStatus.READY || securitySettings.fingerprintEnabled
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = securitySettings.fingerprintEnabled,
                                enabled = fpToggleEnabled,
                                role = Role.Switch,
                                onValueChange = { wantFp ->
                                    if (!wantFp) {
                                        onSetFingerprintEnabled(false)
                                    } else if (activity != null && biometricStatus == BiometricStatus.READY) {
                                        onSuppressNextLock()
                                        BiometricHelper.showPrompt(
                                            activity = activity,
                                            title = "Enable fingerprint unlock",
                                            subtitle = "Confirm your fingerprint",
                                            negativeButtonText = "Cancel",
                                            onSuccess = {
                                                onSetFingerprintEnabled(true)
                                            },
                                            onCancelOrError = {
                                                onSetFingerprintEnabled(false)
                                            }
                                        )
                                    } else {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Fingerprint is not set up on this phone")
                                        }
                                    }
                                }
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Fingerprint unlock",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (biometricStatus != BiometricStatus.READY) {
                                Text(
                                    text = when (biometricStatus) {
                                        BiometricStatus.NOT_ENROLLED -> "Add a fingerprint in phone Settings first"
                                        BiometricStatus.UNAVAILABLE -> "Not available on this device"
                                        BiometricStatus.READY -> ""
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = securitySettings.fingerprintEnabled,
                            enabled = fpToggleEnabled,
                            onCheckedChange = null,
                            colors = calmSwitchColors()
                        )
                    }
                }

                // 5. App Updates Card (Opt-in GitHub Releases checker)
                SettingsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "App updates",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (availableUpdate != null) {
                                OneNumberTheme.colors.credit.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = if (availableUpdate != null) {
                                    "Update ${availableUpdate.tagName}"
                                } else {
                                    "v$currentVersionName"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (availableUpdate != null) {
                                    OneNumberTheme.colors.credit
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = autoUpdateCheckEnabled,
                                role = Role.Switch,
                                onValueChange = { onSetAutoUpdateCheckEnabled(it) }
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Check on open",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Checks GitHub Releases daily",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = autoUpdateCheckEnabled,
                            onCheckedChange = null,
                            colors = calmSwitchColors()
                        )
                    }

                    CardInnerDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isCheckingUpdate) {
                                if (availableUpdate != null) {
                                    showUpdateReleaseDialog = true
                                } else {
                                    scope.launch {
                                        when (val outcome = onCheckForUpdates()) {
                                            is UpdateCheckOutcome.UpdateAvailable -> {
                                                showUpdateReleaseDialog = true
                                            }
                                            UpdateCheckOutcome.UpToDate -> {
                                                snackbarHostState.showSnackbar("Tally v$currentVersionName is up to date")
                                            }
                                            UpdateCheckOutcome.Failed -> {
                                                snackbarHostState.showSnackbar("Offline — could not check updates")
                                            }
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = if (availableUpdate != null) {
                                    "Update available · ${availableUpdate.tagName}"
                                } else {
                                    "Check for updates"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (availableUpdate != null) {
                                    OneNumberTheme.colors.credit
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                }
                            )
                            Text(
                                text = when {
                                    isCheckingUpdate -> "Checking GitHub Releases..."
                                    availableUpdate != null -> "Tap to view release notes & download APK"
                                    else -> "Source: GitHub Releases"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (availableUpdate != null) Icons.Outlined.SystemUpdate else Icons.Outlined.Refresh,
                            contentDescription = "Check for updates",
                            tint = if (availableUpdate != null) {
                                OneNumberTheme.colors.credit
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Text(
                text = "Made by a person with ADHD",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            )
            }
        }
    }

    val flowMode = activePinFlow
    if (flowMode != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                activePinFlow = null
                pinDigits = ""
                firstEntryPin = ""
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = pinHint,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(20.dp))
                PinDotsRow(count = pinDigits.length)
                Spacer(modifier = Modifier.height(24.dp))

                PinKeypad(
                    showFingerprintAction = false,
                    onDigit = { digit ->
                        if (pinDigits.length >= 4) return@PinKeypad
                        val next = pinDigits + digit
                        pinDigits = next
                        if (next.length == 4) {
                            when (flowMode) {
                                PinFlowMode.CREATE -> {
                                    firstEntryPin = next
                                    pinDigits = ""
                                    pinHint = "Confirm your 4-digit PIN"
                                    activePinFlow = PinFlowMode.CONFIRM_CREATE
                                }

                                PinFlowMode.CONFIRM_CREATE -> {
                                    if (next == firstEntryPin) {
                                        onSetPin(next)
                                        activePinFlow = null
                                        pinDigits = ""
                                        firstEntryPin = ""
                                        scope.launch {
                                            snackbarHostState.showSnackbar("PIN lock enabled")
                                        }
                                    } else {
                                        pinDigits = ""
                                        firstEntryPin = ""
                                        pinHint = "PINs did not match · Choose a PIN"
                                        activePinFlow = PinFlowMode.CREATE
                                    }
                                }

                                PinFlowMode.VERIFY_DISABLE -> {
                                    scope.launch {
                                        if (onVerifyPin(next)) {
                                            onClearPin()
                                            activePinFlow = null
                                            pinDigits = ""
                                            snackbarHostState.showSnackbar("PIN lock turned off")
                                        } else {
                                            pinDigits = ""
                                            pinHint = "Try again"
                                        }
                                    }
                                }

                                PinFlowMode.VERIFY_FOR_CHANGE -> {
                                    scope.launch {
                                        if (onVerifyPin(next)) {
                                            pinDigits = ""
                                            pinHint = "Choose a new 4-digit PIN"
                                            activePinFlow = PinFlowMode.CREATE
                                        } else {
                                            pinDigits = ""
                                            pinHint = "Try again"
                                        }
                                    }
                                }
                            }
                        }
                    },
                    onBackspace = {
                        if (pinDigits.isNotEmpty()) {
                            pinDigits = pinDigits.dropLast(1)
                        }
                    },
                    onFingerprintClick = {}
                )
            }
        }
    }

    if (showNotificationSettingsDialog) {
        AlertDialog(
            onDismissRequest = {
                showNotificationSettingsDialog = false
                pendingEnableReminderFromSettings = false
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Allow notifications",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            text = {
                Text(
                    text = if (channelOnlyBlockedInDialog) {
                        "The “Daily spend check-in” notification category is turned off for Tally. Turn it on in Notification Settings to receive daily check-in reminders."
                    } else {
                        "Notifications are currently turned off for Tally. Open Android Settings and enable Notifications to receive daily check-in reminders."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationSettingsDialog = false
                        openAppNotificationSettings(channelOnly = channelOnlyBlockedInDialog)
                    }
                ) {
                    Text("Open settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNotificationSettingsDialog = false
                        pendingEnableReminderFromSettings = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAutoCaptureAccessDialog) {
        AlertDialog(
            onDismissRequest = {
                showAutoCaptureAccessDialog = false
                pendingEnableAutoCaptureFromSettings = false
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Allow notification access",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            text = {
                Text(
                    text = "Tally reads payment and bank notifications 100% offline on this device to stage quick drafts for your confirmation. No notification content ever leaves your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAutoCaptureAccessDialog = false
                        pendingEnableAutoCaptureFromSettings = true
                        onSuppressNextLock()
                        runCatching {
                            context.startActivity(NotificationAccessHelper.buildNotificationAccessIntent())
                        }
                    }
                ) {
                    Text("Open settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAutoCaptureAccessDialog = false
                        pendingEnableAutoCaptureFromSettings = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    val releaseForDialog = availableUpdate
    if (showUpdateReleaseDialog && releaseForDialog != null) {
        val sizeSuffix = releaseForDialog.apkSizeBytes?.let { bytes ->
            val mb = bytes / (1024.0 * 1024.0)
            String.format(java.util.Locale.US, " (%.1f MB)", mb)
        }.orEmpty()
        AlertDialog(
            onDismissRequest = { showUpdateReleaseDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Update available (${releaseForDialog.tagName})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Installed: v$currentVersionName · Latest: ${releaseForDialog.tagName}$sizeSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (releaseForDialog.releaseNotes.isNotBlank()) {
                        Text(
                            text = releaseForDialog.releaseNotes.take(400),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Opens the signed APK release from GitHub in your browser to download and install.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUpdateReleaseDialog = false
                        val targetUrl = releaseForDialog.apkDownloadUrl ?: releaseForDialog.htmlUrl
                        onSuppressNextLock()
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, targetUrl.toUri()))
                        }.onFailure {
                            scope.launch {
                                snackbarHostState.showSnackbar("No browser available to open release")
                            }
                        }
                    }
                ) {
                    Text("Download APK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateReleaseDialog = false }) {
                    Text("Later")
                }
            }
        )
    }

    if (showReminderTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = reminderTime.hour,
            initialMinute = reminderTime.minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Reminder time",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val h = timePickerState.hour
                        val m = timePickerState.minute
                        onSetReminderTime(h, m)
                        if (reminderEnabled) {
                            ReminderScheduler.scheduleDaily(context, h, m)
                        }
                        showReminderTimePicker = false
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Reminder time set to ${ReminderTime(h, m).formatLabel()}"
                            )
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val pickerTarget = activeCurrencyPicker
    if (pickerTarget != null) {
        val selected = if (pickerTarget == CurrencyPickerTarget.LOCAL) localCurrency else currency
        val sheetTitle = if (pickerTarget == CurrencyPickerTarget.LOCAL) {
            "Local currency (Home)"
        } else {
            "Adding currency"
        }
        CurrencyPickerSheet(
            title = sheetTitle,
            selectedCurrency = selected,
            priorityCodes = listOf(currency.code, localCurrency.code),
            onSelect = { option ->
                if (pickerTarget == CurrencyPickerTarget.LOCAL) {
                    onSetLocalCurrency(option)
                } else {
                    onSetCurrency(option)
                }
                activeCurrencyPicker = null
            },
            onDismiss = { activeCurrencyPicker = null }
        )
    }

    if (showCapDialog) {
        MonthlyCapDialog(
            currentCapPaise = monthlyCapPaise,
            localCurrency = localCurrency,
            onSave = { capPaise ->
                onSetMonthlyCap(capPaise)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (capPaise > 0L) {
                            "Monthly cap set to ${CurrencyFormatter.formatPaise(capPaise, localCurrency)}"
                        } else {
                            "Monthly cap cleared"
                        }
                    )
                }
            },
            onDismiss = { showCapDialog = false }
        )
    }
}

private fun formatCurrencyBadge(currency: AppCurrency): String =
    if (currency.symbol.equals(currency.code, ignoreCase = true)) {
        currency.code
    } else {
        "${currency.symbol} ${currency.code}"
    }

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun CardInnerDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 18.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    )
}

@Composable
private fun CsvActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
