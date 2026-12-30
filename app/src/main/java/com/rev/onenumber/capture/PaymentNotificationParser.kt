package com.rev.onenumber.capture

import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.util.Locale

data class ParsedPaymentNotification(
    val amountPaise: Long,
    val currency: AppCurrency,
    val entryType: EntryType,
    val paymentType: PaymentType,
    val merchantNote: String
)

/**
 * Pure on-device parser for UPI, bank SMS, and card payment notifications.
 * Runs locally with zero network calls and filters out OTPs, payment requests, and promos.
 */
object PaymentNotificationParser {
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val NON_ALNUM_SPACE_REGEX = Regex("[^\\p{L}\\p{N} .&'/_@-]")

    private val OTP_OR_SECURITY_REGEX = Regex(
        "\\b(otp|one[ -]?time[ -]?password|verification code|security code|cvv|mpin|upi pin|secret code|login code)\\b",
        RegexOption.IGNORE_CASE
    )
    private val FAILED_OR_REQUEST_REGEX = Regex(
        "\\b(failed|declined|unsuccessful|cancelled|canceled|reversed|expired|insufficient|" +
            "has requested|requested money|requesting money|payment request|collect request|" +
            "wants to collect|approve payment|due on|is due|minimum due|statement is generated|" +
            "bill generated|upcoming auto[- ]?pay|mandate created|will be debited)\\b",
        RegexOption.IGNORE_CASE
    )
    private val PROMO_REGEX = Regex(
        "\\b(cashback up to|win up to|flat \\d+% off|discount code|coupon|voucher|pre-approved|" +
            "apply now|loan offer|reward points|scratch card)\\b",
        RegexOption.IGNORE_CASE
    )
    private val PROMO_ACTION_REQUEST_REGEX = Regex(
        "(?:requested|requesting)\\s+(?:rs\\.?|inr|₹|\\$|usd|eur|€|gbp|£)\\s*\\d",
        RegexOption.IGNORE_CASE
    )

    private val BALANCE_TRAILER_REGEX = Regex(
        "(?:available|avl|avail|clear|clr|updated|current)?\\s*(?:bal(?:ance)?|limit)\\s*(?:is|:|of)?\\s*" +
            "(?:rs\\.?|inr|₹|usd|\\$|eur|€|gbp|£|aed|sgd|s\\$|jpy|¥|aud|a\\$|cad|c\\$)?\\s*[\\d,]+(?:\\.\\d{1,2})?",
        RegexOption.IGNORE_CASE
    )

    private val DEBIT_SIGNAL_REGEX = Regex(
        "\\b(debited|spent|paid|sent|withdrawn|charged|deducted|purchase of|txn of|" +
            "payment of|debited for|debited with|debited by|transferred to)\\b",
        RegexOption.IGNORE_CASE
    )
    private val CREDIT_TO_SELF_REGEX = Regex(
        "\\b(credited to (?:your )?(?:a/c|acct|account|wallet|upi|card)|" +
            "has been credited|is credited|credited with|credited by|received|deposited|" +
            "refund(?:ed)?(?: of)?|cashback credited|added to (?:your )?(?:a/c|account|wallet|balance))\\b",
        RegexOption.IGNORE_CASE
    )

    private val AMOUNT_REGEX = Regex(
        "(?<![A-Za-z0-9])(₹|Rs\\.?|INR|USD|\\$|EUR|€|GBP|£|AED|SGD|S\\$|JPY|¥|AUD|A\\$|CAD|C\\$)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_CURRENCY_AMOUNT_REGEX = Regex(
        "\\b([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(INR|USD|EUR|GBP|AED|SGD|JPY|AUD|CAD)\\b",
        RegexOption.IGNORE_CASE
    )

    private val CREDIT_CARD_REGEX = Regex(
        "\\b(credit card|cc ending|cc xx|visa credit|mastercard credit|rupay credit|amex card)\\b",
        RegexOption.IGNORE_CASE
    )
    private val DEBIT_CARD_REGEX = Regex(
        "\\b(debit card|dc ending|dc xx|atm wdl|atm withdrawal|pos txn|pos purchase|card ending|card xx)\\b",
        RegexOption.IGNORE_CASE
    )
    private val UPI_SIGNAL_REGEX = Regex(
        "\\b(upi|vpa|gpay|google pay|phonepe|paytm|bhim|upi lite|imps)\\b|@[a-z0-9]{2,}",
        RegexOption.IGNORE_CASE
    )
    private val CASH_SIGNAL_REGEX = Regex("\\b(cash withdrawal|cash spent|paid in cash)\\b", RegexOption.IGNORE_CASE)

