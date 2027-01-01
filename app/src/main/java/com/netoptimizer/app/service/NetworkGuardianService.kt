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
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.netoptimizer.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.collections.ArrayDeque
import kotlin.math.abs
import kotlin.math.roundToInt

class NetworkGuardianService : LifecycleService() {

    private var running = false
    private var job: Job? = null
    private var total = 0
    private var success = 0
    private var consecutiveFailures = 0
    private var lastLatency = -1L
    private var bytesUsed = 0L
    private val latencyHistory = ArrayDeque<Long>()
    private val rollingResults = ArrayDeque<Boolean>()

    @Volatile
    private var networkState = "Connected"

    @Volatile
    private var networkKind = "Unknown"

    private var callbackRegistered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateNetwork(network, "Available")
            appendEvent("NETWORK", "$networkKind available")
            publish("$networkKind available")
        }

        override fun onLost(network: Network) {
            networkState = "Lost"
            networkKind = "Unknown"
            appendEvent("NETWORK", "Network lost")
            publish("Network lost")
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            networkState = if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                "Validated"
            } else {
                "Connected"
            }
            networkKind = transportName(caps)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        registerNetworkCallback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_FORCE_RECONNECT -> restartMonitoring()
            ACTION_STOP_KEEP_ALIVE -> stopMonitoring()
            ACTION_BOOT_SYNC, ACTION_START_KEEP_ALIVE, null -> startMonitoring()
        }
        return START_STICKY
    }

    private fun startMonitoring() {
        if (running) return
        running = true
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, true)
            .apply()
        startForeground(NOTIFICATION_ID, notification("Starting adaptive guardian"))
        job = lifecycleScope.launch(Dispatchers.IO) {
            while (isActive && running) {
                val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val mode = prefs.getString(KEY_MODE, MODE_ADAPTIVE) ?: MODE_ADAPTIVE
                val batch = probeTargets(targets(prefs))
                val result = batch.selected

                total++
                if (result.ok) {
                    success++
                    consecutiveFailures = 0
                } else {
                    consecutiveFailures++
                }

                rollingResults.addLast(result.ok)
                while (rollingResults.size > 20) {
                    rollingResults.removeFirst()
                }

                lastLatency = result.latencyMs ?: -1L
                if (lastLatency >= 0) {
                    latencyHistory.addLast(lastLatency)
                    while (latencyHistory.size > 30) {
                        latencyHistory.removeFirst()
                    }
                }
                bytesUsed += result.bytesRead

                val loss = rollingResults.count { !it } * 100 / rollingResults.size.coerceAtLeast(1)
                val sessionLoss = ((total - success).toDouble() / total * 100).roundToInt()
                val jitter = calculateJitter()
                val score = qualityScore(result.ok, lastLatency, jitter, loss)
                val state = when {
                    !result.ok && consecutiveFailures >= 2 -> "RECOVERING"
                    !result.ok -> "UNSTABLE"
                    score < 60 -> "DEGRADED"
                    else -> "CONNECTED"
                }
                val latencyText = if (lastLatency >= 0) lastLatency.toString() else "—"

                prefs.edit()
                    .putString(KEY_LAST_STATUS, state)
                    .putString(KEY_LAST_LATENCY, if (lastLatency >= 0) lastLatency.toString() else "")
                    .putString(KEY_LAST_METHOD, result.method)
                    .putString(KEY_LAST_TARGET, result.target)
                    .putString(KEY_PRIMARY_STATUS, if (batch.primaryOk) "REACHABLE" else "UNREACHABLE")
                    .putInt(KEY_TOTAL, total)
                    .putInt(KEY_SUCCESS, success)
                    .putInt(KEY_LOSS, loss)
                    .putInt(KEY_SESSION_LOSS, sessionLoss)
                    .putInt(KEY_JITTER, jitter)
                    .putInt(KEY_SCORE, score)
                    .putString(KEY_NETWORK_STATE, networkState)
                    .putString(KEY_NETWORK_KIND, networkKind)
                    .putLong(KEY_DATA_USED, bytesUsed)
                    .apply()

                appendEvent(
                    state,
                    "${result.method} ${result.target} · $latencyText ms · rolling loss $loss% · jitter ${jitter}ms · score $score",
                )
                publish("$state · $latencyText ms · score $score")
                delay(nextDelay(mode, result.ok, score, prefs.getInt(KEY_INTERVAL, 15)))
            }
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
        rollingResults.clear()
        appendEvent("RECOVERY", "Manual network revalidation started")
        running = false
        startMonitoring()
    }

    private fun targets(prefs: SharedPreferences): List<String> {
        val custom = prefs.getString(KEY_TARGET, DEFAULT_TARGET) ?: DEFAULT_TARGET
        return if (prefs.getBoolean(KEY_MULTI_TARGET, true)) {
            listOf(custom, DEFAULT_TARGET, CLOUDFLARE_TARGET).distinct()
        } else {
            listOf(custom)
        }
    }

    private data class ProbeResult(
        val ok: Boolean,
        val latencyMs: Long?,
        val code: Int?,
        val method: String,
        val target: String,
        val bytesRead: Long = 0L,
    )

    private data class ProbeBatch(
        val selected: ProbeResult,
        val primaryOk: Boolean,
    )

    private suspend fun probeTargets(targets: List<String>): ProbeBatch = coroutineScope {
        val primaryTarget = targets.firstOrNull() ?: DEFAULT_TARGET
        val results = targets.map { target ->
            async(Dispatchers.IO) {
                withTimeoutOrNull(3500L) { probe(target) }
            }
        }.awaitAll().filterNotNull()
        val primary = results.firstOrNull { it.target == primaryTarget }
        val selected = results.firstOrNull { it.ok }
            ?: results.firstOrNull()
            ?: ProbeResult(false, null, null, "TIMEOUT", primaryTarget)
        ProbeBatch(selected, primary?.ok == true)
    }

    private fun probe(rawTarget: String): ProbeResult {
        val target = runCatching {
            val uri = URI(rawTarget)
            if (uri.scheme == "https" && !uri.host.isNullOrBlank()) uri.toString() else null
        }.getOrNull()
        if (target == null) {
            return ProbeResult(false, null, null, "INVALID", rawTarget.take(120))
        }
        val head = probeRequest(target, "HEAD")
        return if (head.code == 405 || head.code == 501) {
            probeRequest(target, "GET")
        } else {
            head
        }
    }

    private fun probeRequest(target: String, method: String): ProbeResult {
        return try {
            val started = System.nanoTime()
            val connection = URI(target).toURL().openConnection() as HttpURLConnection
            connection.requestMethod = method
            connection.connectTimeout = 3000
            connection.readTimeout = 3000
            connection.instanceFollowRedirects = true
            connection.useCaches = false
            connection.setRequestProperty("Cache-Control", "no-cache")
            connection.setRequestProperty("Connection", "close")
            if (method == "GET") {
                connection.setRequestProperty("Range", "bytes=0-1023")
                connection.setRequestProperty("Accept-Encoding", "identity")
            }

            val code = connection.responseCode
            var bytes = 0L
            if (method == "GET") {
                val stream: InputStream? =
                    if (code >= 400) connection.errorStream else connection.inputStream
                if (stream != null) {
                    stream.use { input ->
                        val buffer = ByteArray(1024)
                        var totalRead = 0
                        while (totalRead < 4096) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalRead += read
                        }
                        bytes = totalRead.toLong()
                    }
                }
            }
            connection.disconnect()

            ProbeResult(
                ok = code in 200..399,
                latencyMs = (System.nanoTime() - started) / 1_000_000,
                code = code,
                method = method,
                target = target,
                bytesRead = bytes,
            )
        } catch (t: Throwable) {
            ProbeResult(false, null, null, "ERROR", target)
        }
    }

    private fun nextDelay(mode: String, ok: Boolean, score: Int, base: Int): Long {
        val normal = when (mode) {
            MODE_POWER -> 30_000L
            MODE_RADIO_WARM -> 8_000L
            MODE_GAMING -> 10_000L
            else -> base.coerceIn(5, 60) * 1000L
        }
        if (!ok || score < 55) return 5_000L
        if (mode != MODE_ADAPTIVE || score < 90) return normal
        return 30_000L
    }

    private fun calculateJitter(): Int {
        if (latencyHistory.size < 2) return 0
        var sum = 0L
        var count = 0
        var previous = latencyHistory.first()
        for (current in latencyHistory.drop(1)) {
            sum += abs(current - previous)
            previous = current
            count++
        }
        if (count == 0) return 0
        return (sum / count).toInt()
    }

    private fun qualityScore(ok: Boolean, latency: Long, jitter: Int, loss: Int): Int {
        if (!ok) return 0
        val latencyScore = when {
            latency < 60 -> 40
            latency < 120 -> 30
            latency < 250 -> 18
            else -> 8
        }
        val jitterScore = when {
            jitter < 10 -> 30
            jitter < 30 -> 22
            jitter < 70 -> 12
            else -> 4
        }
        return (latencyScore + jitterScore + (30 - loss.coerceIn(0, 30))).coerceIn(0, 100)
    }

    private fun updateNetwork(network: Network, state: String) {
        networkState = state
        val caps = getSystemService(ConnectivityManager::class.java).getNetworkCapabilities(network)
        networkKind = if (caps == null) "Unknown" else transportName(caps)
    }

    private fun transportName(caps: NetworkCapabilities): String = when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
        else -> "Other"
    }

    private fun appendEvent(type: String, message: String) {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val old = prefs.getString(KEY_LOGS, "") ?: ""
        val lines = (
            listOf("$time  [$type]  $message") +
                old.lines().filter { it.isNotBlank() }
            ).take(300)
        prefs.edit().putString(KEY_LOGS, lines.joinToString("\n")).apply()
    }

    private fun publish(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text))
    }

    private fun stopMonitoring() {
        running = false
        job?.cancel()
        job = null
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, false)
            .apply()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(text: String): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, NetworkGuardianService::class.java).setAction(ACTION_STOP_KEEP_ALIVE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopAction = NotificationCompat.Action.Builder(0, "Stop", stopIntent).build()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_s_monogram)
            .setContentTitle("SAYYXF PINGER")
            .setContentText(text)
            .setSubText("Adaptive network guardian")
            .setOngoing(running)
            .setOnlyAlertOnce(true)
            .addAction(stopAction)
            .build()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Pinger monitoring",
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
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
        job?.cancel()
        running = false
        unregisterNetworkCallback()
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, false)
            .apply()
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? = super.onBind(intent)

    companion object {
        const val ACTION_BOOT_SYNC = "com.netoptimizer.app.action.BOOT_SYNC"
        const val ACTION_FORCE_RECONNECT = "com.netoptimizer.app.action.FORCE_RECONNECT"
        const val ACTION_START_KEEP_ALIVE = "com.netoptimizer.app.action.START_KEEP_ALIVE"
        const val ACTION_STOP_KEEP_ALIVE = "com.netoptimizer.app.action.STOP_KEEP_ALIVE"

        const val APPLE_TARGET = "https://captive.apple.com/hotspot-detect.html"
        private const val CHANNEL_ID = "sayyxf_monitoring"
        const val CLOUDFLARE_TARGET = "https://www.cloudflare.com/cdn-cgi/trace"
        const val DEFAULT_TARGET = "https://connectivitycheck.gstatic.com/generate_204"
        const val DIALOG_TARGET = "https://dialog.lk"
        const val FAST_TARGET = "https://fast.com"
        const val HUTCH_TARGET = "https://hutch.lk"

        const val KEY_DATA_USED = "data_used_bytes"
        const val KEY_ENABLED = "monitoring_enabled"
        const val KEY_INTERVAL = "interval_seconds"
        const val KEY_JITTER = "jitter"
        const val KEY_LAST_LATENCY = "last_latency"
        const val KEY_LAST_METHOD = "last_method"
        const val KEY_LAST_STATUS = "last_status"
        const val KEY_LAST_TARGET = "last_target"
        const val KEY_LOGS = "connection_logs"
        const val KEY_LOSS = "packet_loss"
        const val KEY_MODE = "guardian_mode"
        const val KEY_MULTI_TARGET = "multi_target"
        const val KEY_NETWORK_KIND = "network_kind"
        const val KEY_NETWORK_STATE = "network_state"
        const val KEY_PRIMARY_STATUS = "primary_status"
        const val KEY_SCORE = "quality_score"
        const val KEY_SESSION_LOSS = "session_packet_loss"
        const val KEY_SUCCESS = "successful_probes"
        const val KEY_TARGET = "target_url"
        const val KEY_TOTAL = "total_probes"

        const val MICROSOFT_TARGET = "https://www.msftconnecttest.com/connecttest.txt"
        const val MODE_ADAPTIVE = "ADAPTIVE"
        const val MODE_GAMING = "GAMING"
        const val MODE_POWER = "POWER"
        const val MODE_RADIO_WARM = "RADIO_WARM"
        const val NOTIFICATION_ID = 2048
        const val PREFS = "pinger_preferences"
        const val SLT_TARGET = "https://www.slt.lk"
    }
}
