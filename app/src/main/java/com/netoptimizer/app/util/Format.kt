package com.netoptimizer.app.util

import java.net.URI

fun formatBytes(bytes: Long): String =
    when {
        bytes < 1024 -> "$bytes B"
        bytes < 1048576 -> "${bytes / 1024} KB"
        else -> "${bytes / 1048576} MB"
    }

fun formatDuration(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    return when {
        s < 60 -> "${s}s"
        s < 3600 -> "${s / 60}m ${s % 60}s"
        else -> "${s / 3600}h ${(s % 3600) / 60}m"
    }
}

fun hostOf(url: String): String =
    runCatching { URI(url).host }.getOrNull()
        ?: url.substringAfter("//").substringBefore("/")

fun intOrDash(value: Int): String = if (value >= 0) value.toString() else "—"
