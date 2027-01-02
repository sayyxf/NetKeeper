package com.netoptimizer.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.netoptimizer.app.MainActivity
import com.netoptimizer.app.R
import com.netoptimizer.app.data.SessionHistory
import com.netoptimizer.app.data.SessionSummary
import com.netoptimizer.app.data.TargetResult
import com.netoptimizer.app.data.TargetResults
import com.netoptimizer.app.util.formatDuration
import com.netoptimizer.app.util.normaliseHttpsUrl
import com.netoptimizer.app.widget.NetKeeperWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.collections.ArrayDeque

class NetworkGuardianService : LifecycleService() {
    private var running = false
    private var job: Job? = null
    private var total = 0
    private var success = 0
    private var consecutiveFailures = 0
    private var lastLatency = -1L
    private var lastScore = 0
    private var bytesUsed = 0L
    private var sessionStartAt = 0L
    private var sumLatency = 0L
    private var latencySampleCount = 0L
    private var lastAlertAt = 0L
    private var alertedForEpisode = false
    private var lastAlertState = ""
    private var outageStartedAt = 0L
    private var lastOutageMs = 0L
    private var outageCount = 0
    private var lastHeartbeatWriteAt = 0L
    private var wakeLock: PowerManager.WakeLock? = null
    private val latencyHistory = ArrayDeque<Long>()
    private val latencyByTarget = mutableMapOf<String, ArrayDeque<Long>>()
    private val rollingResults = ArrayDeque<Boolean>()
    private val probeEngine = ProbeEngine()
    private val probeNowRequested = AtomicBoolean(false)

    @Volatile
    private var networkState = "Connected"

    @Volatile
    private var networkKind = "Unknown"

    @Volatile
    private var activeNetwork: Network? = null

    private var callbackRegistered = false

