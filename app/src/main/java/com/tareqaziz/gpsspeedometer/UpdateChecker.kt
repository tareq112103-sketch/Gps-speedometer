package com.tareqaziz.gpsspeedometer

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdate(
    val version: String,
    val downloadUrl: String,
    val notes: String
)

object UpdateChecker {
    private const val RELEASE_API =
        "https://api.github.com/repos/tareq112103-sketch/Gps-speedometer/releases/latest"

    fun check(context: Context): ReleaseUpdate? {
        return try {
            val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "GPS-Speedometer-Android")
            }
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
                val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                val latestTag = json.optString("tag_name").removePrefix("v").removePrefix("V")
                val currentVersion = context.packageManager
                    .getPackageInfo(context.packageName, 0).versionName.orEmpty()
                if (latestTag.isBlank() || compareVersions(latestTag, currentVersion) <= 0) return null

                val assets = json.optJSONArray("assets")
                var apkUrl: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url")
                            break
                        }
                    }
                }
                ReleaseUpdate(
                    version = latestTag,
                    downloadUrl = apkUrl ?: json.optString("html_url"),
                    notes = json.optString("body")
                )
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            // Updates are optional: never prevent the speedometer from opening offline.
            null
        }
    }

    private fun compareVersions(remote: String, local: String): Int {
        val remoteParts = remote.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val localParts = local.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(remoteParts.size, localParts.size)) {
            val difference = (remoteParts.getOrElse(i) { 0 } - localParts.getOrElse(i) { 0 })
            if (difference != 0) return difference.sign()
        }
        return 0
    }

    private fun Int.sign(): Int = when {
        this > 0 -> 1
        this < 0 -> -1
        else -> 0
    }
}
