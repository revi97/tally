package com.rev.onenumber.data

import com.rev.onenumber.util.HttpJsonClient
import org.json.JSONObject

data class AppUpdateRelease(
    val tagName: String,
    val versionName: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long?,
    val releaseNotes: String
)

sealed interface UpdateCheckOutcome {
    data object UpToDate : UpdateCheckOutcome
    data class UpdateAvailable(val release: AppUpdateRelease) : UpdateCheckOutcome
    data object Failed : UpdateCheckOutcome
}

/**
 * Checks public GitHub Releases metadata for newer Tally builds without requesting install permissions.
 */
class AppUpdateService(
    private val httpGet: suspend (String) -> String = { url ->
        HttpJsonClient.getJson(
            urlString = url,
            acceptHeader = "application/vnd.github+json"
        )
    }
) {
    suspend fun fetchLatestRelease(): Result<AppUpdateRelease> {
        return runCatching {
            val raw = httpGet(LATEST_RELEASE_URL)
            parseReleaseJson(raw) ?: error("Invalid GitHub release payload")
        }
    }

    companion object {
        const val RELEASES_PAGE_URL = "https://github.com/revi97/tally/releases"
        private const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/revi97/tally/releases/latest"

        fun parseReleaseJson(raw: String): AppUpdateRelease? {
            return runCatching {
                val root = JSONObject(raw)
                if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
                    return null
                }
                val tagName = root.optString("tag_name").trim()
                if (tagName.isBlank()) return null
                val versionName = normalizeVersion(tagName)
                if (versionName.isBlank()) return null

                val htmlUrl = root.optString("html_url").trim().ifBlank { RELEASES_PAGE_URL }
                val body = root.optString("body").trim()
                val assets = root.optJSONArray("assets")

                var apkUrl: String? = null
                var apkSize: Long? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        val url = asset.optString("browser_download_url").trim()
                        if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                            apkUrl = url
                            apkSize = asset.optLong("size", 0L).takeIf { it > 0L }
                            break
                        }
                    }
                }

                AppUpdateRelease(
                    tagName = tagName,
                    versionName = versionName,
                    htmlUrl = htmlUrl,
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    releaseNotes = body
                )
            }.getOrNull()
        }

        fun normalizeVersion(rawVersion: String): String {
            return rawVersion.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+').trim()
        }

        fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
            return compareVersions(remoteVersion, currentVersion) > 0
        }

        fun compareVersions(remoteVersion: String, currentVersion: String): Int {
            val remoteParts = parseNumericParts(remoteVersion)
            val currentParts = parseNumericParts(currentVersion)
            if (remoteParts.isEmpty() || currentParts.isEmpty()) return 0
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r != c) return r.compareTo(c)
            }
            return 0
        }

        private fun parseNumericParts(raw: String): List<Int> {
            val core = normalizeVersion(raw)
            if (core.isEmpty()) return emptyList()
            return core.split('.').mapNotNull { it.trim().toIntOrNull() }
        }
    }
}
