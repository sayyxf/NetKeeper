package com.netoptimizer.app.util

import java.net.URI

/** Trims and validates an HTTPS URL. Returns null when the URL is not a usable HTTPS address. */
fun normaliseHttpsUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("https://") || trimmed.length <= 8) return null
    return runCatching {
        val uri = URI(trimmed)
        if (uri.scheme == "https" && !uri.host.isNullOrBlank()) trimmed else null
    }.getOrNull()
}
