package com.rev.onenumber.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class SpendRepositoryTest {
    private val istZone = ZoneId.of("Asia/Kolkata")

    @Test
    fun totalsComputeMonthTodayAndDebitBalance() = runTest {
        val fakeDao = FakeSpendDao()
        var changedCount = 0
        val repo = SpendRepository(
            spendDao = fakeDao,
            zoneIdProvider = { istZone },
            onDataChanged = { changedCount++ }
        )

        val prevMonth = ZonedDateTime.of(2026, 11, 28, 20, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val earlierThisMonth = ZonedDateTime.of(2026, 12, 1, 0, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val lastMillisYesterday = ZonedDateTime.of(2026, 12, 15, 23, 59, 59, 999_000_000, istZone).toInstant().toEpochMilli()
        val firstMillisToday = ZonedDateTime.of(2026, 12, 16, 0, 0, 0, 0, istZone).toInstant().toEpochMilli()

        repo.addMoney(1_000_000L, PaymentType.UPI, earlierThisMonth)
        repo.addSpend(50_000L, SpendCategory.SHOPPING, PaymentType.DEBIT_CARD, prevMonth)
        repo.addSpend(600_000L, SpendCategory.FOOD, PaymentType.UPI, earlierThisMonth)
        repo.addSpend(100_000L, SpendCategory.OTHER, PaymentType.CASH, lastMillisYesterday, note = "Gifts")
        repo.addSpend(12_000L, SpendCategory.TRAVEL, PaymentType.CREDIT_CARD, firstMillisToday)

        val totals = repo.observeTotals(MutableStateFlow(LocalDate.of(2026, 12, 16))).first()
        assertEquals(712_000L, totals.monthPaise)
        assertEquals(12_000L, totals.todayPaise)
        assertEquals(1_000_000L, totals.addedTotalPaise)
        assertEquals(762_000L, totals.spentTotalPaise)
        assertEquals(238_000L, totals.balancePaise)
        assertTrue(totals.hasAddedMoney)
        assertEquals(5, changedCount)
    }

    @Test
    fun negativeBalanceAndDeletingOrUpdatingEntriesWork() = runTest {
        val fakeDao = FakeSpendDao()
        val repo = SpendRepository(spendDao = fakeDao, zoneIdProvider = { istZone })
        val today = LocalDate.of(2026, 12, 16)
        val ts = ZonedDateTime.of(2026, 12, 16, 12, 0, 0, 0, istZone).toInstant().toEpochMilli()

        val moneyId = repo.addMoney(10_000L, PaymentType.UPI, ts)
        val id1 = repo.addSpend(12_000L, SpendCategory.FOOD, PaymentType.UPI, ts)
        val id2 = repo.addSpend(8_000L, SpendCategory.OTHER, PaymentType.CASH, ts)

        val initial = repo.getTotalsOnce(today)
        assertEquals(20_000L, initial.todayPaise)
        assertEquals(-10_000L, initial.balancePaise)

        repo.updateSpend(SpendEntity(id2, 10_000L, SpendCategory.TRAVEL, PaymentType.CREDIT_CARD, ts))
        assertEquals(22_000L, repo.getTotalsOnce(today).todayPaise)

        repo.deleteSpend(id1)
        assertEquals(10_000L, repo.getTotalsOnce(today).todayPaise)
        assertEquals(0L, repo.getTotalsOnce(today).balancePaise)

        repo.deleteSpend(moneyId)
        assertFalse(repo.getTotalsOnce(today).hasAddedMoney)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroSpendAmount() = runTest {
        val repo = SpendRepository(FakeSpendDao(), zoneIdProvider = { istZone })
        repo.addSpend(0L, SpendCategory.FOOD, PaymentType.UPI)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeAddMoneyAmount() = runTest {
        val repo = SpendRepository(FakeSpendDao(), zoneIdProvider = { istZone })
        repo.addMoney(-100L, PaymentType.UPI)
    }

    private class FakeSpendDao : SpendDao {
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
            val inserted = spend.copy(id = id)
            items.value = items.value.filterNot { it.id == id } + inserted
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
