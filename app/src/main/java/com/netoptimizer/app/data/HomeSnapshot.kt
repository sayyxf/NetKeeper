package com.netoptimizer.app.data

import android.content.SharedPreferences
import com.netoptimizer.app.service.NetworkGuardianService

data class HomeSnapshot(
    val status: String,
    val latency: String,
    val total: Int,
    val loss: Int,
    val jitter: Int,
    val score: Int,
    val networkState: String,
    val networkKind: String,
    val primaryStatus: String,
    val sessionLoss: Int,
    val responseBytes: Long,
    val method: String,
    val targetUrl: String,
    val latencySamples: List<Long>,
    val captivePortal: Boolean,
    val sessionStartedAt: Long,
    val nextProbeAt: Long,
    val lastProbeAt: Long,
    val dnsMs: Int,
    val tcpMs: Int,
    val tlsMs: Int,
    val ttfbMs: Int,
    val targetResults: List<TargetResult>,
    val recentSessions: List<SessionSummary>,
    val outageStartedAt: Long = 0L,
    val lastOutageMs: Long = 0L,
    val outageCount: Int = 0,
    val lastFailureReason: String = "",
    val pauseReason: String = "",
    val outageTotalMs: Long = 0L,
)

fun parseLatencySamples(raw: String): List<Long> =
    raw
        .split(',')
        .mapNotNull { it.trim().toLongOrNull() }
        .takeLast(30)

fun readHomeSnapshot(prefs: SharedPreferences): HomeSnapshot =
    HomeSnapshot(
        status = prefs.getString(NetworkGuardianService.KEY_LAST_STATUS, "READY") ?: "READY",
        latency = prefs.getString(NetworkGuardianService.KEY_LAST_LATENCY, "") ?: "",
        total = prefs.getInt(NetworkGuardianService.KEY_TOTAL, 0),
        loss = prefs.getInt(NetworkGuardianService.KEY_LOSS, 0),
        jitter = prefs.getInt(NetworkGuardianService.KEY_JITTER, 0),
        score = prefs.getInt(NetworkGuardianService.KEY_SCORE, 0),
        networkState = prefs.getString(NetworkGuardianService.KEY_NETWORK_STATE, "Waiting") ?: "Waiting",
        networkKind = prefs.getString(NetworkGuardianService.KEY_NETWORK_KIND, "Unknown") ?: "Unknown",
        primaryStatus = prefs.getString(NetworkGuardianService.KEY_PRIMARY_STATUS, "—") ?: "—",
        sessionLoss = prefs.getInt(NetworkGuardianService.KEY_SESSION_LOSS, 0),
        responseBytes = prefs.getLong(NetworkGuardianService.KEY_DATA_USED, 0L),
        method = prefs.getString(NetworkGuardianService.KEY_LAST_METHOD, "HEAD") ?: "HEAD",
        targetUrl =
            prefs.getString(NetworkGuardianService.KEY_TARGET, NetworkGuardianService.DEFAULT_TARGET)
                ?: NetworkGuardianService.DEFAULT_TARGET,
        latencySamples =
            parseLatencySamples(
                prefs.getString(NetworkGuardianService.KEY_LATENCY_SAMPLES, "") ?: "",
            ),
        captivePortal = prefs.getBoolean(NetworkGuardianService.KEY_CAPTIVE_PORTAL, false),
        sessionStartedAt = prefs.getLong(NetworkGuardianService.KEY_SESSION_STARTED_AT, 0L),
        nextProbeAt = prefs.getLong(NetworkGuardianService.KEY_NEXT_PROBE_AT, 0L),
        lastProbeAt = prefs.getLong(NetworkGuardianService.KEY_LAST_PROBE_AT, 0L),
        dnsMs = prefs.getInt(NetworkGuardianService.KEY_DNS_MS, -1),
        tcpMs = prefs.getInt(NetworkGuardianService.KEY_TCP_MS, -1),
        tlsMs = prefs.getInt(NetworkGuardianService.KEY_TLS_MS, -1),
        ttfbMs = prefs.getInt(NetworkGuardianService.KEY_TTFB_MS, -1),
        targetResults = TargetResults.decode(prefs.getString(NetworkGuardianService.KEY_TARGET_RESULTS, "") ?: ""),
        recentSessions =
            SessionHistory
                .decode(
                    prefs.getString(NetworkGuardianService.KEY_SESSION_HISTORY, "") ?: "",
                ).take(5),
        outageStartedAt = prefs.getLong(NetworkGuardianService.KEY_OUTAGE_STARTED_AT, 0L),
        lastOutageMs = prefs.getLong(NetworkGuardianService.KEY_LAST_OUTAGE_MS, 0L),
        outageCount = prefs.getInt(NetworkGuardianService.KEY_OUTAGE_COUNT, 0),
        lastFailureReason = prefs.getString(NetworkGuardianService.KEY_LAST_FAILURE_REASON, "") ?: "",
        pauseReason = prefs.getString(NetworkGuardianService.KEY_PAUSE_REASON, "") ?: "",
        outageTotalMs = prefs.getLong(NetworkGuardianService.KEY_OUTAGE_TOTAL_MS, 0L),
    )
