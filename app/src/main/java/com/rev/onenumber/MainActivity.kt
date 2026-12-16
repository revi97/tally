package com.rev.onenumber

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rev.onenumber.ui.OneNumberViewModel
import com.rev.onenumber.ui.add.AddSpendScreen
import com.rev.onenumber.ui.history.HistoryScreen
import com.rev.onenumber.ui.home.HomeScreen
import com.rev.onenumber.ui.settings.SettingsScreen
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.CurrencyFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Screen {
    HOME,
    ADD_SPEND,
    HISTORY,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_START_SCREEN = "start_screen"
        const val START_ADD_SPEND = "add_spend"
    }

    private val viewModel: OneNumberViewModel by viewModels {
        val app = application as OneNumberApp
        OneNumberViewModel.Factory(app.spendRepository, app.settingsRepository)
    }

    private var pendingStartScreen by mutableStateOf<Screen?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingStartScreen = parseStartScreen(intent)

        setContent {
            OneNumberTheme {
                val totals by viewModel.totals.collectAsStateWithLifecycle()
                val allSpends by viewModel.allSpends.collectAsStateWithLifecycle()
                val currentDate by viewModel.currentDate.collectAsStateWithLifecycle()
                val reminderEnabled by viewModel.reminderEnabled.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                var currentScreen by remember { mutableStateOf(pendingStartScreen ?: Screen.HOME) }
                var undoDismissJob by remember { mutableStateOf<Job?>(null) }

                LaunchedEffect(pendingStartScreen) {
                    val requested = pendingStartScreen
                    if (requested != null) {
                        currentScreen = requested
                        pendingStartScreen = null
                    }
                }

                BackHandler(enabled = currentScreen != Screen.HOME) {
                    currentScreen = Screen.HOME
                }

                when (currentScreen) {
                    Screen.HOME -> {
                        HomeScreen(
                            totals = totals,
                            snackbarHostState = snackbarHostState,
                            onAddSpendClick = { currentScreen = Screen.ADD_SPEND },
                            onHistoryClick = { currentScreen = Screen.HISTORY },
                            onSettingsClick = { currentScreen = Screen.SETTINGS }
                        )
                    }

                    Screen.ADD_SPEND -> {
                        AddSpendScreen(
                            onBack = { currentScreen = Screen.HOME },
                            onCategorySelected = { amountPaise, paymentType, category ->
                                scope.launch {
                                    val savedId = viewModel.addSpend(
                                        amountPaise = amountPaise,
                                        category = category,
                                        paymentType = paymentType
                                    )
                                    currentScreen = Screen.HOME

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

                    Screen.HISTORY -> {
                        HistoryScreen(
                            spends = allSpends,
                            today = currentDate,
                            onBack = { currentScreen = Screen.HOME },
                            onUpdateSpend = viewModel::updateSpend,
                            onDeleteSpend = viewModel::deleteSpend
                        )
                    }

                    Screen.SETTINGS -> {
                        SettingsScreen(
                            reminderEnabled = reminderEnabled,
                            onBack = { currentScreen = Screen.HOME },
                            onSetReminderEnabled = viewModel::setReminderEnabled,
                            onLoadSpendsForExport = viewModel::getAllSpendsForExport
                        )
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
    }

    private fun parseStartScreen(intent: Intent?): Screen? {
        return when (intent?.getStringExtra(EXTRA_START_SCREEN)) {
            START_ADD_SPEND -> Screen.ADD_SPEND
            else -> null
        }
    }
}
