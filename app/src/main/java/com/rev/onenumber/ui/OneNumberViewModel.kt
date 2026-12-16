package com.rev.onenumber.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rev.onenumber.Screen
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.AppSettings
import com.rev.onenumber.data.DarkModeState
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SecuritySettings
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.data.SpendRepository
import com.rev.onenumber.data.SpendTotals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class OneNumberViewModel(
    private val spendRepository: SpendRepository,
    private val settingsRepository: AppSettings,
    private val todayProvider: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val _currentDate = MutableStateFlow(todayProvider())
    val currentDate: StateFlow<LocalDate> = _currentDate.asStateFlow()

    val totals: StateFlow<SpendTotals> = spendRepository
        .observeTotals(_currentDate)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SpendTotals()
        )

    val allSpends: StateFlow<List<SpendEntity>> = spendRepository
        .observeAllSpends()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val reminderEnabled: StateFlow<Boolean> = settingsRepository
        .reminderEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    val securitySettings: StateFlow<SecuritySettings?> = settingsRepository
        .securitySettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    val darkModeState: StateFlow<DarkModeState?> = settingsRepository
        .darkModeOverride
        .map { DarkModeState(overrideDark = it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    val currency: StateFlow<AppCurrency> = settingsRepository
        .currency
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppCurrency.INR
        )

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _initialLockChecked = MutableStateFlow(false)
    val initialLockChecked: StateFlow<Boolean> = _initialLockChecked.asStateFlow()

    val backStack = mutableStateListOf(Screen.HOME)

    init {
        viewModelScope.launch {
            val initialSecurity = settingsRepository.securitySettings.first()
            _isUnlocked.value = !initialSecurity.isLockEnabled
            _initialLockChecked.value = true
        }
    }

    fun navigateTo(target: Screen) {
        if (backStack.lastOrNull() != target) {
            backStack.add(target)
        }
    }

    fun navigateBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun resetToHome() {
        backStack.clear()
        backStack.add(Screen.HOME)
    }

    fun applyStartScreen(startScreen: Screen?) {
        if (startScreen == null) return
        if (startScreen == Screen.HOME) {
            resetToHome()
        } else if (backStack.lastOrNull() != startScreen) {
            backStack.add(startScreen)
        }
    }

    fun unlock() {
        _isUnlocked.value = true
    }

    fun lockIfEnabled() {
        if (securitySettings.value?.isLockEnabled == true) {
            _isUnlocked.value = false
        }
    }

    fun refreshDate() {
        val today = todayProvider()
        if (_currentDate.value != today) {
            _currentDate.value = today
        }
    }

    suspend fun addSpend(
        amountPaise: Long,
        category: SpendCategory,
        paymentType: PaymentType
    ): Long {
        refreshDate()
        return spendRepository.addSpend(
            amountPaise = amountPaise,
            category = category,
            paymentType = paymentType
        )
    }

    suspend fun addMoney(
        amountPaise: Long,
        paymentType: PaymentType
    ): Long {
        refreshDate()
        return spendRepository.addMoney(
            amountPaise = amountPaise,
            paymentType = paymentType
        )
    }

    fun updateSpend(spend: SpendEntity) {
        viewModelScope.launch {
            spendRepository.updateSpend(spend)
        }
    }

    fun deleteSpend(id: Long) {
        viewModelScope.launch {
            spendRepository.deleteSpend(id)
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setReminderEnabled(enabled)
        }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            settingsRepository.setPin(pin)
        }
    }

    fun clearPin() {
        viewModelScope.launch {
            settingsRepository.clearPin()
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        return settingsRepository.verifyPin(pin)
    }

    fun setFingerprintEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setFingerprintEnabled(enabled)
        }
    }

    fun setDarkMode(dark: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDarkModeOverride(dark)
        }
    }

    fun setCurrency(currency: AppCurrency) {
        viewModelScope.launch {
            settingsRepository.setCurrency(currency)
        }
    }

    suspend fun getAllSpendsForExport(): List<SpendEntity> {
        return spendRepository.getAllSpendsOnce()
    }

    class Factory(
        private val spendRepository: SpendRepository,
        private val settingsRepository: AppSettings
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OneNumberViewModel(spendRepository, settingsRepository) as T
        }
    }
}
