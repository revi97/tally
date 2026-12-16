package com.rev.onenumber.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.ReminderTime
import com.rev.onenumber.data.SecuritySettings
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.reminder.ReminderScheduler
import com.rev.onenumber.reminder.ReminderWorker
import com.rev.onenumber.ui.lock.PinDotsRow
import com.rev.onenumber.ui.lock.PinKeypad
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.BiometricHelper
import com.rev.onenumber.util.BiometricStatus
import com.rev.onenumber.util.CsvShareHelper
import com.rev.onenumber.util.CurrencyConverter
import com.rev.onenumber.util.FxRatesSnapshot
import kotlinx.coroutines.launch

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
    onBack: () -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onSetReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onMarkNotificationPermissionAsked: () -> Unit = {},
    onSetCurrency: (AppCurrency) -> Unit,
    onSetLocalCurrency: (AppCurrency) -> Unit = {},
    onRefreshRates: suspend () -> Boolean = { false },
    onSetPin: (String) -> Unit,
    onClearPin: () -> Unit,
    onVerifyPin: suspend (String) -> Boolean,
    onSetFingerprintEnabled: (Boolean) -> Unit,
    onSuppressNextLock: () -> Unit,
    onLoadSpendsForExport: suspend () -> List<SpendEntity>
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
    var enableReminderAfterPermission by remember { mutableStateOf(false) }
    var notificationsAllowed by remember {
        mutableStateOf(ReminderWorker.areNotificationsEnabled(context))
    }
    var activePinFlow by remember { mutableStateOf<PinFlowMode?>(null) }
    var firstEntryPin by remember { mutableStateOf("") }
    var pinDigits by remember { mutableStateOf("") }
    var pinHint by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAllowed = ReminderWorker.areNotificationsEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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

    fun openAppNotificationSettings() {
        onSuppressNextLock()
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        runCatching { context.startActivity(intent) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val nowAllowed = granted && ReminderWorker.areNotificationsEnabled(context)
        notificationsAllowed = nowAllowed
        val shouldEnableReminder = enableReminderAfterPermission
        enableReminderAfterPermission = false

        if (nowAllowed) {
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
            showNotificationSettingsDialog = true
        }
    }

    fun requestNotificationPermission(enableReminderOnGrant: Boolean) {
        enableReminderAfterPermission = enableReminderOnGrant
        if (ReminderWorker.areNotificationsEnabled(context)) {
            notificationsAllowed = true
            enableReminderAfterPermission = false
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
                showNotificationSettingsDialog = true
            }
        } else {
            enableReminderAfterPermission = false
            showNotificationSettingsDialog = true
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val spends = onLoadSpendsForExport()
            val wrote = CsvShareHelper.writeCsvToUri(context, uri, spends, currency)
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
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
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

            Spacer(modifier = Modifier.height(8.dp))

            // Daily 9 PM reminder
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = reminderEnabled,
                        role = Role.Switch,
                        onValueChange = { wantEnabled ->
                            if (wantEnabled) {
                                requestNotificationPermission(enableReminderOnGrant = true)
                            } else {
                                onSetReminderEnabled(false)
                                ReminderScheduler.cancel(context)
                            }
                        }
                    )
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "Daily reminder at ${reminderTime.formatLabel()}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "“Spent anything today?”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = null,
                    colors = calmSwitchColors()
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showReminderTimePicker = true }
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "Reminder time",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = reminderTime.formatLabel(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = "Change reminder time",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (reminderEnabled) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!ReminderWorker.areNotificationsEnabled(context)) {
                                requestNotificationPermission(enableReminderOnGrant = false)
                            } else {
                                val posted = ReminderWorker.postReminderNotification(context)
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (posted) "Test reminder sent" else "Could not post notification"
                                    )
                                }
                            }
                        }
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = "Send test reminder",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (notificationsAllowed) {
                            openAppNotificationSettings()
                        } else {
                            requestNotificationPermission(enableReminderOnGrant = false)
                        }
                    }
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "Notification permission",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (notificationsAllowed) "Allowed" else "Off · Tap to allow notifications",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (notificationsAllowed) {
                            OneNumberTheme.colors.credit
                        } else {
                            OneNumberTheme.colors.debit
                        }
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = "Notification permission",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            // Export to CSV
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSuppressNextLock()
                        createCsvLauncher.launch(CsvShareHelper.defaultFilename())
                    }
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Text(
                    text = "Export to CSV",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Save all entries to your phone",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            // Share CSV
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        scope.launch {
                            val spends = onLoadSpendsForExport()
                            val shareIntent = CsvShareHelper.buildShareIntent(context, spends, currency)
                            onSuppressNextLock()
                            runCatching { context.startActivity(shareIntent) }
                                .onFailure { snackbarHostState.showSnackbar("No app available to share CSV") }
                        }
                    }
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Text(
                    text = "Share CSV",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Send CSV via another app",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            // Currency
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { activeCurrencyPicker = CurrencyPickerTarget.ACTIVE }
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Text(
                    text = "Currency",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${currency.symbol} · ${currency.displayName} (${currency.code})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            // Local currency (conversion target)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { activeCurrencyPicker = CurrencyPickerTarget.LOCAL }
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Text(
                    text = "Local currency",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${localCurrency.symbol} · ${localCurrency.displayName} (${localCurrency.code})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            // Exchange rates status + manual refresh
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
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "Exchange rates",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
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
                    Text(
                        text = rateLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh exchange rates",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            // Security section
            Text(
                text = "App lock",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 4.dp)
            )

            // PIN Lock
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
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "PIN lock",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (securitySettings.pinEnabled) "4-digit PIN is on" else "Require 4-digit PIN to open",
                        style = MaterialTheme.typography.bodyMedium,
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
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            pinDigits = ""
                            firstEntryPin = ""
                            pinHint = "Enter current PIN"
                            activePinFlow = PinFlowMode.VERIFY_FOR_CHANGE
                        }
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) {
                    Text(
                        text = "Change PIN",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            // Fingerprint unlock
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
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "Fingerprint unlock",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when (biometricStatus) {
                            BiometricStatus.READY -> "Use fingerprint to open app"
                            BiometricStatus.NOT_ENROLLED -> "Add a fingerprint in phone Settings first"
                            BiometricStatus.UNAVAILABLE -> "Not available on this device"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = securitySettings.fingerprintEnabled,
                    enabled = fpToggleEnabled,
                    onCheckedChange = null,
                    colors = calmSwitchColors()
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(16.dp))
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
            onDismissRequest = { showNotificationSettingsDialog = false },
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
                    text = "Notifications are currently turned off for One Number. Open Android Settings and enable Notifications to receive daily reminders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationSettingsDialog = false
                        openAppNotificationSettings()
                    }
                ) {
                    Text("Open settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationSettingsDialog = false }) {
                    Text("Cancel")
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
        val sheetTitle = if (pickerTarget == CurrencyPickerTarget.LOCAL) "Local currency" else "Currency"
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencyPickerSheet(
    title: String,
    selectedCurrency: AppCurrency,
    priorityCodes: List<String>,
    onSelect: (AppCurrency) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    val filteredCurrencies = remember(searchQuery, priorityCodes) {
        AppCurrency.search(searchQuery, priorityCodes = priorityCodes)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .imePadding()
                .navigationBarsPadding()
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text("Search currency or code (USD, INR...)") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            )

            if (filteredCurrencies.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "No matching currency",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(
                        items = filteredCurrencies,
                        key = { it.code }
                    ) { option ->
                        val selected = option.code == selectedCurrency.code
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(option) }
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "${option.symbol} · ${option.displayName}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = option.code,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