    private val MERCHANT_PATTERNS = listOf(
        Regex("\\b(?:paid|sent|transferred)\\s+(?:to|for)\\s+([^.,;\\n()\\[\\]]{2,45})", RegexOption.IGNORE_CASE),
        Regex("\\b(?:towards)\\s+([A-Za-z0-9][A-Za-z0-9 &'.\\-/]{1,42})", RegexOption.IGNORE_CASE),
        Regex("\\b(?:at)\\s+([A-Za-z][A-Za-z0-9 &'.\\-/]{1,42})", RegexOption.IGNORE_CASE),
        Regex("\\bmerchant(?: name)?[:\\s]+([^.,;\\n()\\[\\]]{2,42})", RegexOption.IGNORE_CASE),
        Regex("\\bInfo[:\\s]+UPI/[^/\\s]+/([^.,;\\n()\\[\\]]{2,42})", RegexOption.IGNORE_CASE),
        Regex("\\b(?:received|credited)\\s+(?:.*?)\\bfrom\\s+([^.,;\\n()\\[\\]]{2,42})", RegexOption.IGNORE_CASE),
        Regex("\\bto\\s+([A-Za-z][A-Za-z0-9 &'.\\-/]{1,42})", RegexOption.IGNORE_CASE),
        Regex("\\b(?:on)\\s+([A-Za-z][A-Za-z0-9 &'.\\-/]{1,42})", RegexOption.IGNORE_CASE),
        Regex("\\bVPA\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", RegexOption.IGNORE_CASE)
    )

    private val MERCHANT_NOISE_PREFIX = Regex(
        "^(?:your|a/c|acct|account|wallet|bank|card|credit card|debit card|upi|vpa|\\d{1,2}[-/][a-z0-9]+)\\b",
        RegexOption.IGNORE_CASE
    )

    private val MERCHANT_STOPWORDS = Regex(
        "\\b(?:via|using|through|from|on|ref|upi|vpa|a/c|acct|account|avl|bal|balance|date|if not)\\b.*$",
        RegexOption.IGNORE_CASE
    )

    private val GENERIC_TITLES = setOf(
        "google pay", "gpay", "phonepe", "paytm", "bhim", "amazon pay", "cred",
        "messages", "messaging", "sms", "transaction alert", "bank alert",
        "debit alert", "credit alert", "payment alert", "upi alert"
    )

    private val KNOWN_UPI_PACKAGES = setOf(
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "in.amazon.mShop.android.shopping",
        "com.dreamplug.androidapp",
        "money.super.payments",
        "com.naviapp",
        "com.csam.icici.bank.imobile",
        "com.sbi.lotusintouch",
        "com.snapwork.hdfc"
    )

    fun parse(
        packageName: String,
        title: String,
        text: String,
        bigText: String = "",
        defaultCurrency: AppCurrency = AppCurrency.INR
    ): ParsedPaymentNotification? {
        val cleanTitle = title.replace(WHITESPACE_REGEX, " ").trim()
        val bodySource = if (bigText.length > text.length) bigText else text
        val cleanBody = bodySource.replace(WHITESPACE_REGEX, " ").trim()
        val combined = listOf(cleanTitle, cleanBody).filter { it.isNotEmpty() }.joinToString(" · ")
        if (combined.isBlank()) return null

        if (OTP_OR_SECURITY_REGEX.containsMatchIn(combined)) return null
        if (FAILED_OR_REQUEST_REGEX.containsMatchIn(combined)) return null
        if (PROMO_REGEX.containsMatchIn(combined)) return null
        if (PROMO_ACTION_REQUEST_REGEX.containsMatchIn(combined)) return null

        val hasDebit = DEBIT_SIGNAL_REGEX.containsMatchIn(combined)
        val hasCredit = CREDIT_TO_SELF_REGEX.containsMatchIn(combined)
        if (!hasDebit && !hasCredit) return null

        // Debit wins when a bank alert mentions "debited from your A/c ... credited to <merchant>"
        val entryType = when {
            hasDebit && !hasCredit -> EntryType.SPEND
            hasCredit && !hasDebit -> EntryType.ADD_MONEY
            combined.contains("debited", ignoreCase = true) || combined.contains("paid", ignoreCase = true) -> EntryType.SPEND
            else -> EntryType.ADD_MONEY
        }

        val cleanedForAmount = combined.replace(BALANCE_TRAILER_REGEX, " ")
        val extracted = extractAmountAndCurrency(cleanedForAmount, defaultCurrency) ?: return null
        val (amountPaise, currency) = extracted
        if (amountPaise <= 0L) return null

        val paymentType = detectPaymentType(packageName, combined)
        val merchantNote = extractMerchantNote(cleanTitle, cleanBody)

        return ParsedPaymentNotification(
            amountPaise = amountPaise,
            currency = currency,
            entryType = entryType,
            paymentType = paymentType,
            merchantNote = merchantNote
        )
    }

