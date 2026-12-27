package com.rev.onenumber.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.SpendEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

data class CsvExportResult(
    val uri: Uri,
    val filename: String,
    val displayPath: String,
    val entryCount: Int
)

object CsvShareHelper {
    const val DEFAULT_FOLDER_NAME = "Tally"

    fun defaultFilename(date: LocalDate = LocalDate.now()): String =
        "tally-spends-$date.csv"

    suspend fun exportCsvToDefaultFolder(
        context: Context,
        entries: List<SpendEntity>,
        currency: AppCurrency = AppCurrency.INR,
        date: LocalDate = LocalDate.now()
    ): CsvExportResult? = withContext(Dispatchers.IO) {
        val filename = defaultFilename(date)
        val csvBytes = CsvExporter.buildCsv(entries, currency = currency).toByteArray(Charsets.UTF_8)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeViaMediaStore(
                context = context,
                collection = MediaStore.Files.getContentUri("external"),
                relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$DEFAULT_FOLDER_NAME",
                displayFolder = "Documents/$DEFAULT_FOLDER_NAME",
                filename = filename,
                csvBytes = csvBytes,
                entryCount = entries.size
            ) ?: writeViaMediaStore(
                context = context,
                collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DEFAULT_FOLDER_NAME",
                displayFolder = "Downloads/$DEFAULT_FOLDER_NAME",
                filename = filename,
                csvBytes = csvBytes,
                entryCount = entries.size
            )
        } else {
            writeLegacyTallyFolder(context, filename, csvBytes, entries.size)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeViaMediaStore(
        context: Context,
        collection: Uri,
        relativePath: String,
        displayFolder: String,
        filename: String,
        csvBytes: ByteArray,
        entryCount: Int
    ): CsvExportResult? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
        val wrote = runCatching {
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(csvBytes)
            } != null
        }.getOrDefault(false)

        if (!wrote) {
            runCatching { resolver.delete(uri, null, null) }
            return null
        }

        val doneValues = ContentValues().apply {
            put(MediaStore.MediaColumns.IS_PENDING, 0)
        }
        runCatching { resolver.update(uri, doneValues, null, null) }
        return CsvExportResult(
            uri = uri,
            filename = filename,
            displayPath = "$displayFolder/$filename",
            entryCount = entryCount
        )
    }

    @Suppress("DEPRECATION")
    private fun writeLegacyTallyFolder(
        context: Context,
        filename: String,
        csvBytes: ByteArray,
        entryCount: Int
    ): CsvExportResult? {
        val appDocsBase = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val targetDir = File(appDocsBase, DEFAULT_FOLDER_NAME).apply { mkdirs() }
        val file = uniqueFile(targetDir, filename)
        val wrote = runCatching {
            file.writeBytes(csvBytes)
            true
        }.getOrDefault(false)
        if (!wrote) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return CsvExportResult(
            uri = uri,
            filename = file.name,
            displayPath = "Tally/${file.name}",
            entryCount = entryCount
        )
    }

    private fun uniqueFile(dir: File, filename: String): File {
        val candidate = File(dir, filename)
        if (!candidate.exists()) return candidate
        val base = filename.removeSuffix(".csv")
        var idx = 1
        while (true) {
            val next = File(dir, "$base ($idx).csv")
            if (!next.exists()) return next
            idx++
        }
    }

    suspend fun readTextFromUri(
        context: Context,
        uri: Uri,
        maxBytes: Int = 20 * 1024 * 1024
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(8_192)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) error("CSV file exceeds size limit")
                    out.write(buffer, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }
        }.getOrNull()
    }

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

    fun buildShareIntentForUri(
        uri: Uri,
        filename: String
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, filename)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share CSV")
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
        buildShareIntentForUri(uri, file.name)
    }
}
