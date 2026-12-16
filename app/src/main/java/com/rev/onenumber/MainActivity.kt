package com.rev.onenumber

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rev.onenumber.ui.OneNumberViewModel
import com.rev.onenumber.ui.add.AddSpendScreen
import com.rev.onenumber.ui.history.HistoryScreen
import com.rev.onenumber.ui.home.HomeScreen
import com.rev.onenumber.ui.lock.LockScreen
import com.rev.onenumber.ui.settings.SettingsScreen
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.BiometricHelper
import com.rev.onenumber.util.CurrencyFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
        OneNumberViewModel.Factory(app.spendRepository, app.settingsRepository)
    }

    private var pendingStartScreen by mutableStateOf<Screen?>(null)
    private var appStateLoaded by mutableStateOf(false)
    private var initialDarkModeOverride by mutableStateOf<Boolean?>(null)
    private var isUnlocked by mutableStateOf(true)
    private var suppressNextBackgroundLock = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingStartScreen = parseStartScreen(intent)

        setContent {
            val darkModeOverride by viewModel.darkModeOverride.collectAsStateWithLifecycle()
            val effectiveDarkOverride = if (appStateLoaded) darkModeOverride else initialDarkModeOverride
            val isDarkTheme = effectiveDarkOverride ?: isSystemInDarkTheme()

            SideEffect {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            OneNumberTheme(darkTheme = isDarkTheme) {
                val totals by viewModel.totals.collectAsStateWithLifecycle()
                val allSpends by viewModel.allSpends.collectAsStateWithLifecycle()
                val currentDate by viewModel.currentDate.collectAsStateWithLifecycle()
                val reminderEnabled by viewModel.reminderEnabled.collectAsStateWithLifecycle()
                val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()

                val backStack = remember {
                    mutableStateListOf<Screen>().apply {
                        add(Screen.HOME)
                        val start = pendingStartScreen
                        if (start != null && start != Screen.HOME) {
                            add(start)
                        }
                    }
                }
                var undoDismissJob by remember { mutableStateOf<Job?>(null) }

                LaunchedEffect(Unit) {
                    val settings = (application as OneNumberApp).settingsRepository
                    val initialSecurity = settings.securitySettings.first()
                    initialDarkModeOverride = settings.darkModeOverride.first()
                    if (initialSecurity.isLockEnabled) {
                        isUnlocked = false
                    }
                    appStateLoaded = true
                }

                LaunchedEffect(pendingStartScreen) {
                    val requested = pendingStartScreen
                    if (requested != null) {
                        if (backStack.lastOrNull() != requested) {
                            if (requested == Screen.HOME) {
                                backStack.clear()
                                backStack.add(Screen.HOME)
                            } else {
                                backStack.add(requested)
                            }
                        }
                        pendingStartScreen = null
                    }
                }

                val currentScreen = backStack.lastOrNull() ?: Screen.HOME
                val navigateTo: (Screen) -> Unit = { target ->
                    if (backStack.lastOrNull() != target) {
                        backStack.add(target)
                    }
                }
                val navigateBack: () -> Unit = {
                    if (backStack.size > 1) {
                        backStack.removeAt(backStack.lastIndex)
                    }
                }

                BackHandler(enabled = isUnlocked && backStack.size > 1) {
                    navigateBack()
                }

                if (!appStateLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                } else if (!isUnlocked && securitySettings.isLockEnabled) {
                    LockScreen(
                        securitySettings = securitySettings,
                        onVerifyPin = viewModel::verifyPin,
                        onRequestFingerprint = {
                            suppressNextBackgroundLock = true
                            BiometricHelper.showPrompt(
                                activity = this@MainActivity,
                                title = "Unlock One Number",
                                subtitle = "Use your fingerprint",
                                negativeButtonText = if (securitySettings.pinEnabled) "Use PIN" else "Cancel",
                                onSuccess = {
                                    suppressNextBackgroundLock = false
                                    isUnlocked = true
                                },
                                onCancelOrError = {
                                    suppressNextBackgroundLock = false
                                }
                            )
                        },
                        onUnlocked = { isUnlocked = true }
                    )
                } else {
                    when (currentScreen) {
                        Screen.HOME -> {
                            HomeScreen(
                                totals = totals,
                                isDarkTheme = isDarkTheme,
                                snackbarHostState = snackbarHostState,
                                onToggleDarkMode = { viewModel.setDarkMode(!isDarkTheme) },
                                onAddSpendClick = { navigateTo(Screen.ADD_SPEND) },
                                onAddMoneyClick = { navigateTo(Screen.ADD_MONEY) },
                                onHistoryClick = { navigateTo(Screen.HISTORY) },
                                onSettingsClick = { navigateTo(Screen.SETTINGS) }
                            )
                        }

                        Screen.ADD_SPEND -> {
                            AddSpendScreen(
                                isAddMoney = false,
                                onBack = navigateBack,
                                onSettingsClick = { navigateTo(Screen.SETTINGS) },
                                onSaveSpend = { amountPaise, paymentType, category ->
                                    scope.launch {
                                        val savedId = viewModel.addSpend(
                                            amountPaise = amountPaise,
                                            category = category,
                                            paymentType = paymentType
                                        )
                                        backStack.clear()
                                        backStack.add(Screen.HOME)

                                        undoDismissJob?.cancel()
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val timeoutJob = launch {
                                            delay(5_000L)
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                        }
                                        undoDismissJob = timeoutJob

                                        val result = snackbarHostState.showSnackbar(
                                            message = "Added ${CurrencyFormatter.formatPaise(amountPaise)} · ${category.label}",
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
                                isAddMoney = true,
                                onBack = navigateBack,
                                onSettingsClick = { navigateTo(Screen.SETTINGS) },
                                onSaveSpend = { _, _, _ -> },
                                onSaveMoney = { amountPaise, paymentType ->
                                    scope.launch {
                                        val savedId = viewModel.addMoney(
                                            amountPaise = amountPaise,
                                            paymentType = paymentType
                                        )
                                        backStack.clear()
                                        backStack.add(Screen.HOME)

                                        undoDismissJob?.cancel()
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val timeoutJob = launch {
                                            delay(5_000L)
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                        }
                                        undoDismissJob = timeoutJob

                                        val result = snackbarHostState.showSnackbar(
                                            message = "Added ${CurrencyFormatter.formatPaise(amountPaise)} to balance",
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
                            HistoryScreen(
                                spends = allSpends,
                                today = currentDate,
                                onBack = navigateBack,
                                onSettingsClick = { navigateTo(Screen.SETTINGS) },
                                onSuppressNextLock = { suppressNextBackgroundLock = true },
                                onUpdateSpend = viewModel::updateSpend,
                                onDeleteSpend = viewModel::deleteSpend
                            )
                        }

                        Screen.SETTINGS -> {
                            SettingsScreen(
                                reminderEnabled = reminderEnabled,
                                securitySettings = securitySettings,
                                onBack = navigateBack,
                                onSetReminderEnabled = viewModel::setReminderEnabled,
                                onSetPin = viewModel::setPin,
                                onClearPin = viewModel::clearPin,
                                onVerifyPin = viewModel::verifyPin,
                                onSetFingerprintEnabled = viewModel::setFingerprintEnabled,
                                onSuppressNextLock = { suppressNextBackgroundLock = true },
                                onLoadSpendsForExport = viewModel::getAllSpendsForExport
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
        suppressNextBackgroundLock = false
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !suppressNextBackgroundLock && appStateLoaded) {
            if (viewModel.securitySettings.value.isLockEnabled) {
                isUnlocked = false
            }
        }
    }

    private fun parseStartScreen(intent: Intent?): Screen? {
        return when (intent?.getStringExtra(EXTRA_START_SCREEN)) {
            START_ADD_SPEND -> Screen.ADD_SPEND
            else -> null
        }
    }
}
