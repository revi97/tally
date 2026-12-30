package com.rev.onenumber.capture

import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentNotificationParserTest {

    @Test
    fun parsesGooglePayUpiSpend() {
        val parsed = PaymentNotificationParser.parse(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Blue Tokai Coffee",
            text = "Paid ₹240 to Blue Tokai Coffee using UPI"
        )
        assertNotNull(parsed)
        assertEquals(24_000L, parsed!!.amountPaise)
        assertEquals(AppCurrency.INR, parsed.currency)
        assertEquals(EntryType.SPEND, parsed.entryType)
        assertEquals(PaymentType.UPI, parsed.paymentType)
        assertEquals("Blue Tokai Coffee", parsed.merchantNote)
    }

    @Test
    fun parsesBankSmsAndIgnoresAvailableBalance() {
        val parsed = PaymentNotificationParser.parse(
            packageName = "com.google.android.apps.messaging",
            title = "AD-HDFCBK",
            text = "Rs. 1,250.50 debited from A/c **1234 on 30-Dec-26 to VPA zomato@hdfcbank. Avl Bal Rs. 14,500.00"
        )
        assertNotNull(parsed)
        assertEquals(125_050L, parsed!!.amountPaise)
        assertEquals(AppCurrency.INR, parsed.currency)
        assertEquals(EntryType.SPEND, parsed.entryType)
        assertEquals(PaymentType.UPI, parsed.paymentType)
    }

    @Test
    fun parsesCreditCardAndDebitCardSpendsIncludingUsd() {
        val cc = PaymentNotificationParser.parse(
            packageName = "com.samsung.android.messaging",
            title = "ICICI Bank",
            text = "Spent INR 3,499.00 on ICICI Credit Card XX5678 at Amazon India on 30-Dec-26. Avl limit INR 90,000"
        )
        assertNotNull(cc)
        assertEquals(349_900L, cc!!.amountPaise)
        assertEquals(PaymentType.CREDIT_CARD, cc.paymentType)
        assertEquals("Amazon India", cc.merchantNote)

        val dc = PaymentNotificationParser.parse(
            packageName = "com.samsung.android.messaging",
            title = "Axis Bank",
            text = "Debit Card XX9012 purchase of USD 19.99 at GitHub"
        )
        assertNotNull(dc)
        assertEquals(1_999L, dc!!.amountPaise)
        assertEquals(AppCurrency.USD, dc.currency)
        assertEquals(PaymentType.DEBIT_CARD, dc.paymentType)
        assertEquals("GitHub", dc.merchantNote)
    }

    @Test
    fun parsesCreditRefundAndMoneyReceivedAsAddMoney() {
        val credit = PaymentNotificationParser.parse(
            packageName = "com.phonepe.app",
            title = "PhonePe",
            text = "Received ₹5,000 from Rahul Sharma via UPI"
        )
        assertNotNull(credit)
        assertEquals(500_000L, credit!!.amountPaise)
        assertEquals(EntryType.ADD_MONEY, credit.entryType)
        assertEquals(PaymentType.UPI, credit.paymentType)
        assertEquals("Rahul Sharma", credit.merchantNote)

        val refund = PaymentNotificationParser.parse(
            packageName = "com.google.android.apps.messaging",
            title = "Bank Alert",
            text = "INR 499.00 refunded to your A/c XX4321"
        )
        assertNotNull(refund)
        assertEquals(49_900L, refund!!.amountPaise)
        assertEquals(EntryType.ADD_MONEY, refund.entryType)
    }

    @Test
    fun debitFromAccountCreditedToMerchantStillClassifiesAsSpend() {
        val parsed = PaymentNotificationParser.parse(
            packageName = "com.google.android.apps.messaging",
            title = "SBI Alert",
            text = "Rs 850.00 debited from A/c XX1111 and credited to Swiggy via UPI"
        )
        assertNotNull(parsed)
        assertEquals(85_000L, parsed!!.amountPaise)
        assertEquals(EntryType.SPEND, parsed.entryType)
    }

    @Test
    fun rejectsOtpsPaymentRequestsFailedTxnsPromosAndDueBills() {
        val cases = listOf(
            "Your OTP is 482910 for Rs. 5,000 transaction at Amazon",
            "Swiggy has requested ₹450 on Google Pay",
            "Payment request of Rs. 200 from Rahul",
            "Transaction of Rs. 999.00 failed due to insufficient balance",
            "Payment declined for USD 14.99 at Netflix",
            "Flat 50% off up to ₹200 with voucher code SAVE200",
            "Credit card bill due on 05-Jan-27: Minimum due Rs. 2,100.00",
            "Available balance in A/c **1234 is Rs. 18,450.00"
        )
        for (body in cases) {
            assertNull(
                "Expected parser to reject: $body",
                PaymentNotificationParser.parse(
                    packageName = "com.google.android.apps.messaging",
                    title = "Alert",
                    text = body
                )
            )
        }
    }

    @Test
    fun fingerprintDeduplicatesWithinSameMinuteAndDiffersAcrossMinutes() {
        val parsed = PaymentNotificationParser.parse(
            packageName = "com.phonepe.app",
            title = "PhonePe",
            text = "Paid ₹180 to Metro"
        )!!
        val fp1 = PaymentNotificationParser.computeFingerprint("com.phonepe.app", parsed, 60_000L)
        val fp2 = PaymentNotificationParser.computeFingerprint("com.phonepe.app", parsed, 90_000L)
        val fpNextMinute = PaymentNotificationParser.computeFingerprint("com.phonepe.app", parsed, 120_000L)
        assertEquals(fp1, fp2)
        assertNotEquals(fp1, fpNextMinute)
    }
}
