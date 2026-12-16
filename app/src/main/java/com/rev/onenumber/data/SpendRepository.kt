package com.rev.onenumber.data

import com.rev.onenumber.util.DateTimeUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate
import java.time.ZoneId

class SpendRepository(
    private val spendDao: SpendDao,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val onDataChanged: () -> Unit = {}
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTotals(currentDateFlow: Flow<LocalDate>): Flow<SpendTotals> {
        return currentDateFlow.flatMapLatest { today ->
            val zoneId = zoneIdProvider()
            val monthStart = DateTimeUtils.startOfMonthMillis(today, zoneId)
            val todayStart = DateTimeUtils.startOfTodayMillis(today, zoneId)
            combine(
                spendDao.observeSumSince(monthStart, EntryType.SPEND),
                spendDao.observeSumSince(todayStart, EntryType.SPEND),
                spendDao.observeTotalSum(EntryType.ADD_MONEY),
                spendDao.observeTotalSum(EntryType.SPEND)
            ) { monthPaise, todayPaise, addedTotalPaise, spentTotalPaise ->
                SpendTotals(
                    monthPaise = monthPaise,
                    todayPaise = todayPaise,
                    addedTotalPaise = addedTotalPaise,
                    spentTotalPaise = spentTotalPaise
                )
            }
        }
    }

    suspend fun getTotalsOnce(today: LocalDate = LocalDate.now(zoneIdProvider())): SpendTotals {
        val zoneId = zoneIdProvider()
        val monthStart = DateTimeUtils.startOfMonthMillis(today, zoneId)
        val todayStart = DateTimeUtils.startOfTodayMillis(today, zoneId)
        return SpendTotals(
            monthPaise = spendDao.getSumSince(monthStart, EntryType.SPEND),
            todayPaise = spendDao.getSumSince(todayStart, EntryType.SPEND),
            addedTotalPaise = spendDao.getTotalSum(EntryType.ADD_MONEY),
            spentTotalPaise = spendDao.getTotalSum(EntryType.SPEND)
        )
    }

    fun observeAllSpends(): Flow<List<SpendEntity>> = spendDao.observeAllNewestFirst()

    suspend fun getAllSpendsOnce(): List<SpendEntity> = spendDao.getAllNewestFirst()

    suspend fun addSpend(
        amountPaise: Long,
        category: SpendCategory,
        paymentType: PaymentType,
        timestampMillis: Long = System.currentTimeMillis(),
        note: String = ""
    ): Long {
        require(amountPaise > 0L) { "Amount must be positive" }
        val cleanNote = if (category == SpendCategory.OTHER) note.trim().take(60) else ""
        val id = spendDao.insert(
            SpendEntity(
                amountPaise = amountPaise,
                category = category,
                paymentType = paymentType,
                timestampMillis = timestampMillis,
                entryType = EntryType.SPEND,
                note = cleanNote
            )
        )
        onDataChanged()
        return id
    }

    suspend fun addMoney(
        amountPaise: Long,
        paymentType: PaymentType = PaymentType.UPI,
        timestampMillis: Long = System.currentTimeMillis()
    ): Long {
        require(amountPaise > 0L) { "Amount must be positive" }
        val id = spendDao.insert(
            SpendEntity(
                amountPaise = amountPaise,
                category = SpendCategory.OTHER,
                paymentType = paymentType,
                timestampMillis = timestampMillis,
                entryType = EntryType.ADD_MONEY
            )
        )
        onDataChanged()
        return id
    }

    suspend fun updateSpend(spend: SpendEntity) {
        require(spend.amountPaise > 0L) { "Amount must be positive" }
        spendDao.update(spend)
        onDataChanged()
    }

    suspend fun deleteSpend(id: Long) {
        spendDao.deleteById(id)
        onDataChanged()
    }
}