    private val callback =
        object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                activeNetwork = network
                updateNetwork(network, "Available")
                persistNetworkState()
                if (!running) return
                appendEvent("NETWORK", "$networkKind available")
                publish(getString(R.string.notification_network_available, networkKind))
                // Wake the probe loop early instead of waiting for the next scheduled delay.
                probeNowRequested.set(true)
            }

            override fun onLost(network: Network) {
                // Ignore a stale onLost for a network that was already replaced by a new default
                // (for example Wi-Fi -> mobile handover).
                val current = activeNetwork
                if (current != null && network != current) return
                if (current == null && networkState == "Lost") return
                activeNetwork = null
                networkState = "Lost"
                networkKind = "Unknown"
                persistNetworkState()
                if (!running) return
                appendEvent("NETWORK", "Network lost — outage guard active")
                publish(getString(R.string.notification_network_lost))
                probeNowRequested.set(true)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                caps: NetworkCapabilities,
            ) {
                if (activeNetwork != null && network != activeNetwork) return
                activeNetwork = network
                networkState =
                    if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                        "Validated"
                    } else {
                        "Connected"
                    }
                networkKind = transportName(caps)
                persistNetworkState()
            }
        }

    override fun onCreate() {
        super.onCreate()
        createChannels()
        registerNetworkCallback()
        refreshNetworkState()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_FORCE_RECONNECT -> restartMonitoring()
            ACTION_STOP_KEEP_ALIVE -> stopMonitoring()
            ACTION_RESET_STATS -> resetStats()
            ACTION_BOOT_SYNC, ACTION_START_KEEP_ALIVE -> startMonitoring()
            // START_STICKY redelivers a null intent after a process restart: keep the session.
            null -> {
                if (!prefs().getBoolean(KEY_ENABLED, false)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startMonitoring(resume = true)
            }
        }
        return START_STICKY
    }

    private fun prefs(): SharedPreferences = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun resetInMemoryCounters() {
        total = 0
        success = 0
        consecutiveFailures = 0
        lastLatency = -1L
        lastScore = 0
        bytesUsed = 0L
        sumLatency = 0L
        latencySampleCount = 0L
        lastAlertAt = 0L
        alertedForEpisode = false
        lastAlertState = ""
        outageStartedAt = 0L
        lastOutageMs = 0L
        outageCount = 0
        latencyHistory.clear()
        latencyByTarget.clear()
        rollingResults.clear()
    }

    private fun restoreSession(prefs: SharedPreferences) {
        total = prefs.getInt(KEY_TOTAL, 0)
        success = prefs.getInt(KEY_SUCCESS, 0)
        consecutiveFailures = prefs.getInt(KEY_CONSECUTIVE_FAILURES, 0)
        lastLatency = prefs.getString(KEY_LAST_LATENCY, "")?.toLongOrNull() ?: -1L
        lastScore = prefs.getInt(KEY_SCORE, 0)
        bytesUsed = prefs.getLong(KEY_DATA_USED, 0L)
        sumLatency = prefs.getLong(KEY_LATENCY_SUM, 0L)
        latencySampleCount = prefs.getLong(KEY_LATENCY_COUNT, 0L)
        outageStartedAt = prefs.getLong(KEY_OUTAGE_STARTED_AT, 0L)
        lastOutageMs = prefs.getLong(KEY_LAST_OUTAGE_MS, 0L)
        outageCount = prefs.getInt(KEY_OUTAGE_COUNT, 0)
        latencyHistory.clear()
        parseLatencyHistory(prefs.getString(KEY_LATENCY_SAMPLES, "") ?: "").forEach { latencyHistory.addLast(it) }
        latencyByTarget.clear()
        rollingResults.clear()
        (prefs.getString(KEY_ROLLING_RESULTS, "") ?: "").forEach { value ->
            if (value == '1' || value == '0') rollingResults.addLast(value == '1')
        }
        val restoredStatus = prefs.getString(KEY_LAST_STATUS, "") ?: ""
        alertedForEpisode =
            restoredStatus in
            setOf(PingerMath.STATUS_UNSTABLE, PingerMath.STATUS_RECOVERING, PingerMath.STATUS_OUTAGE)
        lastAlertState = if (alertedForEpisode) restoredStatus else ""
    }

    private fun parseLatencyHistory(raw: String): List<Long> =
        raw
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .takeLast(PingerMath.JITTER_WINDOW)

    private fun startMonitoring(resume: Boolean = false) {
        if (running) return
        val prefs = prefs()
        val now = System.currentTimeMillis()
        val canResume =
            PingerMath.canResumeSession(
                resumeRequested = resume,
                enabled = prefs.getBoolean(KEY_ENABLED, false),
                sessionStartedAt = prefs.getLong(KEY_SESSION_STARTED_AT, 0L),
                totalProbes = prefs.getInt(KEY_TOTAL, 0),
            )
        if (canResume) {
            restoreSession(prefs)
            sessionStartAt = prefs.getLong(KEY_SESSION_STARTED_AT, now)
            prefs
                .edit()
                .putBoolean(KEY_ENABLED, true)
                .putLong(KEY_HEARTBEAT, now)
                .putLong(KEY_NEXT_PROBE_AT, 0L)
                .apply()
        } else {
            resetInMemoryCounters()
            sessionStartAt = now
            val editor = prefs.edit()
            STATS_KEYS.forEach { editor.remove(it) }
            editor
                .putBoolean(KEY_ENABLED, true)
                .putLong(KEY_HEARTBEAT, now)
                .putLong(KEY_SESSION_STARTED_AT, now)
                .putLong(KEY_NEXT_PROBE_AT, 0L)
                .apply()
        }
        running = true
        lastHeartbeatWriteAt = now
        probeNowRequested.set(true)
        refreshNetworkState()
        acquireWakeLock()
        val notificationText =
            if (canResume) {
                getString(R.string.notification_session_restored)
            } else {
                getString(R.string.notification_starting)
            }
        startForeground(NOTIFICATION_ID, notification(notificationText))
        if (canResume) {
            appendEvent("RESUME", "Service restarted — session preserved ($total probes kept)")
        }
        NetKeeperWidgetProvider.updateAll(this)
        KeepAliveTileService.requestTileUpdate(this)
        launchLoop()
    }

    private fun launchLoop() {
        job?.cancel()
        job =
            lifecycleScope.launch(Dispatchers.IO) {
                while (isActive && running) {
                    probeNowRequested.set(false)
                    refreshNetworkState()
                    updateHeartbeatIfStale()
                    val prefs = prefs()
                    val mode = prefs.getString(KEY_MODE, MODE_ADAPTIVE) ?: MODE_ADAPTIVE
                    val wasCaptive = prefs.getBoolean(KEY_CAPTIVE_PORTAL, false)
                    // While offline or in a prolonged outage only the first two targets are tried
                    // to fail fast and keep radio wakeups light until the network returns.
                    val allTargets = targets(prefs)
                    val selectedTargets =
                        if (networkState == "Lost" || consecutiveFailures >= PingerMath.OUTAGE_AFTER_FAILURES) {
                            allTargets.take(2)
                        } else {
                            allTargets
                        }
                    val batch = probeTargets(selectedTargets)
                    // Drop stale results if the service was stopped or restarted mid-probe.
                    if (!isActive || !running) break
                    val result = batch.selected

                    total++
                    if (result.ok) {
                        success++
                        consecutiveFailures = 0
                    } else {
                        consecutiveFailures++
                    }

                    rollingResults.addLast(result.ok)
                    while (rollingResults.size > PingerMath.ROLLING_WINDOW) {
                        rollingResults.removeFirst()
                    }

                    lastLatency = result.latencyMs ?: -1L
                    if (lastLatency >= 0) {
                        latencyHistory.addLast(lastLatency)
                        while (latencyHistory.size > PingerMath.JITTER_WINDOW) {
                            latencyHistory.removeFirst()
                        }
                        val targetHistory = latencyByTarget.getOrPut(result.target) { ArrayDeque() }
                        targetHistory.addLast(lastLatency)
                        while (targetHistory.size > PingerMath.JITTER_WINDOW) {
                            targetHistory.removeFirst()
                        }
                        sumLatency += lastLatency
                        latencySampleCount++
                    }
                    bytesUsed += result.bytesRead

                    val loss = PingerMath.rollingLossPercent(rollingResults)
                    val sessionLoss = PingerMath.sessionLossPercent(total, success)
                    // Jitter only compares consecutive samples that came from the same target.
                    val jitter = PingerMath.jitterMs(latencyByTarget[result.target]?.toList().orEmpty())
                    val score = PingerMath.qualityScore(result.ok, lastLatency, jitter, loss)
                    lastScore = score
                    val state =
                        PingerMath.deriveStatus(
                            ok = result.ok,
                            consecutiveFailures = consecutiveFailures,
                            score = score,
                            networkLost = networkState == "Lost",
                        )
                    val latencyText = if (lastLatency >= 0) lastLatency.toString() else "—"
                    val now = System.currentTimeMillis()
                    val captive = result.captivePortal
                    val outage = state == PingerMath.STATUS_OUTAGE
                    val enteringOutage = outage && outageStartedAt == 0L
                    if (enteringOutage) {
                        outageStartedAt = now
                    }
                    if (result.ok && outageStartedAt > 0L) {
                        val outageDuration = (now - outageStartedAt).coerceAtLeast(0L)
                        lastOutageMs = outageDuration
                        outageCount++
                        outageStartedAt = 0L
                        appendEvent(
                            "RECOVERED",
                            "Network restored after ${formatDuration(outageDuration / 1000L)} — session preserved",
                        )
                    }
                    val waitMs =
                        if (outage) {
                            PingerMath.outageBackoffMs(consecutiveFailures)
                        } else {
                            PingerMath.nextDelayMs(mode, result.ok, score, prefs.getInt(KEY_INTERVAL, 15))
                        }
                    val timings = result.timings

                    prefs
                        .edit()
                        .putString(KEY_LAST_STATUS, state)
                        .putString(KEY_LAST_LATENCY, if (lastLatency >= 0) lastLatency.toString() else "")
                        .putString(KEY_LAST_METHOD, result.method)
                        .putString(KEY_LAST_TARGET, result.target)
                        .putString(KEY_PRIMARY_STATUS, if (batch.primaryOk) "REACHABLE" else "UNREACHABLE")
                        .putInt(KEY_TOTAL, total)
                        .putInt(KEY_SUCCESS, success)
                        .putInt(KEY_CONSECUTIVE_FAILURES, consecutiveFailures)
                        .putString(KEY_ROLLING_RESULTS, rollingResults.joinToString("") { if (it) "1" else "0" })
                        .putInt(KEY_LOSS, loss)
                        .putInt(KEY_SESSION_LOSS, sessionLoss)
                        .putInt(KEY_JITTER, jitter)
                        .putInt(KEY_SCORE, score)
                        .putString(KEY_NETWORK_STATE, networkState)
                        .putString(KEY_NETWORK_KIND, networkKind)
                        .putLong(KEY_DATA_USED, bytesUsed)
                        .putLong(KEY_LATENCY_SUM, sumLatency)
                        .putLong(KEY_LATENCY_COUNT, latencySampleCount)
                        .putString(KEY_LATENCY_SAMPLES, latencyHistory.joinToString(","))
                        .putLong(KEY_OUTAGE_STARTED_AT, outageStartedAt)
                        .putLong(KEY_LAST_OUTAGE_MS, lastOutageMs)
                        .putInt(KEY_OUTAGE_COUNT, outageCount)
                        .putBoolean(KEY_CAPTIVE_PORTAL, captive)
                        .putString(
                            KEY_TARGET_RESULTS,
                            TargetResults.encode(
                                batch.results.map {
                                    TargetResult(it.target, it.ok, it.latencyMs, it.method)
                                },
                            ),
                        ).putInt(KEY_DNS_MS, (timings.dnsMs ?: -1L).toInt())
                        .putInt(KEY_TCP_MS, (timings.tcpMs ?: -1L).toInt())
                        .putInt(KEY_TLS_MS, (timings.tlsMs ?: -1L).toInt())
                        .putInt(KEY_TTFB_MS, (timings.ttfbMs ?: -1L).toInt())
                        .putLong(KEY_LAST_PROBE_AT, now)
                        .putLong(KEY_HEARTBEAT, now)
                        .putLong(KEY_NEXT_PROBE_AT, now + waitMs)
                        .apply()
                    lastHeartbeatWriteAt = now

                    if (captive && !wasCaptive) {
                        appendEvent("PORTAL", "Redirect to a different host/scheme detected — captive portal sign-in may be required")
                    }
                    if (enteringOutage) {
                        appendEvent(
                            "OUTAGE",
                            "Network lost — outage guard protecting session for " +
                                formatDuration(PingerMath.OUTAGE_HOLD_MS / 1000L),
                        )
                    }
                    appendEvent(
                        state,
                        "${result.method} ${result.target} · $latencyText ms · rolling loss $loss% · jitter ${jitter}ms · score $score",
                    )
                    val publishText =
                        if (outage) {
                            val remaining = PingerMath.outageHoldRemainingMs(outageStartedAt, now)
                            if (remaining > 0L) {
                                getString(
                                    R.string.notification_outage_protected,
                                    formatDuration(remaining / 1000L),
                                )
                            } else {
                                getString(R.string.notification_outage_extended)
                            }
                        } else {
                            "$state · $latencyText ms · score $score"
                        }
                    publish(publishText)
                    maybeAlert(state, result, now, latencyText)

                    val waitUntil = now + waitMs
                    var skipWait = probeNowRequested.getAndSet(false)
                    while (!skipWait && isActive && running && System.currentTimeMillis() < waitUntil) {
                        updateHeartbeatIfStale()
                        if (probeNowRequested.getAndSet(false)) {
                            skipWait = true
                            break
                        }
                        val remaining = waitUntil - System.currentTimeMillis()
                        if (remaining <= 0L) break
                        delay(minOf(remaining, 500L))
                    }
                }
            }
    }

    private fun updateHeartbeatIfStale() {
        val now = System.currentTimeMillis()
        if (now - lastHeartbeatWriteAt < HEARTBEAT_WRITE_INTERVAL_MS) return
        lastHeartbeatWriteAt = now
        prefs().edit().putLong(KEY_HEARTBEAT, now).apply()
    }

    private fun maybeAlert(
        state: String,
        result: ProbeResult,
        now: Long,
        latencyText: String,
    ) {
        if (state in setOf(PingerMath.STATUS_UNSTABLE, PingerMath.STATUS_RECOVERING, PingerMath.STATUS_OUTAGE)) {
            val outageEscalation = state == PingerMath.STATUS_OUTAGE && lastAlertState != PingerMath.STATUS_OUTAGE
            if (outageEscalation || (!alertedForEpisode && now - lastAlertAt >= ALERT_THROTTLE_MS)) {
                alertedForEpisode = true
                lastAlertState = state
                lastAlertAt = now
                if (prefs().getBoolean(KEY_ALERT_ENABLED, true)) {
                    runCatching { notifyAlert(state, latencyText) }
                }
            }
        } else if (result.ok) {
            alertedForEpisode = false
            lastAlertState = ""
        }
    }

    private fun restartMonitoring() {
        if (!running) {
            startMonitoring()
            return
        }
        job?.cancel()
        job = null
        consecutiveFailures = 0
        latencyHistory.clear()
        latencyByTarget.clear()
        rollingResults.clear()
        probeNowRequested.set(false)
        alertedForEpisode = false
        val now = System.currentTimeMillis()
        lastHeartbeatWriteAt = now
        prefs()
            .edit()
            .putLong(KEY_HEARTBEAT, now)
            .putLong(KEY_NEXT_PROBE_AT, 0L)
            .apply()
        appendEvent("RECOVERY", "Manual network revalidation started")
        launchLoop()
    }

    private fun recordSessionSummary() {
        if (total <= 0) return
        val now = System.currentTimeMillis()
        val started = if (sessionStartAt > 0L) sessionStartAt else now
        val avgLatency = if (latencySampleCount > 0L) (sumLatency / latencySampleCount).toInt() else 0
        val summary =
            SessionSummary(
                startedAt = started,
                durationSeconds = ((now - started) / 1000L).coerceAtLeast(1L),
                totalProbes = total,
                successProbes = success,
                lossPercent = PingerMath.sessionLossPercent(total, success),
                averageLatencyMs = avgLatency,
                score = lastScore,
            )
        val prefs = prefs()
        val updated = SessionHistory.add(prefs.getString(KEY_SESSION_HISTORY, "") ?: "", summary)
        prefs.edit().putString(KEY_SESSION_HISTORY, updated).apply()
    }

    private fun resetStats() {
        val wasRunning = running
        recordSessionSummary()
        job?.cancel()
        job = null
        resetInMemoryCounters()
        probeNowRequested.set(false)

        val prefs = prefs()
        val editor = prefs.edit()
        STATS_KEYS.forEach { editor.remove(it) }
        if (wasRunning) {
            val now = System.currentTimeMillis()
            sessionStartAt = now
            lastHeartbeatWriteAt = now
            editor.putLong(KEY_SESSION_STARTED_AT, now)
            editor.putLong(KEY_HEARTBEAT, now)
            editor.putLong(KEY_NEXT_PROBE_AT, 0L)
        } else {
            sessionStartAt = 0L
            editor.remove(KEY_SESSION_STARTED_AT)
        }
        editor.apply()
        appendEvent("STATS", "Session counters reset")

        if (wasRunning) {
            running = true
            acquireWakeLock()
            startForeground(NOTIFICATION_ID, notification(getString(R.string.notification_session_reset)))
            NetKeeperWidgetProvider.updateAll(this)
            KeepAliveTileService.requestTileUpdate(this)
            launchLoop()
        } else {
            running = false
            stopSelf()
        }
    }

    private fun targets(prefs: SharedPreferences): List<String> {
        val primary = prefs.getString(KEY_TARGET, DEFAULT_TARGET) ?: DEFAULT_TARGET
        val extras =
            (prefs.getString(KEY_CUSTOM_TARGETS, "") ?: "")
                .lines()
                .mapNotNull { normaliseHttpsUrl(it) }
        return PingerMath.buildTargetList(primary, extras, prefs.getBoolean(KEY_MULTI_TARGET, true))
    }

    private data class ProbeBatch(
        val selected: ProbeResult,
        val primaryOk: Boolean,
        val results: List<ProbeResult>,
    )

    private suspend fun probeTargets(targets: List<String>): ProbeBatch =
        coroutineScope {
            val primaryTarget = targets.firstOrNull() ?: DEFAULT_TARGET
            val results =
                targets
                    .map { target ->
                        async(Dispatchers.IO) { probeEngine.probe(target) }
                    }.awaitAll()
            val primary = results.firstOrNull { it.target == primaryTarget }
            val selected =
                results.firstOrNull { it.ok }
                    ?: results.firstOrNull()
                    ?: ProbeResult(false, null, null, "TIMEOUT", primaryTarget)
            ProbeBatch(selected, primary?.ok == true, results)
        }

    private fun updateNetwork(
        network: Network,
        state: String,
    ) {
        networkState = state
        val caps = getSystemService(ConnectivityManager::class.java).getNetworkCapabilities(network)
        networkKind = if (caps == null) "Unknown" else transportName(caps)
    }

    private fun refreshNetworkState() {
        val manager = getSystemService(ConnectivityManager::class.java)
        val network = runCatching { manager.activeNetwork }.getOrNull()
        if (network == null) {
            activeNetwork = null
            networkState = "Lost"
            networkKind = "Unknown"
        } else {
            activeNetwork = network
            val caps = runCatching { manager.getNetworkCapabilities(network) }.getOrNull()
            networkKind = if (caps == null) "Unknown" else transportName(caps)
            networkState =
                if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) {
                    "Validated"
                } else {
                    "Connected"
                }
        }
        persistNetworkState()
    }

    private fun persistNetworkState() {
        val prefs = prefs()
        if (prefs.getString(KEY_NETWORK_STATE, null) == networkState &&
            prefs.getString(KEY_NETWORK_KIND, null) == networkKind
        ) {
            return
        }
        prefs
            .edit()
            .putString(KEY_NETWORK_STATE, networkState)
            .putString(KEY_NETWORK_KIND, networkKind)
            .apply()
    }

    private fun transportName(caps: NetworkCapabilities): String =
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other"
        }

    private fun appendEvent(
        type: String,
        message: String,
    ) {
        val prefs = prefs()
        val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val old = prefs.getString(KEY_LOGS, "") ?: ""
        val lines =
            (
                listOf("$time  [$type]  $message") +
                    old.lines().filter { it.isNotBlank() }
            ).take(300)
        prefs.edit().putString(KEY_LOGS, lines.joinToString("\n")).apply()
    }

    private fun publish(text: String) {
        val targetHost =
            (prefs().getString(KEY_LAST_TARGET, "") ?: "")
                .substringAfter("//")
                .substringBefore("/")
        val detail =
            buildString {
                append(text)
                if (networkKind.isNotBlank() && networkKind != "Unknown") append(" · ").append(networkKind)
                if (targetHost.isNotBlank()) append(" · ").append(targetHost)
            }
        runCatching {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(detail))
        }
        NetKeeperWidgetProvider.updateAll(this)
        KeepAliveTileService.requestTileUpdate(this)
    }

    private fun stopMonitoring() {
        recordSessionSummary()
        running = false
        probeNowRequested.set(false)
        job?.cancel()
        job = null
        prefs()
            .edit()
            .putBoolean(KEY_ENABLED, false)
            .putLong(KEY_NEXT_PROBE_AT, 0L)
            .apply()
        runCatching {
            getSystemService(NotificationManager::class.java).cancel(ALERT_NOTIFICATION_ID)
        }
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        NetKeeperWidgetProvider.updateAll(this)
        KeepAliveTileService.requestTileUpdate(this)
        stopSelf()
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock == null) {
                wakeLock =
                    getSystemService(PowerManager::class.java)
                        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NetKeeper:guardian")
                        .apply { setReferenceCounted(false) }
            }
            val lock = wakeLock
            if (lock != null && !lock.isHeld) {
                lock.acquire()
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            val lock = wakeLock
            if (lock != null && lock.isHeld) {
                lock.release()
            }
        }
        wakeLock = null
    }

    private fun notification(text: String): Notification {
        val stopIntent =
            PendingIntent.getService(
                this,
                1,
                Intent(this, NetworkGuardianService::class.java).setAction(ACTION_STOP_KEEP_ALIVE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val reconnectIntent =
            PendingIntent.getService(
                this,
                2,
                Intent(this, NetworkGuardianService::class.java).setAction(ACTION_FORCE_RECONNECT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val openIntent =
            PendingIntent.getActivity(
                this,
                3,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val reconnectAction =
            NotificationCompat.Action
                .Builder(
                    0,
                    getString(R.string.notification_action_reconnect),
                    reconnectIntent,
                ).build()
        val stopAction =
            NotificationCompat.Action
                .Builder(
                    0,
                    getString(R.string.notification_action_stop),
                    stopIntent,
                ).build()
        return NotificationCompat
            .Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_s_monogram)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSubText(getString(R.string.notification_subtext))
            .setContentIntent(openIntent)
            .setOngoing(running)
            .setOnlyAlertOnce(true)
            .addAction(reconnectAction)
            .addAction(stopAction)
            .build()
    }

    private fun notifyAlert(
        state: String,
        latencyText: String,
    ) {
        val openIntent =
            PendingIntent.getActivity(
                this,
                4,
                Intent(this, MainActivity::class.java).setAction(ACTION_OPEN_LOGS),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val titleRes =
            when (state) {
                PingerMath.STATUS_OUTAGE -> R.string.alert_title_outage
                PingerMath.STATUS_RECOVERING -> R.string.alert_title_recovering
                else -> R.string.alert_title_unstable
            }
        val text =
            if (state == PingerMath.STATUS_OUTAGE) {
                getString(R.string.alert_text_outage)
            } else {
                getString(R.string.alert_text_format, latencyText)
            }
        val channel =
            if (prefs().getBoolean(KEY_ALERT_SOUND, true)) {
                ALERT_CHANNEL_ID
            } else {
                ALERT_SILENT_CHANNEL_ID
            }
        val notification =
            NotificationCompat
                .Builder(this, channel)
                .setSmallIcon(R.drawable.ic_s_monogram)
                .setContentTitle(getString(titleRes))
                .setContentText(text)
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
        getSystemService(NotificationManager::class.java).notify(ALERT_NOTIFICATION_ID, notification)
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_monitoring),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(
                ALERT_CHANNEL_ID,
                getString(R.string.notification_channel_alerts),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(
                ALERT_SILENT_CHANNEL_ID,
                getString(R.string.notification_channel_alerts_silent),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                setSound(null, null)
                enableVibration(false)
            },
        )
    }

    private fun registerNetworkCallback() {
        runCatching {
            getSystemService(ConnectivityManager::class.java)
                .registerDefaultNetworkCallback(callback)
            callbackRegistered = true
        }
    }

    private fun unregisterNetworkCallback() {
        if (callbackRegistered) {
            runCatching {
                getSystemService(ConnectivityManager::class.java)
                    .unregisterNetworkCallback(callback)
                callbackRegistered = false
            }
        }
    }

    override fun onDestroy() {
        // Keep KEY_ENABLED and persisted session counters intact: if Android kills the process
        // START_STICKY redelivers a null intent and startMonitoring(resume = true) continues the
        // same session. Explicit stops clear KEY_ENABLED in stopMonitoring().
        job?.cancel()
        running = false
        probeNowRequested.set(false)
        unregisterNetworkCallback()
        releaseWakeLock()
        NetKeeperWidgetProvider.updateAll(this)
        KeepAliveTileService.requestTileUpdate(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? = super.onBind(intent)

    companion object {
        const val ACTION_BOOT_SYNC = "com.netoptimizer.app.action.BOOT_SYNC"
        const val ACTION_FORCE_RECONNECT = "com.netoptimizer.app.action.FORCE_RECONNECT"
        const val ACTION_OPEN_LOGS = "com.netoptimizer.app.action.OPEN_LOGS"
        const val ACTION_RESET_STATS = "com.netoptimizer.app.action.RESET_STATS"
        const val ACTION_START_KEEP_ALIVE = "com.netoptimizer.app.action.START_KEEP_ALIVE"
        const val ACTION_STOP_KEEP_ALIVE = "com.netoptimizer.app.action.STOP_KEEP_ALIVE"

        const val APPLE_TARGET = "https://captive.apple.com/hotspot-detect.html"
        const val CHANNEL_ID = "sayyxf_monitoring"
        const val ALERT_CHANNEL_ID = "sayyxf_alerts"
        const val ALERT_SILENT_CHANNEL_ID = "sayyxf_alerts_silent"
        const val CLOUDFLARE_TARGET = "https://www.cloudflare.com/cdn-cgi/trace"
        const val DEFAULT_TARGET = "https://connectivitycheck.gstatic.com/generate_204"
        const val DIALOG_TARGET = "https://dialog.lk"
        const val FAST_TARGET = "https://fast.com"
        const val HUTCH_TARGET = "https://hutch.lk"

        const val HEARTBEAT_STALE_MS = 120_000L
        const val HEARTBEAT_WRITE_INTERVAL_MS = 10_000L
        const val ALERT_THROTTLE_MS = 120_000L

        const val KEY_ALERT_ENABLED = "alert_enabled"
        const val KEY_ALERT_SOUND = "alert_sound"
        const val KEY_CAPTIVE_PORTAL = "captive_portal"
        const val KEY_CONSECUTIVE_FAILURES = "consecutive_failures"
        const val KEY_CUSTOM_TARGETS = "custom_targets"
        const val KEY_DATA_USED = "data_used_bytes"
        const val KEY_DNS_MS = "dns_ms"
        const val KEY_ENABLED = "monitoring_enabled"
        const val KEY_HEARTBEAT = "last_heartbeat"
        const val KEY_INTERVAL = "interval_seconds"
        const val KEY_JITTER = "jitter"
        const val KEY_LANGUAGE = "app_language"
        const val KEY_LAST_LATENCY = "last_latency"
        const val KEY_LAST_METHOD = "last_method"
        const val KEY_LAST_OUTAGE_MS = "last_outage_ms"
        const val KEY_LAST_PROBE_AT = "last_probe_at"
        const val KEY_LAST_STATUS = "last_status"
        const val KEY_LAST_TARGET = "last_target"
        const val KEY_LATENCY_COUNT = "latency_sample_count"
        const val KEY_LATENCY_SAMPLES = "latency_samples"
        const val KEY_LATENCY_SUM = "latency_sum_ms"
        const val KEY_LOGS = "connection_logs"
        const val KEY_LOSS = "packet_loss"
        const val KEY_MODE = "guardian_mode"
        const val KEY_MULTI_TARGET = "multi_target"
        const val KEY_NETWORK_KIND = "network_kind"
        const val KEY_NETWORK_STATE = "network_state"
        const val KEY_NEXT_PROBE_AT = "next_probe_at"
        const val KEY_OUTAGE_COUNT = "outage_count"
        const val KEY_OUTAGE_STARTED_AT = "outage_started_at"
        const val KEY_PRIMARY_STATUS = "primary_status"
        const val KEY_PURE_BLACK = "pure_black"
        const val KEY_ROLLING_RESULTS = "rolling_results"
        const val KEY_SCORE = "quality_score"
        const val KEY_SESSION_HISTORY = "session_history"
        const val KEY_SESSION_LOSS = "session_packet_loss"
        const val KEY_SESSION_STARTED_AT = "session_started_at"
        const val KEY_START_ON_BOOT = "start_on_boot"
        const val KEY_SUCCESS = "successful_probes"
        const val KEY_TARGET = "target_url"
        const val KEY_TARGET_RESULTS = "target_results"
        const val KEY_TCP_MS = "tcp_ms"
        const val KEY_TLS_MS = "tls_ms"
        const val KEY_TOTAL = "total_probes"
        const val KEY_TTFB_MS = "ttfb_ms"

        const val MICROSOFT_TARGET = "https://www.msftconnecttest.com/connecttest.txt"
        const val MODE_ADAPTIVE = "ADAPTIVE"
        const val MODE_GAMING = "GAMING"
        const val MODE_POWER = "POWER"
        const val MODE_RADIO_WARM = "RADIO_WARM"
        const val NOTIFICATION_ID = 2048
        const val ALERT_NOTIFICATION_ID = 4096
        const val PREFS = "pinger_preferences"
        const val SLT_TARGET = "https://www.slt.lk"

        val STATS_KEYS =
            listOf(
                KEY_LAST_STATUS,
                KEY_LAST_LATENCY,
                KEY_LAST_METHOD,
                KEY_LAST_TARGET,
                KEY_PRIMARY_STATUS,
                KEY_TOTAL,
                KEY_SUCCESS,
                KEY_CONSECUTIVE_FAILURES,
                KEY_ROLLING_RESULTS,
                KEY_LOSS,
                KEY_SESSION_LOSS,
                KEY_JITTER,
                KEY_SCORE,
                KEY_DATA_USED,
                KEY_LATENCY_SUM,
                KEY_LATENCY_COUNT,
                KEY_LATENCY_SAMPLES,
                KEY_OUTAGE_STARTED_AT,
                KEY_LAST_OUTAGE_MS,
                KEY_OUTAGE_COUNT,
                KEY_CAPTIVE_PORTAL,
                KEY_TARGET_RESULTS,
                KEY_DNS_MS,
                KEY_TCP_MS,
                KEY_TLS_MS,
                KEY_TTFB_MS,
                KEY_LAST_PROBE_AT,
                KEY_NEXT_PROBE_AT,
            )
    }
}
