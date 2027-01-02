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
)

object SessionHistory {
    const val MAX_ENTRIES = 10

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
            ).joinToString("|")
        }

    fun decode(raw: String): List<SessionSummary> =
        raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size != 7) return@mapNotNull null
            val numbers = parts.map { it.trim().toLongOrNull() ?: return@mapNotNull null }
            SessionSummary(
                startedAt = numbers[0],
                durationSeconds = numbers[1],
                totalProbes = numbers[2].toInt(),
                successProbes = numbers[3].toInt(),
                lossPercent = numbers[4].toInt(),
                averageLatencyMs = numbers[5].toInt(),
                score = numbers[6].toInt(),
            )
        }

    /** Prepends [entry], keeping at most [max] newest summaries. */
    fun add(
        existing: String,
        entry: SessionSummary,
        max: Int = MAX_ENTRIES,
    ): String = encode((listOf(entry) + decode(existing)).take(max))

    fun toCsv(entries: List<SessionSummary>): String {
        val header = "started_at_utc,duration_seconds,total_probes,successful_probes,loss_percent,average_latency_ms,score"
        return (
            listOf(header) +
                entries.map { entry ->
                    listOf(
                        Instant.ofEpochMilli(entry.startedAt).toString(),
                        entry.durationSeconds,
                        entry.totalProbes,
                        entry.successProbes,
                        entry.lossPercent,
                        entry.averageLatencyMs,
                        entry.score,
                    ).joinToString(",")
                }
        ).joinToString("\n")
    }
}
