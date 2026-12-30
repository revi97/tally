package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.SpendEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

enum class PaceGuardrailStatus {
    NO_CAP,
    ON_TRACK,
    NEAR_LIMIT,
    OVER_CAP
}

data class SmartPaceSummary(
    val dailyPacePaise: Long,
    val projectedMonthEndPaise: Long,
    val monthlyCapPaise: Long,
    val deltaPercentVsCap: Int,
    val zeroSpendStreakDays: Int,
    val status: PaceGuardrailStatus
) {
    val hasCap: Boolean get() = monthlyCapPaise > 0L
    val shouldShow: Boolean get() = dailyPacePaise > 0L || hasCap || zeroSpendStreakDays > 0
}

/**
 * Pure calculator for daily burn rate, month-end projected spend, cap guardrail, and no-spend streaks.
 */
object SmartPaceCalculator {

    fun calculate(
        monthPaise: Long,
        monthlyCapPaise: Long,
        spends: List<SpendEntity>,
        today: LocalDate,
        localCurrency: AppCurrency,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): SmartPaceSummary {
        val elapsedDays = today.dayOfMonth.coerceAtLeast(1)
        val daysInMonth = today.lengthOfMonth().coerceAtLeast(elapsedDays)

        val dailyPacePaise = if (monthPaise > 0L) {
            divideRounded(monthPaise, elapsedDays.toLong())
        } else {
            0L
        }

        val projectedMonthEndPaise = if (monthPaise > 0L) {
            BigDecimal.valueOf(monthPaise)
                .multiply(BigDecimal.valueOf(daysInMonth.toLong()))
                .divide(BigDecimal.valueOf(elapsedDays.toLong()), 0, RoundingMode.HALF_UP)
                .toLong()
        } else {
            0L
        }

        val (status, deltaPercent) = evaluateCapStatus(
            monthPaise = monthPaise,
            projectedPaise = projectedMonthEndPaise,
            capPaise = monthlyCapPaise
        )

        val streakDays = computeZeroSpendStreakDays(
            spends = spends,
            today = today,
            localCurrencyCode = localCurrency.code,
            zoneId = zoneId
        )

        return SmartPaceSummary(
            dailyPacePaise = dailyPacePaise,
            projectedMonthEndPaise = projectedMonthEndPaise,
            monthlyCapPaise = monthlyCapPaise.coerceAtLeast(0L),
            deltaPercentVsCap = deltaPercent,
            zeroSpendStreakDays = streakDays,
            status = status
        )
    }

    fun formatHomeLine(summary: SmartPaceSummary, currency: AppCurrency): String {
        val parts = ArrayList<String>(4)
        if (summary.dailyPacePaise > 0L) {
            parts.add("${CurrencyFormatter.formatPaise(summary.dailyPacePaise, currency)}/day")
            parts.add("Est ${CurrencyFormatter.formatPaise(summary.projectedMonthEndPaise, currency)}")
        }
        if (summary.hasCap) {
            val capText = when (summary.status) {
                PaceGuardrailStatus.ON_TRACK -> {
                    val pct = abs(summary.deltaPercentVsCap)
                    if (pct == 0) "At ${CurrencyFormatter.formatPaise(summary.monthlyCapPaise, currency)} cap"
                    else "$pct% under ${CurrencyFormatter.formatPaise(summary.monthlyCapPaise, currency)} cap"
                }

                PaceGuardrailStatus.NEAR_LIMIT -> {
                    val pct = abs(summary.deltaPercentVsCap).coerceAtLeast(1)
                    "$pct% over cap pace"
                }

                PaceGuardrailStatus.OVER_CAP -> {
                    val over = summary.projectedMonthEndPaise - summary.monthlyCapPaise
                    if (over > 0L) "Over cap pace" else "Over ${CurrencyFormatter.formatPaise(summary.monthlyCapPaise, currency)} cap"
                }

                PaceGuardrailStatus.NO_CAP -> ""
            }
            if (capText.isNotEmpty()) parts.add(capText)
        } else if (summary.dailyPacePaise > 0L) {
            parts[1] = "${parts[1]} this month"
        }

        if (summary.zeroSpendStreakDays > 0) {
            parts.add("${summary.zeroSpendStreakDays}d no-spend")
        }
        return parts.joinToString(" · ")
    }

    fun formatWidgetGuardrail(summary: SmartPaceSummary, currency: AppCurrency): String? {
        if (!summary.hasCap) return null
        return when (summary.status) {
            PaceGuardrailStatus.ON_TRACK -> {
                val pct = abs(summary.deltaPercentVsCap)
                if (pct > 0) "$pct% under cap" else "On cap pace"
            }

            PaceGuardrailStatus.NEAR_LIMIT -> "${abs(summary.deltaPercentVsCap).coerceAtLeast(1)}% over pace"
            PaceGuardrailStatus.OVER_CAP -> {
                val estOver = (summary.projectedMonthEndPaise - summary.monthlyCapPaise).coerceAtLeast(0L)
                if (estOver > 0L) "Est +${CurrencyFormatter.formatPaise(estOver, currency)}"
                else "Over cap"
            }

            PaceGuardrailStatus.NO_CAP -> null
        }
    }

    private fun evaluateCapStatus(
        monthPaise: Long,
        projectedPaise: Long,
        capPaise: Long
    ): Pair<PaceGuardrailStatus, Int> {
        if (capPaise <= 0L) return PaceGuardrailStatus.NO_CAP to 0
        val diff = projectedPaise - capPaise
        val absPct = BigDecimal.valueOf(abs(diff))
            .multiply(BigDecimal.valueOf(100L))
            .divide(BigDecimal.valueOf(capPaise), 0, RoundingMode.HALF_UP)
            .toInt()
        val deltaPct = if (diff < 0L) -absPct else absPct
        val status = when {
            monthPaise > capPaise -> PaceGuardrailStatus.OVER_CAP
            projectedPaise > capPaise -> PaceGuardrailStatus.NEAR_LIMIT
            else -> PaceGuardrailStatus.ON_TRACK
        }
        return status to deltaPct
    }

    private fun computeZeroSpendStreakDays(
        spends: List<SpendEntity>,
        today: LocalDate,
        localCurrencyCode: String,
        zoneId: ZoneId
    ): Int {
        var earliestSpendDate: LocalDate? = null
        val spendDates = HashSet<LocalDate>()
        for (item in spends) {
            if (item.entryType != EntryType.SPEND || item.localCurrencyCode != localCurrencyCode) continue
            val d = DateTimeUtils.localDateOf(item.timestampMillis, zoneId)
            if (d.isAfter(today)) continue
            spendDates.add(d)
            if (earliestSpendDate == null || d.isBefore(earliestSpendDate)) {
                earliestSpendDate = d
            }
        }
        val firstSpendDate = earliestSpendDate ?: return 0
        var streak = 0
        var cursor = today
        while (!cursor.isBefore(firstSpendDate) && cursor !in spendDates && streak < 365) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    private fun divideRounded(numerator: Long, denominator: Long): Long {
        return BigDecimal.valueOf(numerator)
            .divide(BigDecimal.valueOf(denominator), 0, RoundingMode.HALF_UP)
            .toLong()
    }
}
