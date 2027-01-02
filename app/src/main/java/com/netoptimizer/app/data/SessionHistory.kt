package com.netoptimizer.app.data

import java.time.Instant

data class SessionSummary(
    val startedAt: Long,
    val durationSeconds: Long,
    val totalProbes: Int,
    val successProbes: Int,
    val lossPercent: Int,
    val averageLatencyMs: Int,
    val score: Int,
    val outageCount: Int = 0,
    val outageDurationSeconds: Long = 0L,
    val networkKind: String = "",
    val interrupted: Boolean = false,
)

object SessionHistory {
    const val MAX_ENTRIES = 50

    /** Known network-kind codes stored in summaries. Empty on legacy summaries. */
    val NETWORK_KINDS = setOf("wifi", "mobile", "ethernet", "vpn", "other", "unknown")

    private val CSV_HEADER =
        listOf(
            "started_at_utc",
            "duration_seconds",
            "total_probes",
            "successful_probes",
            "loss_percent",
            "average_latency_ms",
            "score",
            "outage_count",
            "outage_seconds",
            "network_kind",
            "interrupted",
        ).joinToString(",")

    fun encode(entries: List<SessionSummary>): String =
        entries.joinToString("\n") { entry ->
            listOf(
                entry.startedAt,
                entry.durationSeconds,
                entry.totalProbes,
                entry.successProbes,
                entry.lossPercent,
                entry.averageLatencyMs,
                entry.score,
                entry.outageCount,
                entry.outageDurationSeconds,
                entry.networkKind.replace("|", "").replace("\n", ""),
                if (entry.interrupted) 1 else 0,
            ).joinToString("|")
        }

    /** Decodes current 11-field lines and legacy 7-field lines. */
    fun decode(raw: String): List<SessionSummary> =
        raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 7) return@mapNotNull null
            val numbers = parts.take(7).map { it.trim().toLongOrNull() ?: return@mapNotNull null }
            val outageCount = parts.getOrNull(7)?.trim()?.toIntOrNull() ?: 0
            val outageSeconds = parts.getOrNull(8)?.trim()?.toLongOrNull() ?: 0L
            val rawKind =
                parts
                    .getOrNull(9)
                    ?.trim()
                    ?.lowercase()
                    .orEmpty()
            SessionSummary(
                startedAt = numbers[0],
                durationSeconds = numbers[1],
                totalProbes = numbers[2].toInt(),
                successProbes = numbers[3].toInt(),
                lossPercent = numbers[4].toInt(),
                averageLatencyMs = numbers[5].toInt(),
                score = numbers[6].toInt(),
                outageCount = outageCount.coerceAtLeast(0),
                outageDurationSeconds = outageSeconds.coerceAtLeast(0L),
                networkKind = if (rawKind in NETWORK_KINDS) rawKind else "",
                interrupted = parts.getOrNull(10)?.trim() == "1",
            )
        }

    /** Prepends [entry], keeping at most [max] newest summaries. */
    fun add(
        existing: String,
        entry: SessionSummary,
        max: Int = MAX_ENTRIES,
    ): String = encode((listOf(entry) + decode(existing)).take(max))

    /**
     * Adds [entry] while replacing an earlier interrupted snapshot of the same session
     * (matching [SessionSummary.startedAt]), so a resumed session never appears twice.
     */
    fun addReplacingInterrupted(
        existing: String,
        entry: SessionSummary,
        max: Int = MAX_ENTRIES,
    ): String {
        val kept = decode(existing).filterNot { it.interrupted && it.startedAt == entry.startedAt }
        return encode((listOf(entry) + kept).take(max))
    }

    private fun csvRow(entry: SessionSummary): String =
        listOf(
            Instant.ofEpochMilli(entry.startedAt).toString(),
            entry.durationSeconds,
            entry.totalProbes,
            entry.successProbes,
            entry.lossPercent,
            entry.averageLatencyMs,
            entry.score,
            entry.outageCount,
            entry.outageDurationSeconds,
            entry.networkKind,
            if (entry.interrupted) 1 else 0,
        ).joinToString(",")

    fun toCsv(entries: List<SessionSummary>): String = (listOf(CSV_HEADER) + entries.map(::csvRow)).joinToString("\n")

    fun toJson(entries: List<SessionSummary>): String =
        entries.joinToString(
            separator = ",\n",
            prefix = "[\n",
            postfix = "\n]\n",
        ) { entry ->
            buildString {
                append("  {")
                append("\"started_at_utc\":\"").append(Instant.ofEpochMilli(entry.startedAt)).append("\",")
                append("\"duration_seconds\":").append(entry.durationSeconds).append(",")
                append("\"total_probes\":").append(entry.totalProbes).append(",")
                append("\"successful_probes\":").append(entry.successProbes).append(",")
                append("\"loss_percent\":").append(entry.lossPercent).append(",")
                append("\"average_latency_ms\":").append(entry.averageLatencyMs).append(",")
                append("\"score\":").append(entry.score).append(",")
                append("\"outage_count\":").append(entry.outageCount).append(",")
                append("\"outage_seconds\":").append(entry.outageDurationSeconds).append(",")
                append("\"network_kind\":\"").append(escapeJson(entry.networkKind)).append("\",")
                append("\"interrupted\":").append(entry.interrupted)
                append("}")
            }
        }

    private fun escapeJson(value: String): String =
        buildString {
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (char.code < 0x20) append("\\u%04x".format(char.code)) else append(char)
                }
            }
        }
}
