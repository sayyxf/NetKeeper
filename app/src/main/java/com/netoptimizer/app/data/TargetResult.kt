package com.netoptimizer.app.data

data class TargetResult(
    val url: String,
    val ok: Boolean,
    val latencyMs: Long?,
    val method: String,
    val failureReason: String = "",
)

object TargetResults {
    private const val NEWLINE = '\n'

    fun encode(results: List<TargetResult>): String =
        results.joinToString(NEWLINE.toString()) { result ->
            listOf(
                if (result.ok) "1" else "0",
                result.latencyMs?.toString() ?: "-1",
                result.method,
                result.url,
                result.failureReason,
            ).joinToString("|")
        }

    fun decode(raw: String): List<TargetResult> =
        raw.lines().mapNotNull { line ->
            val parts = line.split("|", limit = 5)
            if (parts.size < 4) return@mapNotNull null
            TargetResult(
                url = parts[3],
                ok = parts[0] == "1",
                latencyMs = parts[1].toLongOrNull()?.takeIf { it >= 0 },
                method = parts[2],
                failureReason = parts.getOrNull(4)?.trim().orEmpty(),
            )
        }
}
