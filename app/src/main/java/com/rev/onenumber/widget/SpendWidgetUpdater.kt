package com.rev.onenumber.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.rev.onenumber.MainActivity
import com.rev.onenumber.R
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.SettingsRepository
import com.rev.onenumber.data.SpendDatabase
import com.rev.onenumber.data.SpendRepository
import com.rev.onenumber.data.SpendTotals
import com.rev.onenumber.util.CurrencyFormatter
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
        val totals = SpendRepository(db.spendDao()).getTotalsOnce()
        val currency = SettingsRepository(db.settingsDao()).currency.first()
        val views = buildRemoteViews(context, totals, currency)
        manager.updateAppWidget(ids, views)
    }

    private fun buildRemoteViews(
        context: Context,
        totals: SpendTotals,
        currency: AppCurrency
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

        val bottomText = if (totals.hasAddedMoney) {
            "Today ${CurrencyFormatter.formatPaise(totals.todayPaise, currency)} · Left ${CurrencyFormatter.formatPaise(totals.balancePaise, currency)}"
        } else {
            "Today ${CurrencyFormatter.formatPaise(totals.todayPaise, currency)}"
        }

        return RemoteViews(context.packageName, R.layout.widget_spend).apply {
            setTextViewText(R.id.widget_month_amount, CurrencyFormatter.formatPaise(totals.monthPaise, currency))
            setTextViewText(R.id.widget_today_amount, bottomText)
            setOnClickPendingIntent(R.id.widget_root, homePendingIntent)
            setOnClickPendingIntent(R.id.widget_add_button, addPendingIntent)
        }
    }
}
