package com.rev.onenumber.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.SpendEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

object CsvShareHelper {
    fun defaultFilename(date: LocalDate = LocalDate.now()): String =
        "one-number-spends-$date.csv"

    suspend fun writeCsvToUri(
        context: Context,
        uri: Uri,
        entries: List<SpendEntity>,
        currency: AppCurrency = AppCurrency.INR
    ): Boolean = withContext(Dispatchers.IO) {
        val csv = CsvExporter.buildCsv(entries, currency = currency)
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csv.toByteArray(Charsets.UTF_8))
            } != null
        }.getOrDefault(false)
    }

    suspend fun buildShareIntent(
        context: Context,
        entries: List<SpendEntity>,
        currency: AppCurrency = AppCurrency.INR
    ): Intent = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, defaultFilename())
        file.writeText(CsvExporter.buildCsv(entries, currency = currency), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, defaultFilename())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Intent.createChooser(sendIntent, "Share CSV")
    }
}
