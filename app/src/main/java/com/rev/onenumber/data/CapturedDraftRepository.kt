package com.rev.onenumber.data

import com.rev.onenumber.capture.ParsedPaymentNotification
import com.rev.onenumber.util.FxRatesSnapshot
import kotlinx.coroutines.flow.Flow

/**
 * Coordinates staging, deduplicating, confirming, and dismissing notification-captured drafts.
 */
class CapturedDraftRepository(
    private val draftDao: CapturedDraftDao
) {
    fun observePendingDrafts(): Flow<List<CapturedDraftEntity>> = draftDao.observePendingNewestFirst()

    suspend fun getPendingDraftsOnce(): List<CapturedDraftEntity> = draftDao.getPendingNewestFirst()

    suspend fun saveParsedDraft(
        parsed: ParsedPaymentNotification,
        sourceLabel: String,
        fingerprint: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): Long {
        if (parsed.amountPaise <= 0L) return -1L
        // Keep the pending queue tidy by expiring unreviewed drafts older than 30 days
        draftDao.deleteOlderThan(timestampMillis - DRAFT_RETENTION_MILLIS)
        return draftDao.insertIfUnique(
            CapturedDraftEntity(
                amountPaise = parsed.amountPaise,
                currencyCode = parsed.currency.code,
                entryType = parsed.entryType,
                paymentType = parsed.paymentType,
                merchantNote = parsed.merchantNote.take(60),
                sourceLabel = sourceLabel.take(32),
                fingerprint = fingerprint,
                timestampMillis = timestampMillis
            )
        )
    }

    suspend fun confirmDraft(
        draft: CapturedDraftEntity,
        spendRepository: SpendRepository,
        localCurrency: AppCurrency,
        fxRates: FxRatesSnapshot
    ): Long {
        val entryCurrency = draft.effectiveCurrency
        val savedId = when (draft.entryType) {
            EntryType.SPEND -> spendRepository.addSpend(
                amountPaise = draft.amountPaise,
                paymentType = draft.paymentType,
                timestampMillis = draft.timestampMillis,
                note = draft.merchantNote,
                entryCurrency = entryCurrency,
                localCurrency = localCurrency,
                fxRates = fxRates
            )

            EntryType.ADD_MONEY -> spendRepository.addMoney(
                amountPaise = draft.amountPaise,
                paymentType = draft.paymentType,
                timestampMillis = draft.timestampMillis,
                entryCurrency = entryCurrency,
                localCurrency = localCurrency,
                fxRates = fxRates
            )
        }
        draftDao.deleteById(draft.id)
        return savedId
    }

    suspend fun dismissDraft(id: Long) {
        draftDao.deleteById(id)
    }

    suspend fun dismissAll() {
        draftDao.deleteAll()
    }

    private companion object {
        const val DRAFT_RETENTION_MILLIS = 30L * 24L * 60L * 60L * 1000L
    }
}
