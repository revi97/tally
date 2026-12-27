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

    private val viewModel: OneNumberViewModel by viewModels {
        val app = application as OneNumberApp
        OneNumberViewModel.Factory(app.spendRepository, app.settingsRepository, app.exchangeRateService)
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
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val saveableStateHolder = rememberSaveableStateHolder()
                var undoDismissJob by remember { mutableStateOf<Job?>(null) }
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
                                onToggleDarkMode = { viewModel.setDarkMode(!isDarkTheme) },
                                onAddSpendClick = { viewModel.navigateTo(Screen.ADD_SPEND) },
                                onAddMoneyClick = { viewModel.navigateTo(Screen.ADD_MONEY) },
                                onHistoryClick = { viewModel.navigateTo(Screen.HISTORY) },
                                onSettingsClick = { viewModel.navigateTo(Screen.SETTINGS) }
                            )
                        }

                        Screen.ADD_SPEND -> {
                            AddSpendScreen(
                                currency = currency,
                                localCurrency = localCurrency,
                                fxRates = fxRates,
                                isAddMoney = false,
                                onBack = { viewModel.navigateBack() },
                                onSettingsClick = { viewModel.navigateTo(Screen.SETTINGS) },
                                onSelectAddingCurrency = viewModel::setCurrency,
                                onSaveSpend = { amountPaise, paymentType, paidFor ->
                                    scope.launch {
                                        val entryCurrency = currency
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
                                            note = paidFor
                                        )
                                        viewModel.resetToHome()

                                        undoDismissJob?.cancel()
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val timeoutJob = launch {
                                            delay(5_000L)
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                        }
                                        undoDismissJob = timeoutJob

                                        val label = paidFor.ifBlank { "Spend" }
                                        val result = snackbarHostState.showSnackbar(
                                            message = "Added ${CurrencyFormatter.formatPaise(savedPaise, targetLocal)} · $label",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Indefinite
                                        )
                                        timeoutJob.cancel()
                                        if (result == SnackbarResult.ActionPerformed) {
                                            viewModel.deleteSpend(savedId)
                                        }
                                    }
                                }
                            )
                        }

                        Screen.ADD_MONEY -> {
                            AddSpendScreen(
                                currency = currency,
                                localCurrency = localCurrency,
                                fxRates = fxRates,
                                isAddMoney = true,
                                onBack = { viewModel.navigateBack() },
                                onSettingsClick = { viewModel.navigateTo(Screen.SETTINGS) },
                                onSelectAddingCurrency = viewModel::setCurrency,
                                onSaveSpend = { _, _, _ -> },
                                onSaveMoney = { amountPaise, paymentType ->
                                    scope.launch {
                                        val entryCurrency = currency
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
                                            paymentType = paymentType
                                        )
                                        viewModel.resetToHome()

                                        undoDismissJob?.cancel()
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val timeoutJob = launch {
                                            delay(5_000L)
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                        }
                                        undoDismissJob = timeoutJob

                                        val result = snackbarHostState.showSnackbar(
                                            message = "Added ${CurrencyFormatter.formatPaise(savedPaise, targetLocal)} to balance",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Indefinite
                                        )
                                        timeoutJob.cancel()
                                        if (result == SnackbarResult.ActionPerformed) {
                                            viewModel.deleteSpend(savedId)
                                        }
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
                                onBack = { viewModel.navigateBack() },
                                onSetReminderEnabled = viewModel::setReminderEnabled,
                                onSetReminderTime = viewModel::setReminderTime,
                                onMarkNotificationPermissionAsked = viewModel::markNotificationPermissionAsked,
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
