package com.netoptimizer.app.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tag: String,
    val htmlUrl: String,
    val notes: String,
    val publishedAt: String,
)

/** Checks the public GitHub releases API for a newer NetKeeper version. */
object UpdateChecker {
    const val LATEST_RELEASE_URL = "https://api.github.com/repos/sayyxf/NetKeeper/releases/latest"

    /**
     * Compares dotted versions, ignoring a leading "v" and any pre-release suffix
     * (for example "2.4.0-premium"). Returns a negative number when [a] is older than [b].
     */
    fun compareVersions(
        a: String,
        b: String,
    ): Int {
        val left = parse(a) ?: return 0
        val right = parse(b) ?: return 0
        for (index in 0 until maxOf(left.size, right.size)) {
            val l = left.getOrElse(index) { 0 }
            val r = right.getOrElse(index) { 0 }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }

    private fun parse(version: String): List<Int>? {
        val core =
            version
                .trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
        if (core.isEmpty()) return null
        val parts = core.split('.')
        val numbers = parts.map { it.toIntOrNull() ?: return null }
        return numbers
    }

    fun isNewer(
        latest: String,
        current: String,
    ): Boolean = compareVersions(latest, current) > 0

    /** Performs the network request. Call from a background thread. */
    @Throws(Exception::class)
    fun fetchLatest(): ReleaseInfo {
        val client =
            OkHttpClient
                .Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.SECONDS)
                .build()
        val request =
            Request
                .Builder()
                .url(LATEST_RELEASE_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "NetKeeper-Android")
                .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("GitHub API HTTP ${response.code}")
            val body = response.body?.string() ?: error("Empty response")
            val json = JSONObject(body)
            val tag = json.optString("tag_name").ifBlank { "v0.0.0" }
            val url = json.optString("html_url").ifBlank { "https://github.com/sayyxf/NetKeeper/releases/latest" }
            val notes = json.optString("body").take(1200)
            val published = json.optString("published_at")
            return ReleaseInfo(tag = tag, htmlUrl = url, notes = notes, publishedAt = published)
        }
    }
}
