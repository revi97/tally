package com.rev.onenumber.data

import com.rev.onenumber.util.CurrencyConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class ExchangeRateService(
    private val httpGet: suspend (String) -> String = ::defaultHttpGet
) {
    suspend fun fetchLatestUsdRates(): Result<Map<String, Double>> {
        return runCatching {
            val primaryBody = runCatching { httpGet(PRIMARY_URL) }.getOrNull()
            val primaryParsed = primaryBody?.let(::parseOpenErApiJson)
            if (primaryParsed != null && primaryParsed.isNotEmpty()) {
                return@runCatching CurrencyConverter.BUNDLED_RATES_PER_USD + primaryParsed
            }

            val fallbackBody = httpGet(FALLBACK_URL)
            val fallbackParsed = parseCurrencyApiJson(fallbackBody)
            require(fallbackParsed != null && fallbackParsed.isNotEmpty()) {
                "Empty or invalid exchange rate response"
            }
            CurrencyConverter.BUNDLED_RATES_PER_USD + fallbackParsed
        }
    }

    companion object {
        private const val PRIMARY_URL = "https://open.er-api.com/v6/latest/USD"
        private const val FALLBACK_URL =
            "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json"

        fun parseOpenErApiJson(raw: String): Map<String, Double>? {
            return runCatching {
                val root = JSONObject(raw)
                if (root.optString("result") != "success") return null
                val ratesObj = root.optJSONObject("rates") ?: return null
                extractPositiveRates(ratesObj)
            }.getOrNull()
        }

        fun parseCurrencyApiJson(raw: String): Map<String, Double>? {
            return runCatching {
                val root = JSONObject(raw)
                val ratesObj = root.optJSONObject("usd") ?: return null
                extractPositiveRates(ratesObj)
            }.getOrNull()
        }

        private fun extractPositiveRates(obj: JSONObject): Map<String, Double> {
            val result = LinkedHashMap<String, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val key = rawKey.uppercase(Locale.US)
                if (key.length != 3 || !key.all { it in 'A'..'Z' }) continue
                val value = obj.optDouble(rawKey, Double.NaN)
                if (value.isFinite() && value > 0.0) {
                    result[key] = value
                }
            }
            if (result.isNotEmpty()) {
                result["USD"] = 1.0
            }
            return result
        }

        private suspend fun defaultHttpGet(urlString: String): String = withContext(Dispatchers.IO) {
            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 5_000
                useCaches = false
                setRequestProperty("Accept", "application/json")
            }
            try {
                val status = connection.responseCode
                if (status !in 200..299) {
                    error("HTTP $status from $urlString")
                }
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
    }
}
