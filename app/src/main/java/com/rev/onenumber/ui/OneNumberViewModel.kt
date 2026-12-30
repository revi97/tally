package com.rev.onenumber.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rev.onenumber.Screen
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.AppSettings
import com.rev.onenumber.data.CapturedDraftEntity
import com.rev.onenumber.data.CapturedDraftRepository
import com.rev.onenumber.data.DarkModeState
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.ExchangeRateService
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.ReminderTime
import com.rev.onenumber.data.SecuritySettings
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.data.SpendRepository
import com.rev.onenumber.data.SpendTotals
import com.rev.onenumber.util.FxRatesSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class OneNumberViewModel(
    private val spendRepository: SpendRepository,
    private val settingsRepository: AppSettings,
    private val exchangeRateService: ExchangeRateService = ExchangeRateService(),
    private val capturedDraftRepository: CapturedDraftRepository? = null,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _currentDate = MutableStateFlow(todayProvider())
    val currentDate: StateFlow<LocalDate> = _currentDate.asStateFlow()

    val localCurrency: StateFlow<AppCurrency> = settingsRepository
        .localCurrency
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppCurrency.detectDeviceLocalCurrency()
        )

    val totals: StateFlow<SpendTotals> = spendRepository
        .observeTotals(_currentDate, localCurrency)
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

    val reminderTime: StateFlow<ReminderTime> = settingsRepository
        .reminderTime
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ReminderTime()
        )

    val notificationPermissionAsked: StateFlow<Boolean?> = settingsRepository
        .notificationPermissionAsked
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    val onboardingCompleted: StateFlow<Boolean?> = settingsRepository
        .onboardingCompleted
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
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

    val fxRates: StateFlow<FxRatesSnapshot> = settingsRepository
        .fxRates
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = FxRatesSnapshot()
        )

    val autoCaptureEnabled: StateFlow<Boolean> = settingsRepository
        .autoCaptureEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    val pendingDrafts: StateFlow<List<CapturedDraftEntity>> =
        (capturedDraftRepository?.observePendingDrafts() ?: flowOf(emptyList()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    private val _activeDraftForEdit = MutableStateFlow<CapturedDraftEntity?>(null)
    val activeDraftForEdit: StateFlow<CapturedDraftEntity?> = _activeDraftForEdit.asStateFlow()

    private val _isRefreshingRates = MutableStateFlow(false)
    val isRefreshingRates: StateFlow<Boolean> = _isRefreshingRates.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _initialLockChecked = MutableStateFlow(false)
    val initialLockChecked: StateFlow<Boolean> = _initialLockChecked.asStateFlow()

    private var lastOpenRateCheckMillis: Long = 0L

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
            val popped = backStack.removeAt(backStack.lastIndex)
            if (popped == Screen.ADD_SPEND || popped == Screen.ADD_MONEY) {
                _activeDraftForEdit.value = null
            }
        }
    }

    fun resetToHome() {
        _activeDraftForEdit.value = null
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
        paymentType: PaymentType,
        note: String = "",
        category: SpendCategory = SpendCategory.OTHER,
        entryCurrencyOverride: AppCurrency? = null,
        draftIdToConsume: Long? = null
    ): Long {
        refreshDate()
        val id = spendRepository.addSpend(
            amountPaise = amountPaise,
            category = category,
            paymentType = paymentType,
            note = note,
            entryCurrency = entryCurrencyOverride ?: currency.value,
            localCurrency = localCurrency.value,
            fxRates = fxRates.value
        )
        if (draftIdToConsume != null) {
            capturedDraftRepository?.dismissDraft(draftIdToConsume)
            _activeDraftForEdit.value = null
        }
        return id
    }

    suspend fun addMoney(
        amountPaise: Long,
        paymentType: PaymentType,
        entryCurrencyOverride: AppCurrency? = null,
        draftIdToConsume: Long? = null
    ): Long {
        refreshDate()
        val id = spendRepository.addMoney(
            amountPaise = amountPaise,
            paymentType = paymentType,
            entryCurrency = entryCurrencyOverride ?: currency.value,
            localCurrency = localCurrency.value,
            fxRates = fxRates.value
        )
        if (draftIdToConsume != null) {
            capturedDraftRepository?.dismissDraft(draftIdToConsume)
            _activeDraftForEdit.value = null
        }
        return id
    }

    fun setAutoCaptureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoCaptureEnabled(enabled)
        }
    }

    suspend fun confirmCapturedDraft(draft: CapturedDraftEntity): Long? {
        val repo = capturedDraftRepository ?: return null
        refreshDate()
        return repo.confirmDraft(
            draft = draft,
            spendRepository = spendRepository,
            localCurrency = localCurrency.value,
            fxRates = fxRates.value
        )
    }

    fun dismissCapturedDraft(id: Long) {
        viewModelScope.launch {
            capturedDraftRepository?.dismissDraft(id)
        }
    }

    fun dismissAllCapturedDrafts() {
        viewModelScope.launch {
            capturedDraftRepository?.dismissAll()
        }
    }

    fun startEditingDraft(draft: CapturedDraftEntity) {
        _activeDraftForEdit.value = draft
        val target = if (draft.entryType == EntryType.ADD_MONEY) Screen.ADD_MONEY else Screen.ADD_SPEND
        if (backStack.lastOrNull() != target) {
            backStack.add(target)
        }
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

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.setReminderTime(hour, minute)
        }
    }

    fun markNotificationPermissionAsked() {
        viewModelScope.launch {
            settingsRepository.setNotificationPermissionAsked(true)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(true)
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

    fun setLocalCurrency(currency: AppCurrency) {
        viewModelScope.launch {
            settingsRepository.setLocalCurrency(currency)
        }
    }

    fun refreshExchangeRatesOnOpen() {
        val now = nowMillisProvider()
        if (_isRefreshingRates.value) return
        if (lastOpenRateCheckMillis > 0L && (now - lastOpenRateCheckMillis) < OPEN_RATE_DEBOUNCE_MS) {
            return
        }
        lastOpenRateCheckMillis = now
        viewModelScope.launch {
            refreshExchangeRatesNow()
        }
    }

    suspend fun refreshExchangeRatesNow(): Boolean {
        if (_isRefreshingRates.value) return false
        _isRefreshingRates.value = true
        return try {
            val result = exchangeRateService.fetchLatestUsdRates()
            val rates = result.getOrNull() ?: return false
            settingsRepository.saveFxRates(rates, nowMillisProvider())
            true
        } finally {
            _isRefreshingRates.value = false
        }
    }

    suspend fun getAllSpendsForExport(): List<SpendEntity> {
        return spendRepository.getAllSpendsOnce()
    }

    suspend fun importCsvEntries(entries: List<SpendEntity>): SpendRepository.CsvImportSummary {
        return spendRepository.importSpends(entries)
    }

    companion object {
        private const val OPEN_RATE_DEBOUNCE_MS = 5 * 60_000L
    }

    class Factory(
        private val spendRepository: SpendRepository,
        private val settingsRepository: AppSettings,
        private val exchangeRateService: ExchangeRateService = ExchangeRateService(),
        private val capturedDraftRepository: CapturedDraftRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OneNumberViewModel(
                spendRepository = spendRepository,
                settingsRepository = settingsRepository,
                exchangeRateService = exchangeRateService,
                capturedDraftRepository = capturedDraftRepository
            ) as T
        }
    }
}
