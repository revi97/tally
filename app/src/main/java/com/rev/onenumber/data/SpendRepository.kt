package com.rev.onenumber.data

import com.rev.onenumber.util.CurrencyConverter
import com.rev.onenumber.util.DateTimeUtils
import com.rev.onenumber.util.FxRatesSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.ZoneId

class SpendRepository(
    private val spendDao: SpendDao,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val onDataChanged: () -> Unit = {}
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTotals(
        currentDateFlow: Flow<LocalDate>,
        localCurrencyFlow: Flow<AppCurrency> = flowOf(AppCurrency.INR)
    ): Flow<SpendTotals> {
        return combine(currentDateFlow, localCurrencyFlow) { today, localCurrency ->
            today to localCurrency.code
        }.flatMapLatest { (today, localCode) ->
            val zoneId = zoneIdProvider()
            val monthStart = DateTimeUtils.startOfMonthMillis(today, zoneId)
            val todayStart = DateTimeUtils.startOfTodayMillis(today, zoneId)
            combine(
                spendDao.observeSumSince(monthStart, localCode, EntryType.SPEND),
                spendDao.observeSumSince(todayStart, localCode, EntryType.SPEND),
                spendDao.observeTotalSum(EntryType.ADD_MONEY, localCode),
                spendDao.observeTotalSum(EntryType.SPEND, localCode)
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

    suspend fun getTotalsOnce(
        today: LocalDate = LocalDate.now(zoneIdProvider()),
        localCurrency: AppCurrency = AppCurrency.INR
    ): SpendTotals {
        val zoneId = zoneIdProvider()
        val monthStart = DateTimeUtils.startOfMonthMillis(today, zoneId)
        val todayStart = DateTimeUtils.startOfTodayMillis(today, zoneId)
        val localCode = localCurrency.code
        return SpendTotals(
            monthPaise = spendDao.getSumSince(monthStart, localCode, EntryType.SPEND),
            todayPaise = spendDao.getSumSince(todayStart, localCode, EntryType.SPEND),
            addedTotalPaise = spendDao.getTotalSum(EntryType.ADD_MONEY, localCode),
            spentTotalPaise = spendDao.getTotalSum(EntryType.SPEND, localCode)
        )
    }

    fun observeAllSpends(): Flow<List<SpendEntity>> = spendDao.observeAllNewestFirst()

    suspend fun getAllSpendsOnce(): List<SpendEntity> = spendDao.getAllNewestFirst()

    suspend fun addSpend(
        amountPaise: Long,
        category: SpendCategory = SpendCategory.OTHER,
        paymentType: PaymentType,
        timestampMillis: Long = System.currentTimeMillis(),
        note: String = "",
        entryCurrency: AppCurrency = AppCurrency.INR,
        localCurrency: AppCurrency = entryCurrency,
        fxRates: FxRatesSnapshot = FxRatesSnapshot()
    ): Long {
        require(amountPaise > 0L) { "Amount must be positive" }
        val localAmountPaise = CurrencyConverter.convertPaise(
            amountPaise = amountPaise,
            from = entryCurrency,
            to = localCurrency,
            snapshot = fxRates
        ) ?: amountPaise
        require(localAmountPaise > 0L) { "Converted amount must be positive" }
        val rateText = CurrencyConverter.formatNumericRate(entryCurrency, localCurrency, fxRates)
        val cleanNote = note.trim().take(60)
        val id = spendDao.insert(
            SpendEntity(
                amountPaise = localAmountPaise,
                category = category,
                paymentType = paymentType,
                timestampMillis = timestampMillis,
                entryType = EntryType.SPEND,
                note = cleanNote,
                localCurrencyCode = localCurrency.code,
                entryAmountPaise = amountPaise,
                entryCurrencyCode = entryCurrency.code,
                exchangeRateText = rateText
            )
        )
        onDataChanged()
        return id
    }

    suspend fun addMoney(
        amountPaise: Long,
        paymentType: PaymentType = PaymentType.UPI,
        timestampMillis: Long = System.currentTimeMillis(),
        entryCurrency: AppCurrency = AppCurrency.INR,
        localCurrency: AppCurrency = entryCurrency,
        fxRates: FxRatesSnapshot = FxRatesSnapshot()
    ): Long {
        require(amountPaise > 0L) { "Amount must be positive" }
        val localAmountPaise = CurrencyConverter.convertPaise(
            amountPaise = amountPaise,
            from = entryCurrency,
            to = localCurrency,
            snapshot = fxRates
        ) ?: amountPaise
        require(localAmountPaise > 0L) { "Converted amount must be positive" }
        val rateText = CurrencyConverter.formatNumericRate(entryCurrency, localCurrency, fxRates)
        val id = spendDao.insert(
            SpendEntity(
                amountPaise = localAmountPaise,
                category = SpendCategory.OTHER,
                paymentType = paymentType,
                timestampMillis = timestampMillis,
                entryType = EntryType.ADD_MONEY,
                note = "",
                localCurrencyCode = localCurrency.code,
                entryAmountPaise = amountPaise,
                entryCurrencyCode = entryCurrency.code,
                exchangeRateText = rateText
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
