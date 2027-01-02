package com.netoptimizer.app.data

enum class LogCategory {
    ALL,
    PROBES,
    NETWORK,
    EVENTS,
}

data class LogEntry(
    val timestamp: String,
    val type: String,
    val message: String,
    val raw: String,
) {
    val category: LogCategory
        get() =
            when (type) {
                "NETWORK" -> LogCategory.NETWORK
                "RECOVERY", "STATS", "PORTAL", "OUTAGE", "RECOVERED", "RESUME", "GUARD", "ADBLOCK", "UPDATE" ->
                    LogCategory.EVENTS
                else -> LogCategory.PROBES
            }
}

object LogParser {
    private val lineRegex = Regex("""^(\d{2}-\d{2} \d{2}:\d{2}:\d{2})\s+\[([A-Z_]+)]\s+(.*)$""")

    fun parse(line: String): LogEntry {
        val trimmed = line.trim()
        val match = lineRegex.matchEntire(trimmed)
        return if (match != null) {
            LogEntry(
                timestamp = match.groupValues[1],
                type = match.groupValues[2],
                message = match.groupValues[3],
                raw = line,
            )
        } else {
            LogEntry(timestamp = "", type = "INFO", message = trimmed, raw = line)
        }
    }

    /** Filters newest-first log lines by category and a case-insensitive text query. */
    fun filter(
        logs: String,
        query: String,
        category: LogCategory,
    ): List<LogEntry> {
        val needle = query.trim().lowercase()
        return logs
            .lines()
            .filter { it.isNotBlank() }
            .map(::parse)
            .filter { entry ->
                val categoryOk = category == LogCategory.ALL || entry.category == category
                val queryOk = needle.isEmpty() || entry.raw.lowercase().contains(needle)
                categoryOk && queryOk
            }
    }
}
