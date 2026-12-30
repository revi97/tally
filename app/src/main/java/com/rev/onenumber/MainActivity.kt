package com.rev.onenumber

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.reminder.ReminderWorker
import com.rev.onenumber.ui.OneNumberViewModel
import com.rev.onenumber.ui.add.AddSpendScreen
import com.rev.onenumber.ui.history.HistoryScreen
import com.rev.onenumber.ui.home.HomeScreen
import com.rev.onenumber.ui.lock.LockScreen
import com.rev.onenumber.ui.settings.SettingsScreen
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.ui.welcome.WelcomeScreen
import com.rev.onenumber.util.BiometricHelper
import com.rev.onenumber.util.CurrencyConverter
import com.rev.onenumber.util.CurrencyFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Screen {
    HOME,
    ADD_SPEND,
    ADD_MONEY,
    HISTORY,
    SETTINGS
}

class MainActivity : FragmentActivity() {
    companion object {
        const val EXTRA_START_SCREEN = "start_screen"
        const val START_ADD_SPEND = "add_spend"
    }

    private val installedVersionName: String by lazy {
        runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "1.2.0" }
    }

    private val viewModel: OneNumberViewModel by viewModels {
        val app = application as OneNumberApp
        OneNumberViewModel.Factory(
            spendRepository = app.spendRepository,
            settingsRepository = app.settingsRepository,
            exchangeRateService = app.exchangeRateService,
            capturedDraftRepository = app.capturedDraftRepository,
            appUpdateService = app.appUpdateService,
            currentVersionName = installedVersionName
        )
    }

    private var pendingStartScreen by mutableStateOf<Screen?>(null)
    private var suppressNextBackgroundLock = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            pendingStartScreen = parseStartScreen(intent)
        }

        setContent {
            val darkModeState by viewModel.darkModeState.collectAsStateWithLifecycle()
            val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
            val initialLockChecked by viewModel.initialLockChecked.collectAsStateWithLifecycle()
            val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
            val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
            val isDarkTheme = darkModeState?.overrideDark ?: isSystemInDarkTheme()

            LaunchedEffect(isDarkTheme) {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !isDarkTheme
                    isAppearanceLightNavigationBars = !isDarkTheme
                }
            }

            OneNumberTheme(darkTheme = isDarkTheme) {
                val totals by viewModel.totals.collectAsStateWithLifecycle()
                val currentDate by viewModel.currentDate.collectAsStateWithLifecycle()
                val reminderEnabled by viewModel.reminderEnabled.collectAsStateWithLifecycle()
                val reminderTime by viewModel.reminderTime.collectAsStateWithLifecycle()
                val notificationPermissionAsked by viewModel.notificationPermissionAsked.collectAsStateWithLifecycle()
                val currency by viewModel.currency.collectAsStateWithLifecycle()
                val localCurrency by viewModel.localCurrency.collectAsStateWithLifecycle()
                val fxRates by viewModel.fxRates.collectAsStateWithLifecycle()
                val isRefreshingRates by viewModel.isRefreshingRates.collectAsStateWithLifecycle()
                val autoCaptureEnabled by viewModel.autoCaptureEnabled.collectAsStateWithLifecycle()
                val pendingDrafts by viewModel.pendingDrafts.collectAsStateWithLifecycle()
                val activeDraftForEdit by viewModel.activeDraftForEdit.collectAsStateWithLifecycle()
                val autoUpdateCheckEnabled by viewModel.autoUpdateCheckEnabled.collectAsStateWithLifecycle()
                val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
                val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
                val monthlyCapPaise by viewModel.monthlyCapPaise.collectAsStateWithLifecycle()
                val paceSummary by viewModel.paceSummary.collectAsStateWithLifecycle()
                var lastAnnouncedUpdateTag by remember { mutableStateOf<String?>(null) }
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val saveableStateHolder = rememberSaveableStateHolder()
                var undoDismissJob by remember { mutableStateOf<Job?>(null) }

                fun showUndoSnackbar(message: String, savedId: Long) {
                    scope.launch {
                        undoDismissJob?.cancel()
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val timeoutJob = launch {
                            delay(5_000L)
                            snackbarHostState.currentSnackbarData?.dismiss()
                        }
                        undoDismissJob = timeoutJob
                        val result = snackbarHostState.showSnackbar(
                            message = message,
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Indefinite
                        )
                        timeoutJob.cancel()
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.deleteSpend(savedId)
                        }
                    }
                }
                val startupNotificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    suppressNextBackgroundLock = false
                    if (granted) {
                        ReminderWorker.ensureChannel(this@MainActivity)
                    }
                }

                val ready = initialLockChecked &&
                    securitySettings != null &&
                    darkModeState != null &&
                    onboardingCompleted != null

                LaunchedEffect(availableUpdate, isUnlocked, ready) {
                    val release = availableUpdate
                    if (ready && isUnlocked && release != null && release.tagName != lastAnnouncedUpdateTag) {
                        lastAnnouncedUpdateTag = release.tagName
                        val action = snackbarHostState.showSnackbar(
                            message = "Update ${release.tagName} available",
                            actionLabel = "View",
                            duration = SnackbarDuration.Long
                        )
                        if (action == SnackbarResult.ActionPerformed) {
                            viewModel.navigateTo(Screen.SETTINGS)
                        }
                    }
                }

                LaunchedEffect(ready, isUnlocked, onboardingCompleted, notificationPermissionAsked) {
                    if (
                        ready &&
                        isUnlocked &&
                        onboardingCompleted == true &&
                        notificationPermissionAsked == false
                    ) {
                        viewModel.markNotificationPermissionAsked()
                        if (
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !ReminderWorker.hasPostNotificationPermission(this@MainActivity)
                        ) {
                            suppressNextBackgroundLock = true
                            startupNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                LaunchedEffect(pendingStartScreen) {
                    val requested = pendingStartScreen
                    if (requested != null) {
                        viewModel.applyStartScreen(requested)
                        pendingStartScreen = null
                    }
                }

                val currentScreen = viewModel.backStack.lastOrNull() ?: Screen.HOME

                BackHandler(enabled = ready && isUnlocked && viewModel.backStack.size > 1) {
                    viewModel.navigateBack()
                }

                val currentSecurity = securitySettings
                if (!ready || currentSecurity == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                } else if (!isUnlocked && currentSecurity.isLockEnabled) {
                    LockScreen(
                        securitySettings = currentSecurity,
                        onVerifyPin = viewModel::verifyPin,
                        onRequestFingerprint = {
                            suppressNextBackgroundLock = true
                            BiometricHelper.showPrompt(
                                activity = this@MainActivity,
                                title = "Unlock Tally",
                                subtitle = "Use your fingerprint",
                                negativeButtonText = if (currentSecurity.pinEnabled) "Use PIN" else "Cancel",
                                onSuccess = {
                                    suppressNextBackgroundLock = false
                                    viewModel.unlock()
                                },
                                onCancelOrError = {
                                    suppressNextBackgroundLock = false
                                }
                            )
                        },
                        onUnlocked = { viewModel.unlock() }
                    )
                } else if (onboardingCompleted == false && currentScreen == Screen.HOME) {
                    WelcomeScreen(
                        localCurrency = localCurrency,
                        addingCurrency = currency,
                        reminderTime = reminderTime,
                        onSetLocalCurrency = viewModel::setLocalCurrency,
                        onSetAddingCurrency = viewModel::setCurrency,
                        onSetReminderEnabled = viewModel::setReminderEnabled,
                        onMarkNotificationPermissionAsked = viewModel::markNotificationPermissionAsked,
                        onSuppressNextLock = { suppressNextBackgroundLock = true },
                        onFinish = { viewModel.completeOnboarding() }
                    )
                } else {
                    when (currentScreen) {
                        Screen.HOME -> {
                            HomeScreen(
                                totals = totals,
                                localCurrency = localCurrency,
                                isDarkTheme = isDarkTheme,
                                snackbarHostState = snackbarHostState,
                                pendingDrafts = pendingDrafts,
                                paceSummary = paceSummary,
                                onSetMonthlyCap = viewModel::setMonthlyCapPaise,
                                onConfirmDraft = { draft ->
                                    scope.launch {
                                        val entryCurrency = draft.effectiveCurrency
                                        val targetLocal = localCurrency
                                        val convertedPaise = CurrencyConverter.convertPaise(
                                            amountPaise = draft.amountPaise,
                                            from = entryCurrency,
                                            to = targetLocal,
                                            snapshot = fxRates
                                        ) ?: draft.amountPaise
                                        val savedId = viewModel.confirmCapturedDraft(draft) ?: return@launch
                                        val label = if (draft.entryType == EntryType.ADD_MONEY) {
                                            "balance"
                                        } else {
                                            draft.merchantNote.ifBlank { "Spend" }
                                        }
                                        showUndoSnackbar(
                                            message = "Added ${CurrencyFormatter.formatPaise(convertedPaise, targetLocal)} · $label",
                                            savedId = savedId
                                        )
                                    }
                                },
                                onEditDraft = viewModel::startEditingDraft,
                                onDismissDraft = viewModel::dismissCapturedDraft,
                                onDismissAllDrafts = viewModel::dismissAllCapturedDrafts,
                                onToggleDarkMode = { viewModel.setDarkMode(!isDarkTheme) },
                                onAddSpendClick = { viewModel.navigateTo(Screen.ADD_SPEND) },
                                onAddMoneyClick = { viewModel.navigateTo(Screen.ADD_MONEY) },
                                onHistoryClick = { viewModel.navigateTo(Screen.HISTORY) },
                                onSettingsClick = { viewModel.navigateTo(Screen.SETTINGS) }
                            )
                        }

                        Screen.ADD_SPEND -> {
                            val editingDraft = activeDraftForEdit?.takeIf { it.entryType == EntryType.SPEND }
                            var draftCurrencyOverride by remember(editingDraft?.id) {
                                mutableStateOf(editingDraft?.effectiveCurrency)
                            }
                            val effectiveEntryCurrency = draftCurrencyOverride ?: currency
                            AddSpendScreen(
                                currency = effectiveEntryCurrency,
                                localCurrency = localCurrency,
                                fxRates = fxRates,
                                isAddMoney = false,
                                initialAmountPaise = editingDraft?.amountPaise ?: 0L,
                                initialPaymentType = editingDraft?.paymentType ?: PaymentType.UPI,
                                initialPaidFor = editingDraft?.merchantNote ?: "",
                                prefillKey = editingDraft?.id ?: 0L,
                                onBack = { viewModel.navigateBack() },
                                onSettingsClick = { viewModel.navigateTo(Screen.SETTINGS) },
                                onSelectAddingCurrency = { chosen ->
                                    if (editingDraft != null) {
                                        draftCurrencyOverride = chosen
                                    } else {
                                        viewModel.setCurrency(chosen)
                                    }
                                },
                                onSaveSpend = { amountPaise, paymentType, paidFor ->
                                    scope.launch {
                                        val entryCurrency = effectiveEntryCurrency
                                        val targetLocal = localCurrency
                                        val rates = fxRates
                                        val savedPaise = CurrencyConverter.convertPaise(
                                            amountPaise = amountPaise,
                                            from = entryCurrency,
                                            to = targetLocal,
                                            snapshot = rates
                                        ) ?: amountPaise
                                        val savedId = viewModel.addSpend(
                                            amountPaise = amountPaise,
                                            paymentType = paymentType,
                                            note = paidFor,
                                            entryCurrencyOverride = editingDraft?.let { entryCurrency },
                                            draftIdToConsume = editingDraft?.id
                                        )
                                        viewModel.resetToHome()
                                        val label = paidFor.ifBlank { "Spend" }
                                        showUndoSnackbar(
                                            message = "Added ${CurrencyFormatter.formatPaise(savedPaise, targetLocal)} · $label",
                                            savedId = savedId
                                        )
                                    }
                                }
                            )
                        }

                        Screen.ADD_MONEY -> {
                            val editingDraft = activeDraftForEdit?.takeIf { it.entryType == EntryType.ADD_MONEY }
                            var draftCurrencyOverride by remember(editingDraft?.id) {
                                mutableStateOf(editingDraft?.effectiveCurrency)
                            }
                            val effectiveEntryCurrency = draftCurrencyOverride ?: currency
                            AddSpendScreen(
                                currency = effectiveEntryCurrency,
                                localCurrency = localCurrency,
                                fxRates = fxRates,
                                isAddMoney = true,
                                initialAmountPaise = editingDraft?.amountPaise ?: 0L,
                                initialPaymentType = editingDraft?.paymentType ?: PaymentType.UPI,
                                prefillKey = editingDraft?.id ?: 0L,
                                onBack = { viewModel.navigateBack() },
                                onSettingsClick = { viewModel.navigateTo(Screen.SETTINGS) },
                                onSelectAddingCurrency = { chosen ->
                                    if (editingDraft != null) {
                                        draftCurrencyOverride = chosen
                                    } else {
                                        viewModel.setCurrency(chosen)
                                    }
                                },
                                onSaveSpend = { _, _, _ -> },
                                onSaveMoney = { amountPaise, paymentType ->
                                    scope.launch {
                                        val entryCurrency = effectiveEntryCurrency
                                        val targetLocal = localCurrency
                                        val rates = fxRates
                                        val savedPaise = CurrencyConverter.convertPaise(
                                            amountPaise = amountPaise,
                                            from = entryCurrency,
                                            to = targetLocal,
                                            snapshot = rates
                                        ) ?: amountPaise
                                        val savedId = viewModel.addMoney(
                                            amountPaise = amountPaise,
                                            paymentType = paymentType,
                                            entryCurrencyOverride = editingDraft?.let { entryCurrency },
                                            draftIdToConsume = editingDraft?.id
                                        )
                                        viewModel.resetToHome()
                                        showUndoSnackbar(
                                            message = "Added ${CurrencyFormatter.formatPaise(savedPaise, targetLocal)} to balance",
                                            savedId = savedId
                                        )
                                    }
                                }
                            )
                        }

                        Screen.HISTORY -> {
                            val allSpends by viewModel.allSpends.collectAsStateWithLifecycle()
                            saveableStateHolder.SaveableStateProvider(Screen.HISTORY) {
                                HistoryScreen(
                                    spends = allSpends,
                                    today = currentDate,
                                    localCurrency = localCurrency,
                                    onBack = { viewModel.navigateBack() },
                                    onSettingsClick = { viewModel.navigateTo(Screen.SETTINGS) },
                                    onSuppressNextLock = { suppressNextBackgroundLock = true },
                                    onUpdateSpend = viewModel::updateSpend,
                                    onDeleteSpend = viewModel::deleteSpend
                                )
                            }
                        }

                        Screen.SETTINGS -> {
                            SettingsScreen(
                                reminderEnabled = reminderEnabled,
                                reminderTime = reminderTime,
                                notificationPermissionAsked = notificationPermissionAsked ?: false,
                                currency = currency,
                                localCurrency = localCurrency,
                                fxRates = fxRates,
                                isRefreshingRates = isRefreshingRates,
                                securitySettings = currentSecurity,
                                autoCaptureEnabled = autoCaptureEnabled,
                                monthlyCapPaise = monthlyCapPaise,
                                currentVersionName = installedVersionName,
                                autoUpdateCheckEnabled = autoUpdateCheckEnabled,
                                availableUpdate = availableUpdate,
                                isCheckingUpdate = isCheckingUpdate,
                                onBack = { viewModel.navigateBack() },
                                onSetReminderEnabled = viewModel::setReminderEnabled,
                                onSetReminderTime = viewModel::setReminderTime,
                                onMarkNotificationPermissionAsked = viewModel::markNotificationPermissionAsked,
                                onSetAutoCaptureEnabled = viewModel::setAutoCaptureEnabled,
                                onSetMonthlyCap = viewModel::setMonthlyCapPaise,
                                onSetAutoUpdateCheckEnabled = viewModel::setAutoUpdateCheckEnabled,
                                onCheckForUpdates = viewModel::checkForUpdatesNow,
                                onSetCurrency = viewModel::setCurrency,
                                onSetLocalCurrency = viewModel::setLocalCurrency,
                                onRefreshRates = viewModel::refreshExchangeRatesNow,
                                onSetPin = viewModel::setPin,
                                onClearPin = viewModel::clearPin,
                                onVerifyPin = viewModel::verifyPin,
                                onSetFingerprintEnabled = viewModel::setFingerprintEnabled,
                                onSuppressNextLock = { suppressNextBackgroundLock = true },
                                onLoadSpendsForExport = viewModel::getAllSpendsForExport,
                                onImportCsv = viewModel::importCsvEntries
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingStartScreen = parseStartScreen(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDate()
        viewModel.refreshExchangeRatesOnOpen()
        viewModel.checkForUpdatesOnOpenIfEnabled()
        suppressNextBackgroundLock = false
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !suppressNextBackgroundLock) {
            viewModel.lockIfEnabled()
        }
    }

    private fun parseStartScreen(intent: Intent?): Screen? {
        return when (intent?.getStringExtra(EXTRA_START_SCREEN)) {
            START_ADD_SPEND -> Screen.ADD_SPEND
            else -> null
        }
    }
}
