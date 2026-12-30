package com.rev.onenumber.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object HttpJsonClient {
    suspend fun getJson(
        urlString: String,
        connectTimeoutMs: Int = 5_000,
        readTimeoutMs: Int = 5_000,
        acceptHeader: String = "application/json"
    ): String = withContext(Dispatchers.IO) {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            useCaches = false
            setRequestProperty("Accept", acceptHeader)
            setRequestProperty("User-Agent", "Tally-Android")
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
