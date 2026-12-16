package com.rev.onenumber.ui

import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.ReminderSettings
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendDao
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.data.SpendRepository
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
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
    fun addUndoEditDeleteAndMonthRolloverUpdateTotalsCorrectly() = runTest(testDispatcher) {
        var currentDay = LocalDate.of(2026, 12, 31)
        val dao = InMemorySpendDao()
        val repo = SpendRepository(dao, zoneIdProvider = { istZone })
        val settings = FakeReminderSettings()
        val vm = OneNumberViewModel(repo, settings, todayProvider = { currentDay })

        val totalsJob = launch { vm.totals.collect() }
        val spendsJob = launch { vm.allSpends.collect() }
        val reminderJob = launch { vm.reminderEnabled.collect() }
        advanceUntilIdle()

        // Seed an earlier spend from Dec 10 + today (Dec 31)
        val dec10 = ZonedDateTime.of(2026, 12, 10, 10, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val dec31 = ZonedDateTime.of(2026, 12, 31, 12, 0, 0, 0, istZone).toInstant().toEpochMilli()
        repo.addSpend(50_000L, SpendCategory.SHOPPING, PaymentType.CARD, dec10)
        val idToUndo = repo.addSpend(12_000L, SpendCategory.FOOD, PaymentType.UPI, dec31)
        advanceUntilIdle()

        assertEquals(62_000L, vm.totals.value.monthPaise)
        assertEquals(12_000L, vm.totals.value.todayPaise)
        assertEquals(2, vm.allSpends.value.size)

        // Undo removes the spend and updates both totals
        vm.deleteSpend(idToUndo)
        advanceUntilIdle()
        assertEquals(50_000L, vm.totals.value.monthPaise)
        assertEquals(0L, vm.totals.value.todayPaise)
        assertEquals(1, vm.allSpends.value.size)

        // Add another spend on Dec 31, then edit it
        val dec31Id = repo.addSpend(9_000L, SpendCategory.TRAVEL, PaymentType.CASH, dec31)
        advanceUntilIdle()
        assertEquals(59_000L, vm.totals.value.monthPaise)
        assertEquals(9_000L, vm.totals.value.todayPaise)

        vm.updateSpend(SpendEntity(dec31Id, 15_000L, SpendCategory.OTHER, PaymentType.UPI, dec31))
        advanceUntilIdle()
        assertEquals(65_000L, vm.totals.value.monthPaise)
        assertEquals(15_000L, vm.totals.value.todayPaise)

        // Roll over to Jan 1 -> month and today reset to 0 while History retains older spends
        currentDay = LocalDate.of(2027, 1, 1)
        vm.refreshDate()
        advanceUntilIdle()
        assertEquals(0L, vm.totals.value.monthPaise)
        assertEquals(0L, vm.totals.value.todayPaise)
        assertEquals(2, vm.allSpends.value.size)

        // Reminder setting toggle
        assertFalse(vm.reminderEnabled.value)
        vm.setReminderEnabled(true)
        advanceUntilIdle()
        assertTrue(vm.reminderEnabled.value)

        totalsJob.cancel()
        spendsJob.cancel()
        reminderJob.cancel()
    }

    private class FakeReminderSettings : ReminderSettings {
        private val state = MutableStateFlow(false)
        override val reminderEnabled: Flow<Boolean> = state
        override suspend fun setReminderEnabled(enabled: Boolean) {
            state.value = enabled
        }
    }

    private class InMemorySpendDao : SpendDao {
        private val items = MutableStateFlow<List<SpendEntity>>(emptyList())
        private var nextId = 1L

        override fun observeSumSince(startMillis: Long): Flow<Long> =
            items.map { list -> list.filter { it.timestampMillis >= startMillis }.sumOf { it.amountPaise } }

        override suspend fun getSumSince(startMillis: Long): Long =
            items.value.filter { it.timestampMillis >= startMillis }.sumOf { it.amountPaise }

        override fun observeAllNewestFirst(): Flow<List<SpendEntity>> =
            items.map { list -> list.sortedWith(compareByDescending<SpendEntity> { it.timestampMillis }.thenByDescending { it.id }) }

        override suspend fun getAllNewestFirst(): List<SpendEntity> =
            items.value.sortedWith(compareByDescending<SpendEntity> { it.timestampMillis }.thenByDescending { it.id })

        override suspend fun insert(spend: SpendEntity): Long {
            val id = if (spend.id == 0L) nextId++ else spend.id
            items.value = items.value.filterNot { it.id == id } + spend.copy(id = id)
            return id
        }

        override suspend fun update(spend: SpendEntity) {
            items.value = items.value.map { if (it.id == spend.id) spend else it }
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }
    }
}