    fun sourceLabelForPackage(packageName: String): String {
        return when (packageName) {
            "com.google.android.apps.nbu.paisa.user" -> "GPay"
            "com.phonepe.app" -> "PhonePe"
            "net.one97.paytm" -> "Paytm"
            "in.org.npci.upiapp" -> "BHIM"
            "in.amazon.mShop.android.shopping" -> "Amazon Pay"
            "com.dreamplug.androidapp" -> "CRED"
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.mms" -> "SMS"
            "com.whatsapp" -> "WhatsApp"
            "com.snapwork.hdfc" -> "HDFC"
            "com.csam.icici.bank.imobile" -> "iMobile"
            "com.axis.mobile" -> "Axis"
            "com.sbi.lotusintouch" -> "SBI"
            else -> packageName.substringAfterLast('.')
                .replace('_', ' ')
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                .ifBlank { "Alert" }
        }
    }

    fun computeFingerprint(
        packageName: String,
        parsed: ParsedPaymentNotification,
        timestampMillis: Long
    ): String {
        val minuteBucket = timestampMillis / 60_000L
        val raw = "$packageName|${parsed.entryType.name}|${parsed.currency.code}|${parsed.amountPaise}|${parsed.merchantNote.lowercase(Locale.US)}|$minuteBucket"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    private fun extractAmountAndCurrency(
        text: String,
        defaultCurrency: AppCurrency
    ): Pair<Long, AppCurrency>? {
        val match = AMOUNT_REGEX.find(text)
        if (match != null) {
            val token = match.groupValues[1]
            val numberText = match.groupValues[2].replace(",", "")
            val paise = parseToPaise(numberText) ?: return null
            val currency = resolveCurrencyToken(token, defaultCurrency)
            return paise to currency
        }
        val trailing = TRAILING_CURRENCY_AMOUNT_REGEX.find(text) ?: return null
        val paise = parseToPaise(trailing.groupValues[1].replace(",", "")) ?: return null
        val currency = resolveCurrencyToken(trailing.groupValues[2], defaultCurrency)
        return paise to currency
    }

    private fun parseToPaise(normalized: String): Long? {
        return runCatching {
            BigDecimal(normalized)
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        }.getOrNull()?.takeIf { it > 0L }
    }

    private fun resolveCurrencyToken(token: String, defaultCurrency: AppCurrency): AppCurrency {
        val upper = token.trim().uppercase(Locale.US)
        return when {
            upper == "₹" || upper.startsWith("RS") || upper == "INR" -> AppCurrency.INR
            upper == "USD" -> AppCurrency.USD
            upper == "EUR" || upper == "€" -> AppCurrency.EUR
            upper == "GBP" || upper == "£" -> AppCurrency.GBP
            upper == "AED" -> AppCurrency.AED
            upper == "SGD" || upper == "S$" -> AppCurrency.SGD
            upper == "JPY" || upper == "¥" -> AppCurrency.JPY
            upper == "AUD" || upper == "A$" -> AppCurrency.AUD
            upper == "CAD" || upper == "C$" -> AppCurrency.CAD
            upper == "$" -> if (defaultCurrency.code in setOf("USD", "CAD", "AUD", "SGD")) defaultCurrency else AppCurrency.USD
            else -> AppCurrency.fromCode(upper)
        }
    }

    private fun detectPaymentType(packageName: String, combined: String): PaymentType {
        return when {
            CREDIT_CARD_REGEX.containsMatchIn(combined) -> PaymentType.CREDIT_CARD
            DEBIT_CARD_REGEX.containsMatchIn(combined) -> PaymentType.DEBIT_CARD
            CASH_SIGNAL_REGEX.containsMatchIn(combined) -> PaymentType.CASH
            UPI_SIGNAL_REGEX.containsMatchIn(combined) || packageName in KNOWN_UPI_PACKAGES -> PaymentType.UPI
            combined.contains("card", ignoreCase = true) -> PaymentType.DEBIT_CARD
            else -> PaymentType.UPI
        }
    }

    private fun extractMerchantNote(title: String, body: String): String {
        for (pattern in MERCHANT_PATTERNS) {
            val found = pattern.find(body)?.groupValues?.getOrNull(1)
                ?: pattern.find(title)?.groupValues?.getOrNull(1)
                ?: continue
            val cleaned = sanitizeMerchant(found)
            if (cleaned.isNotBlank() && !cleaned.all { it.isDigit() } && !MERCHANT_NOISE_PREFIX.containsMatchIn(cleaned)) {
                return cleaned
            }
        }
        val titleClean = sanitizeMerchant(title)
        if (titleClean.isNotBlank() && titleClean.lowercase(Locale.US) !in GENERIC_TITLES && !titleClean.startsWith("₹")) {
            return titleClean
        }
        return ""
    }

    private fun sanitizeMerchant(raw: String): String {
        val stripped = raw
            .replace(MERCHANT_STOPWORDS, "")
            .replace(NON_ALNUM_SPACE_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
            .trim('-', ':', '/', '.')
        return stripped.take(60)
    }
}
