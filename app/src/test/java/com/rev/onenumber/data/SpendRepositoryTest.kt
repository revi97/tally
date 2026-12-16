package com.rev.onenumber.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class SpendRepositoryTest {
    private val istZone = ZoneId.of("Asia/Kolkata")

    @Test
    fun totalsComputeMonthSinceFirstAndTodaySinceMidnight() = runTest {
        val fakeDao = FakeSpendDao()
        var changedCount = 0
        val repo = SpendRepository(
            spendDao = fakeDao,
            zoneIdProvider = { istZone },
            onDataChanged = { changedCount++ }
        )

        val prevMonth = ZonedDateTime.of(2026, 11, 28, 20, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val earlierThisMonth = ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val todaySpend = ZonedDateTime.of(2026, 12, 16, 11, 30, 0, 0, istZone).toInstant().toEpochMilli()

        repo.addSpend(50_000L, SpendCategory.SHOPPING, PaymentType.CARD, prevMonth)
        repo.addSpend(700_000L, SpendCategory.FOOD, PaymentType.UPI, earlierThisMonth)
        repo.addSpend(12_000L, SpendCategory.TRAVEL, PaymentType.CASH, todaySpend)

        val totals = repo.observeTotals(MutableStateFlow(LocalDate.of(2026, 12, 16))).first()
        assertEquals(712_000L, totals.monthPaise)
        assertEquals(12_000L, totals.todayPaise)
        assertEquals(3, changedCount)
    }

    @Test
    fun deletingOrUpdatingSpendUpdatesTotals() = runTest {
        val fakeDao = FakeSpendDao()
        val repo = SpendRepository(spendDao = fakeDao, zoneIdProvider = { istZone })
        val today = LocalDate.of(2026, 12, 16)
        val ts = ZonedDateTime.of(2026, 12, 16, 12, 0, 0, 0, istZone).toInstant().toEpochMilli()

        val id1 = repo.addSpend(12_000L, SpendCategory.FOOD, PaymentType.UPI, ts)
        val id2 = repo.addSpend(8_000L, SpendCategory.OTHER, PaymentType.CASH, ts)

        assertEquals(20_000L, repo.getTotalsOnce(today).todayPaise)

        repo.updateSpend(SpendEntity(id2, 10_000L, SpendCategory.TRAVEL, PaymentType.CARD, ts))
        assertEquals(22_000L, repo.getTotalsOnce(today).todayPaise)

        repo.deleteSpend(id1)
        assertEquals(10_000L, repo.getTotalsOnce(today).todayPaise)
    }

    private class FakeSpendDao : SpendDao {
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
            val inserted = spend.copy(id = id)
            items.value = items.value.filterNot { it.id == id } + inserted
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
