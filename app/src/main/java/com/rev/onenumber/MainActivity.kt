package com.rev.onenumber

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rev.onenumber.ui.OneNumberViewModel
import com.rev.onenumber.ui.home.HomeScreen
import com.rev.onenumber.ui.theme.OneNumberTheme

class MainActivity : ComponentActivity() {
    private val viewModel: OneNumberViewModel by viewModels {
        val app = application as OneNumberApp
        OneNumberViewModel.Factory(app.spendRepository, app.settingsRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            OneNumberTheme {
                val totals by viewModel.totals.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                HomeScreen(
                    totals = totals,
                    snackbarHostState = snackbarHostState,
                    onAddSpendClick = {},
                    onHistoryClick = {},
                    onSettingsClick = {}
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDate()
    }
}
