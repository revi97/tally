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
import com.rev.onenumber.util.CurrencyConverter
import com.rev.onenumber.util.CurrencyFormatter
import com.rev.onenumber.util.FxRatesSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object SpendWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAllAsync(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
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
        val totals = SpendRepository(db.spendDao()).getTotalsOnce()
        val currency = settingsRepo.currency.first()
        val localCurrency = settingsRepo.localCurrency.first()
        val fxRates = settingsRepo.fxRates.first()
        val views = buildRemoteViews(context, totals, currency, localCurrency, fxRates)
        manager.updateAppWidget(ids, views)
    }

    internal fun buildRemoteViews(
        context: Context,
        totals: SpendTotals,
        currency: AppCurrency,
        localCurrency: AppCurrency = currency,
        fxRates: FxRatesSnapshot = FxRatesSnapshot()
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

        val monthLocalEq = CurrencyConverter.formatLocalEquivalent(
            amountPaise = totals.monthPaise,
            activeCurrency = currency,
            localCurrency = localCurrency,
            snapshot = fxRates
        )
        val headerLabel = if (monthLocalEq != null) {
            "This month · $monthLocalEq"
        } else {
            context.getString(R.string.widget_month_label)
        }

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
            }
        }

        return RemoteViews(context.packageName, R.layout.widget_spend).apply {
            setTextViewText(R.id.widget_month_label, headerLabel)
            setTextViewText(R.id.widget_month_amount, CurrencyFormatter.formatPaise(totals.monthPaise, currency))
            setTextColor(R.id.widget_month_amount, if (totals.monthPaise > 0L) debitColor else primaryColor)
            setTextViewText(R.id.widget_today_amount, bottomSpannable)
            setOnClickPendingIntent(R.id.widget_root, homePendingIntent)
            setOnClickPendingIntent(R.id.widget_add_button, addPendingIntent)
        }
    }
}
