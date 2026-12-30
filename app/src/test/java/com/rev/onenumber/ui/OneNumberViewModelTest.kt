package com.rev.onenumber.ui

import com.rev.onenumber.Screen
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.AppSettings
import com.rev.onenumber.data.DarkModeState
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.ExchangeRateService
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.ReminderTime
import com.rev.onenumber.data.SecuritySettings
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendDao
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.data.SpendRepository
import com.rev.onenumber.util.FxRatesSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OneNumberViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val istZone = ZoneId.of("Asia/Kolkata")

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun addUndoEditDeleteBalanceAndSecuritySettingsWork() = runTest(testDispatcher) {
        var currentDay = LocalDate.of(2026, 12, 31)
        val dao = InMemorySpendDao()
        val repo = SpendRepository(dao, zoneIdProvider = { istZone })
        val settings = FakeAppSettings()
        val rateService = ExchangeRateService(
            httpGet = { """{"result":"success","rates":{"USD":1.0,"INR":86.0,"EUR":0.91}}""" }
        )
        val vm = OneNumberViewModel(
            spendRepository = repo,
            settingsRepository = settings,
            exchangeRateService = rateService,
            todayProvider = { currentDay },
            nowMillisProvider = { 1_700_000_000_000L }
        )

        val totalsJob = launch { vm.totals.collect() }
        val spendsJob = launch { vm.allSpends.collect() }
        val reminderJob = launch { vm.reminderEnabled.collect() }
        val securityJob = launch { vm.securitySettings.collect() }
        val darkJob = launch { vm.darkModeState.collect() }
        advanceUntilIdle()

        // Add money total (₹ 1,000) and spends debiting from it
        val dec10 = ZonedDateTime.of(2026, 12, 10, 10, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val dec31 = ZonedDateTime.of(2026, 12, 31, 12, 0, 0, 0, istZone).toInstant().toEpochMilli()
        repo.addMoney(100_000L, PaymentType.UPI, dec10)
        repo.addSpend(50_000L, SpendCategory.SHOPPING, PaymentType.DEBIT_CARD, dec10)
        val idToUndo = repo.addSpend(12_000L, SpendCategory.FOOD, PaymentType.UPI, dec31)
        advanceUntilIdle()

        assertEquals(62_000L, vm.totals.value.monthPaise)
        assertEquals(12_000L, vm.totals.value.todayPaise)
        assertEquals(100_000L, vm.totals.value.addedTotalPaise)
        assertEquals(38_000L, vm.totals.value.balancePaise)
        assertEquals(3, vm.allSpends.value.size)

        // Undo removes the spend and updates both totals and balance
        vm.deleteSpend(idToUndo)
        advanceUntilIdle()
        assertEquals(50_000L, vm.totals.value.monthPaise)
        assertEquals(0L, vm.totals.value.todayPaise)
        assertEquals(50_000L, vm.totals.value.balancePaise)

        // Roll over to Jan 1 -> month/today reset to 0 while balance & history persist
        currentDay = LocalDate.of(2027, 1, 1)
        vm.refreshDate()
        advanceUntilIdle()
        assertEquals(0L, vm.totals.value.monthPaise)
        assertEquals(0L, vm.totals.value.todayPaise)
        assertEquals(50_000L, vm.totals.value.balancePaise)
        assertEquals(2, vm.allSpends.value.size)

        // Reminder + PIN + Fingerprint settings
        assertFalse(vm.reminderEnabled.value)
        vm.setReminderEnabled(true)
        vm.setPin("2468")
        vm.setFingerprintEnabled(true)
        advanceUntilIdle()

        assertTrue(vm.reminderEnabled.value)
        assertTrue(vm.securitySettings.value!!.pinEnabled)
        assertTrue(vm.securitySettings.value!!.fingerprintEnabled)
        assertTrue(vm.verifyPin("2468"))
        assertFalse(vm.verifyPin("0000"))

        vm.lockIfEnabled()
        assertFalse(vm.isUnlocked.value)
        vm.unlock()
        assertTrue(vm.isUnlocked.value)

        vm.navigateTo(Screen.HISTORY)
        vm.navigateTo(Screen.SETTINGS)
        assertEquals(Screen.SETTINGS, vm.backStack.last())
        vm.navigateBack()
        assertEquals(Screen.HISTORY, vm.backStack.last())
        vm.navigateBack()
        assertEquals(Screen.HOME, vm.backStack.last())

        vm.clearPin()
        vm.setDarkMode(true)
        advanceUntilIdle()
        assertFalse(vm.securitySettings.value!!.pinEnabled)
        assertEquals(true, vm.darkModeState.value?.overrideDark)

        vm.setDarkMode(false)
        vm.setLocalCurrency(AppCurrency.INR)
        vm.setCurrency(AppCurrency.USD)
        vm.setReminderTime(7, 45)
        vm.completeOnboarding()
        assertTrue(vm.refreshExchangeRatesNow())
        advanceUntilIdle()
        assertEquals(false, vm.darkModeState.value?.overrideDark)
        assertEquals(AppCurrency.USD, vm.currency.value)
        assertEquals(AppCurrency.INR, vm.localCurrency.value)
        assertEquals(ReminderTime(7, 45), vm.reminderTime.value)
        assertEquals(true, vm.onboardingCompleted.value)
        assertTrue(vm.fxRates.value.isLive)
        assertEquals(86.0, vm.fxRates.value.ratesPerUsd["INR"]!!, 0.0001)
        // Changing adding currency to USD keeps month/balance totals in local currency (INR)
        assertEquals(100_000L, vm.totals.value.addedTotalPaise)
        assertEquals(50_000L, vm.totals.value.balancePaise)

        // Adding $10 USD converts to INR at 86.0 -> ₹ 860 while preserving $10 entry
        val foreignId = vm.addSpend(1_000L, PaymentType.CREDIT_CARD, note = "Cloud")
        advanceUntilIdle()
        val savedForeign = vm.allSpends.value.first { it.id == foreignId }
        assertEquals(86_000L, savedForeign.amountPaise)
        assertEquals("INR", savedForeign.localCurrencyCode)
        assertEquals(1_000L, savedForeign.entryAmountPaise)
        assertEquals("USD", savedForeign.entryCurrencyCode)
        assertEquals("Cloud", savedForeign.note)

        // Switching local currency to EUR later leaves earlier INR spends untouched
        vm.setLocalCurrency(AppCurrency.EUR)
        advanceUntilIdle()
        assertEquals("INR", vm.allSpends.value.first { it.id == foreignId }.localCurrencyCode)

        totalsJob.cancel()
        spendsJob.cancel()
        reminderJob.cancel()
        securityJob.cancel()
        darkJob.cancel()
    }

    private class FakeAppSettings : AppSettings {
        private val reminder = MutableStateFlow(false)
        private val reminderTimeFlow = MutableStateFlow(ReminderTime())
        private val permissionAskedFlow = MutableStateFlow(false)
        private val onboardingFlow = MutableStateFlow(false)
        private val security = MutableStateFlow(SecuritySettings())
        private val darkMode = MutableStateFlow<Boolean?>(null)
        private val selectedCurrency = MutableStateFlow(AppCurrency.INR)
        private val selectedLocalCurrency = MutableStateFlow(AppCurrency.INR)
        private val fxRatesFlow = MutableStateFlow(FxRatesSnapshot())
        private val autoCaptureFlow = MutableStateFlow(false)
        private val autoUpdateFlow = MutableStateFlow(false)
        private val lastUpdateCheckFlow = MutableStateFlow(0L)
        private val monthlyCapFlow = MutableStateFlow(0L)
        private var storedPin: String? = null
        private var lastReminderPostedDate: String? = null

        override val reminderEnabled: Flow<Boolean> = reminder
        override val reminderTime: Flow<ReminderTime> = reminderTimeFlow
        override val notificationPermissionAsked: Flow<Boolean> = permissionAskedFlow
        override val onboardingCompleted: Flow<Boolean> = onboardingFlow
        override val securitySettings: Flow<SecuritySettings> = security
        override val darkModeOverride: Flow<Boolean?> = darkMode
        override val currency: Flow<AppCurrency> = selectedCurrency
        override val localCurrency: Flow<AppCurrency> = selectedLocalCurrency
        override val fxRates: Flow<FxRatesSnapshot> = fxRatesFlow
        override val autoCaptureEnabled: Flow<Boolean> = autoCaptureFlow
        override val autoUpdateCheckEnabled: Flow<Boolean> = autoUpdateFlow
        override val lastUpdateCheckAtMillis: Flow<Long> = lastUpdateCheckFlow
        override val monthlyCapPaise: Flow<Long> = monthlyCapFlow

        override suspend fun setReminderEnabled(enabled: Boolean) {
            reminder.value = enabled
        }

        override suspend fun setReminderTime(hour: Int, minute: Int) {
            reminderTimeFlow.value = ReminderTime(hour, minute)
        }

        override suspend fun setNotificationPermissionAsked(asked: Boolean) {
            permissionAskedFlow.value = asked
        }

        override suspend fun setOnboardingCompleted(completed: Boolean) {
            onboardingFlow.value = completed
        }

        override suspend fun getLastReminderPostedDate(): String? = lastReminderPostedDate

        override suspend fun setLastReminderPostedDate(date: String) {
            lastReminderPostedDate = date
        }

        override suspend fun setPin(pin: String) {
            storedPin = pin
            security.value = security.value.copy(pinEnabled = true)
        }

        override suspend fun clearPin() {
            storedPin = null
            security.value = security.value.copy(pinEnabled = false)
        }

        override suspend fun verifyPin(pin: String): Boolean = storedPin == pin

        override suspend fun setFingerprintEnabled(enabled: Boolean) {
            security.value = security.value.copy(fingerprintEnabled = enabled)
        }

        override suspend fun setDarkModeOverride(dark: Boolean) {
            darkMode.value = dark
        }

        override suspend fun setCurrency(currency: AppCurrency) {
            selectedCurrency.value = currency
        }

        override suspend fun setLocalCurrency(currency: AppCurrency) {
            selectedLocalCurrency.value = currency
        }

        override suspend fun saveFxRates(ratesPerUsd: Map<String, Double>, updatedAtMillis: Long) {
            fxRatesFlow.value = FxRatesSnapshot(
                ratesPerUsd = ratesPerUsd,
                updatedAtMillis = updatedAtMillis,
                isLive = true
            )
        }

        override suspend fun setAutoCaptureEnabled(enabled: Boolean) {
            autoCaptureFlow.value = enabled
        }

        override suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
            autoUpdateFlow.value = enabled
        }

        override suspend fun setLastUpdateCheckAtMillis(timestampMillis: Long) {
            lastUpdateCheckFlow.value = timestampMillis
        }

        override suspend fun setMonthlyCapPaise(capPaise: Long) {
            monthlyCapFlow.value = capPaise
        }
    }

    private class InMemorySpendDao : SpendDao {
        private val items = MutableStateFlow<List<SpendEntity>>(emptyList())
        private var nextId = 1L

        override fun observeSumSince(
            startMillis: Long,
            localCurrencyCode: String,
            entryType: EntryType
        ): Flow<Long> =
            items.map { list ->
                list.filter {
                    it.entryType == entryType &&
                        it.localCurrencyCode == localCurrencyCode &&
                        it.timestampMillis >= startMillis
                }.sumOf { it.amountPaise }
            }

        override suspend fun getSumSince(
            startMillis: Long,
            localCurrencyCode: String,
            entryType: EntryType
        ): Long =
            items.value.filter {
                it.entryType == entryType &&
                    it.localCurrencyCode == localCurrencyCode &&
                    it.timestampMillis >= startMillis
            }.sumOf { it.amountPaise }

        override fun observeTotalSum(entryType: EntryType, localCurrencyCode: String): Flow<Long> =
            items.map { list ->
                list.filter {
                    it.entryType == entryType && it.localCurrencyCode == localCurrencyCode
                }.sumOf { it.amountPaise }
            }

        override suspend fun getTotalSum(entryType: EntryType, localCurrencyCode: String): Long =
            items.value.filter {
                it.entryType == entryType && it.localCurrencyCode == localCurrencyCode
            }.sumOf { it.amountPaise }

        override fun observeAllNewestFirst(): Flow<List<SpendEntity>> =
            items.map { list -> list.sortedWith(compareByDescending<SpendEntity> { it.timestampMillis }.thenByDescending { it.id }) }

        override suspend fun getAllNewestFirst(): List<SpendEntity> =
            items.value.sortedWith(compareByDescending<SpendEntity> { it.timestampMillis }.thenByDescending { it.id })

        override suspend fun insert(spend: SpendEntity): Long {
            val id = if (spend.id == 0L) nextId++ else spend.id
            items.value = items.value.filterNot { it.id == id } + spend.copy(id = id)
            return id
        }

        override suspend fun insertAll(spends: List<SpendEntity>): List<Long> =
            spends.map { insert(it) }

        override suspend fun update(spend: SpendEntity) {
            items.value = items.value.map { if (it.id == spend.id) spend else it }
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }
    }
}
