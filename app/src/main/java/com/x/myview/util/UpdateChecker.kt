package com.x.myview.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** A newer version found on the project's GitHub Releases page. */
data class UpdateInfo(
    val version: String,
    val notes: String,
    val pageUrl: String,
    /** Direct link to the APK when the release has one, otherwise empty. */
    val apkUrl: String,
    val sizeMb: Float,
)

/**
 * Looks at the latest GitHub Release once in a while (at most every 6 hours) and tells the app when its tag is
 * newer than the installed version. This is the only thing in Flow that goes online by itself, and it only
 * asks for public release info; nothing about the person is sent.
 */
object UpdateChecker {
    private const val OWNER_REPO = "iamhk10/Flow"
    private const val PREFS = "myview_update"
    private const val EVERY_MS = 6L * 60 * 60 * 1000

    fun installedVersion(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0"
    } catch (_: Exception) {
        "0"
    }

    /** "v1.9.0" -> [1, 9, 0]. Anything that is not a number is ignored. */
    private fun parts(v: String): List<Int> =
        v.trim().removePrefix("v").removePrefix("V").split(".", "-", "_").mapNotNull { it.filter { c -> c.isDigit() }.toIntOrNull() }

    fun isNewer(remote: String, local: String): Boolean {
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Returns an update to show, or null (no update, already skipped, checked recently, or no internet). */
    suspend fun checkIfDue(ctx: Context, force: Boolean = false): UpdateInfo? = withContext(Dispatchers.IO) {
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong("last", 0L) < EVERY_MS) return@withContext null
        try {
            val conn = URL("https://api.github.com/repos/$OWNER_REPO/releases/latest").openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "Flow-App")
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            prefs.edit().putLong("last", now).apply()
            val o = JSONObject(body)
            val tag = o.optString("tag_name", "")
            if (tag.isBlank() || !isNewer(tag, installedVersion(ctx))) return@withContext null
            if (!force && prefs.getString("skip", "") == tag.removePrefix("v").removePrefix("V")) return@withContext null
            var apk = ""
            var size = 0f
            val assets = o.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apk = a.optString("browser_download_url")
                        size = a.optLong("size", 0L) / 1048576f
                        break
                    }
                }
            }
            UpdateInfo(
                version = tag.removePrefix("v").removePrefix("V"),
                notes = cleanNotes(o.optString("body", "")),
                pageUrl = o.optString("html_url", "https://github.com/$OWNER_REPO/releases/latest"),
                apkUrl = apk,
                sizeMb = size,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun skip(ctx: Context, version: String) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("skip", version).apply()
    }

    /** Release notes are Markdown; turn them into plain lines with bullets for the pop-up. */
    private fun cleanNotes(raw: String): String = raw.lines()
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.startsWith("Full Changelog", ignoreCase = true) && !it.startsWith("**Full Changelog", ignoreCase = true) }
        .map { line ->
            val bullet = line.startsWith("- ") || line.startsWith("* ")
            val text = line.trimStart('#', '-', '*', ' ').replace("**", "").replace("`", "").trim()
            if (bullet) "\u2022 $text" else text
        }
        .take(20)
        .joinToString("\n")
}
