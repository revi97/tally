package com.rev.onenumber.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rev.onenumber.data.AppSettings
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

    val securitySettings: StateFlow<SecuritySettings> = settingsRepository
        .securitySettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SecuritySettings()
        )

    val darkModeOverride: StateFlow<Boolean?> = settingsRepository
        .darkModeOverride
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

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
