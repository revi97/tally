package com.rev.onenumber.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.rev.onenumber.MainActivity
import com.rev.onenumber.R
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.SettingsRepository
import com.rev.onenumber.data.SpendDatabase
import com.rev.onenumber.data.SpendRepository
import com.rev.onenumber.data.SpendTotals
import com.rev.onenumber.util.CurrencyFormatter
import com.rev.onenumber.util.PaceGuardrailStatus
import com.rev.onenumber.util.SmartPaceCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

object SpendWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var pendingRefreshJob: Job? = null

    fun refreshAllAsync(context: Context) {
        val appContext = context.applicationContext
        pendingRefreshJob?.cancel()
        pendingRefreshJob = scope.launch {
            // Coalesce burst edits/deletes into a single widget redraw.
            delay(120L)
            refreshAll(appContext)
        }
    }

    suspend fun refreshAll(context: Context, specificIds: IntArray? = null) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = specificIds ?: manager.getAppWidgetIds(
            ComponentName(context, SpendWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return

        val db = SpendDatabase.getInstance(context)
        val settingsRepo = SettingsRepository(db.settingsDao())
        val localCurrency = settingsRepo.localCurrency.first()
        val monthlyCapPaise = settingsRepo.monthlyCapPaise.first()
        val totals = SpendRepository(db.spendDao()).getTotalsOnce(localCurrency = localCurrency)
        val views = buildRemoteViews(context, totals, localCurrency, monthlyCapPaise = monthlyCapPaise)
        manager.updateAppWidget(ids, views)
    }

    internal fun buildRemoteViews(
        context: Context,
        totals: SpendTotals,
        currency: AppCurrency,
        monthlyCapPaise: Long = 0L,
        today: LocalDate = LocalDate.now()
    ): RemoteViews {
        val homeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val homePendingIntent = PendingIntent.getActivity(
            context,
            2001,
            homeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val addIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_SCREEN, MainActivity.START_ADD_SPEND)
        }
        val addPendingIntent = PendingIntent.getActivity(
            context,
            2002,
            addIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val debitColor = ContextCompat.getColor(context, R.color.widget_debit)
        val creditColor = ContextCompat.getColor(context, R.color.widget_credit)
        val primaryColor = ContextCompat.getColor(context, R.color.widget_text_primary)
        val secondaryColor = ContextCompat.getColor(context, R.color.widget_text_secondary)

        val bottomSpannable = SpannableStringBuilder().apply {
            val todayText = "Today ${CurrencyFormatter.formatPaise(totals.todayPaise, currency)}"
            val todayStart = length
            append(todayText)
            setSpan(
                ForegroundColorSpan(if (totals.todayPaise > 0L) debitColor else secondaryColor),
                todayStart,
                length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            if (totals.hasAddedMoney) {
                append(" · ")
                val leftText = "Left ${CurrencyFormatter.formatPaise(totals.balancePaise, currency)}"
                val leftStart = length
                append(leftText)
                setSpan(
                    ForegroundColorSpan(if (totals.balancePaise >= 0L) creditColor else debitColor),
                    leftStart,
                    length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            } else if (monthlyCapPaise > 0L) {
                val pace = SmartPaceCalculator.calculate(
                    monthPaise = totals.monthPaise,
                    monthlyCapPaise = monthlyCapPaise,
                    spends = emptyList(),
                    today = today,
                    localCurrency = currency
                )
                val guardrailLabel = SmartPaceCalculator.formatWidgetGuardrail(pace, currency)
                if (guardrailLabel != null) {
                    append(" · ")
                    val capStart = length
                    append(guardrailLabel)
                    val capColor = when (pace.status) {
                        PaceGuardrailStatus.ON_TRACK -> creditColor
                        PaceGuardrailStatus.OVER_CAP -> debitColor
                        PaceGuardrailStatus.NEAR_LIMIT, PaceGuardrailStatus.NO_CAP -> secondaryColor
                    }
                    setSpan(
                        ForegroundColorSpan(capColor),
                        capStart,
                        length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
        }

        return RemoteViews(context.packageName, R.layout.widget_spend).apply {
            setTextViewText(R.id.widget_month_label, context.getString(R.string.widget_month_label))
            setTextViewText(R.id.widget_month_amount, CurrencyFormatter.formatPaise(totals.monthPaise, currency))
            setTextColor(R.id.widget_month_amount, if (totals.monthPaise > 0L) debitColor else primaryColor)
            setTextViewText(R.id.widget_today_amount, bottomSpannable)
            setOnClickPendingIntent(R.id.widget_root, homePendingIntent)
            setOnClickPendingIntent(R.id.widget_add_button, addPendingIntent)
        }
    }
}
