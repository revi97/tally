package com.rev.onenumber.widget

import android.content.Context
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.rev.onenumber.R
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.SpendTotals
import com.rev.onenumber.util.FxRatesSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SpendWidgetUpdaterTest {

    @Test
    fun widgetRendersTotalsBalanceAndCurrency() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val totals = SpendTotals(
            monthPaise = 712_000L,
            todayPaise = 12_000L,
            addedTotalPaise = 1_000_000L,
            spentTotalPaise = 712_000L
        )

        val views = SpendWidgetUpdater.buildRemoteViews(context, totals, AppCurrency.USD)
        val inflated = views.apply(context, null)
        val monthView = inflated.findViewById<TextView>(R.id.widget_month_amount)
        val todayView = inflated.findViewById<TextView>(R.id.widget_today_amount)

        assertEquals("$ 7,120", monthView.text.toString())
        assertEquals("Today $ 120 · Left $ 2,880", todayView.text.toString())
        assertTrue(inflated.findViewById<TextView>(R.id.widget_add_button).hasOnClickListeners())
    }

    @Test
    fun widgetHidesLeftBalanceWhenNoMoneyAdded() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val totals = SpendTotals(monthPaise = 9_000L, todayPaise = 9_000L)

        val views = SpendWidgetUpdater.buildRemoteViews(context, totals, AppCurrency.INR)
        val inflated = views.apply(context, null)
        val monthView = inflated.findViewById<TextView>(R.id.widget_month_amount)
        val todayView = inflated.findViewById<TextView>(R.id.widget_today_amount)

        assertEquals("₹ 90", monthView.text.toString())
        assertEquals("Today ₹ 90", todayView.text.toString())
    }

    @Test
    fun widgetShowsLocalCurrencyEquivalentInHeaderWhenDifferent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val totals = SpendTotals(monthPaise = 10_000L, todayPaise = 5_000L)
        val rates = FxRatesSnapshot(ratesPerUsd = mapOf("USD" to 1.0, "INR" to 85.0), isLive = true)

        val views = SpendWidgetUpdater.buildRemoteViews(
            context = context,
            totals = totals,
            currency = AppCurrency.USD,
            localCurrency = AppCurrency.INR,
            fxRates = rates
        )
        val inflated = views.apply(context, null)
        val labelView = inflated.findViewById<TextView>(R.id.widget_month_label)
        assertEquals("This month · ≈ ₹ 8,500", labelView.text.toString())
    }
}
