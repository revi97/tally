package com.rev.onenumber.data

import java.util.Currency
import java.util.Locale

enum class EntryType {
    SPEND,
    ADD_MONEY
}

enum class SpendCategory(val label: String) {
    FOOD("Food"),
    TRAVEL("Travel"),
    SHOPPING("Shopping"),
    OTHER("Other")
}

enum class PaymentType(val label: String) {
    UPI("UPI"),
    DEBIT_CARD("Debit card"),
    CREDIT_CARD("Credit card"),
    CASH("Cash")
}

data class ReminderTime(
    val hour: Int = DEFAULT_HOUR,
    val minute: Int = DEFAULT_MINUTE
) {
    init {
        require(hour in 0..23) { "Hour must be in 0..23" }
        require(minute in 0..59) { "Minute must be in 0..59" }
    }

    fun formatLabel(): String {
        val period = if (hour < 12) "AM" else "PM"
        val hour12 = when (val h = hour % 12) {
            0 -> 12
            else -> h
        }
        val minText = minute.toString().padStart(2, '0')
        return "$hour12:$minText $period"
    }

    companion object {
        const val DEFAULT_HOUR = 21
        const val DEFAULT_MINUTE = 0
    }
}

data class AppCurrency(
    val code: String,
    val symbol: String,
    val displayName: String,
    val usesIndianGrouping: Boolean = false,
    val fractionDigits: Int = 2
) {
    companion object {
        private val EXCLUDED_ISO_CODES = setOf(
            "BOV", "CHE", "CHW", "CLF", "COU", "MXV", "USN", "USS", "UYI", "UYW",
            "XAG", "XAU", "XBA", "XBB", "XBC", "XBD", "XDR", "XPD", "XPT", "XSU",
            "XTS", "XUA", "XXX", "ZWR", "VEF"
        )

        private val SYMBOL_OVERRIDES = mapOf(
            "INR" to "₹",
            "USD" to "$",
            "EUR" to "€",
            "GBP" to "£",
            "JPY" to "¥",
            "CNY" to "¥",
            "AED" to "AED",
            "SGD" to "S$",
            "AUD" to "A$",
            "CAD" to "C$",
            "CHF" to "CHF",
            "KRW" to "₩",
            "HKD" to "HK$",
            "NZD" to "NZ$",
            "MXN" to "MX$",
            "TWD" to "NT$",
            "THB" to "฿",
            "MYR" to "RM",
            "IDR" to "Rp",
            "PHP" to "₱",
            "VND" to "₫",
            "BRL" to "R$",
            "ZAR" to "R",
            "TRY" to "₺",
            "RUB" to "₽",
            "PLN" to "zł",
            "SEK" to "kr",
            "NOK" to "kr",
            "DKK" to "kr",
            "SAR" to "SAR",
            "QAR" to "QAR",
            "KWD" to "KWD",
            "BHD" to "BHD",
            "OMR" to "OMR",
            "PKR" to "Rs",
            "LKR" to "Rs",
            "NPR" to "Rs",
            "BDT" to "৳",
            "NGN" to "₦",
            "KES" to "KSh",
            "EGP" to "E£",
            "ILS" to "₪",
            "UAH" to "₴",
            "CZK" to "Kč",
            "HUF" to "Ft"
        )

        private val POPULAR_ORDER = listOf(
            "INR", "USD", "EUR", "GBP", "JPY", "AED", "SGD", "AUD", "CAD", "CHF", "CNY", "KRW"
        )

        val INR = AppCurrency("INR", "₹", "Indian Rupee", usesIndianGrouping = true, fractionDigits = 2)
        val USD = AppCurrency("USD", "$", "US Dollar", usesIndianGrouping = false, fractionDigits = 2)
        val EUR = AppCurrency("EUR", "€", "Euro", usesIndianGrouping = false, fractionDigits = 2)
        val GBP = AppCurrency("GBP", "£", "British Pound", usesIndianGrouping = false, fractionDigits = 2)
        val JPY = AppCurrency("JPY", "¥", "Japanese Yen", usesIndianGrouping = false, fractionDigits = 0)
        val AED = AppCurrency("AED", "AED", "UAE Dirham", usesIndianGrouping = false, fractionDigits = 2)
        val SGD = AppCurrency("SGD", "S$", "Singapore Dollar", usesIndianGrouping = false, fractionDigits = 2)
        val AUD = AppCurrency("AUD", "A$", "Australian Dollar", usesIndianGrouping = false, fractionDigits = 2)
        val CAD = AppCurrency("CAD", "C$", "Canadian Dollar", usesIndianGrouping = false, fractionDigits = 2)

        private val PRESET_CURRENCIES = listOf(INR, USD, EUR, GBP, JPY, AED, SGD, AUD, CAD)
            .associateBy { it.code }

        val entries: List<AppCurrency> by lazy { buildCatalog() }

        private val byCode: Map<String, AppCurrency> by lazy {
            entries.associateBy { it.code }
        }

        private fun buildCatalog(): List<AppCurrency> {
            val map = linkedMapOf<String, AppCurrency>()
            map.putAll(PRESET_CURRENCIES)

            val available = runCatching { Currency.getAvailableCurrencies() }
                .getOrDefault(emptySet())
            for (iso in available) {
                val code = iso.currencyCode.uppercase(Locale.US)
                if (code.length != 3 || !code.all { it in 'A'..'Z' }) continue
                if (code in EXCLUDED_ISO_CODES || code in map) continue

                val displayName = runCatching {
                    iso.getDisplayName(Locale.US).takeIf { it.isNotBlank() }
                }.getOrNull() ?: code
                val symbol = SYMBOL_OVERRIDES[code]
                    ?: runCatching { iso.getSymbol(Locale.US) }.getOrNull()
                        ?.takeIf { it.isNotBlank() && it != code }
                    ?: code
                val fractionDigits = iso.defaultFractionDigits.let {
                    if (it < 0) 2 else it.coerceAtMost(3)
                }
                map[code] = AppCurrency(
                    code = code,
                    symbol = symbol,
                    displayName = displayName,
                    usesIndianGrouping = code == "INR",
                    fractionDigits = fractionDigits
                )
            }

            return map.values.sortedBy { it.displayName.lowercase(Locale.US) }
        }

        fun fromCode(code: String?): AppCurrency {
            val normalized = code?.trim()?.uppercase(Locale.US).orEmpty()
            if (normalized.isEmpty()) return INR
            return byCode[normalized] ?: PRESET_CURRENCIES[normalized] ?: INR
        }

        fun detectDeviceLocalCurrency(locale: Locale = Locale.getDefault()): AppCurrency {
            val iso = runCatching { Currency.getInstance(locale)?.currencyCode }.getOrNull()
            return if (iso != null) fromCode(iso) else INR
        }

        fun search(
            query: String,
            priorityCodes: List<String> = emptyList()
        ): List<AppCurrency> {
            val trimmed = query.trim().lowercase(Locale.US)
            val prioritySet = (priorityCodes + POPULAR_ORDER).distinct()
            val priorityRank = prioritySet.withIndex().associate { it.value to it.index }

            val filtered = if (trimmed.isEmpty()) {
                entries
            } else {
                entries.filter { currency ->
                    currency.code.lowercase(Locale.US).contains(trimmed) ||
                        currency.displayName.lowercase(Locale.US).contains(trimmed) ||
                        currency.symbol.lowercase(Locale.US).contains(trimmed)
                }
            }

            return filtered.sortedWith(
                compareBy<AppCurrency>(
                    { item ->
                        if (trimmed.isEmpty()) {
                            priorityRank[item.code] ?: Int.MAX_VALUE
                        } else {
                            when {
                                item.code.lowercase(Locale.US) == trimmed -> 0
                                item.code.lowercase(Locale.US).startsWith(trimmed) -> 1
                                item.displayName.lowercase(Locale.US).startsWith(trimmed) -> 2
                                else -> 3
                            }
                        }
                    },
                    { it.displayName.lowercase(Locale.US) }
                )
            )
        }
    }
}

data class SpendTotals(
    val monthPaise: Long = 0L,
    val todayPaise: Long = 0L,
    val addedTotalPaise: Long = 0L,
    val spentTotalPaise: Long = 0L
) {
    val balancePaise: Long get() = addedTotalPaise - spentTotalPaise
    val hasAddedMoney: Boolean get() = addedTotalPaise > 0L
}
