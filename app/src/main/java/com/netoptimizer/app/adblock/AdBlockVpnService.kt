package com.netoptimizer.app.adblock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.VpnService
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.netoptimizer.app.MainActivity
import com.netoptimizer.app.R
import com.netoptimizer.app.service.NetworkGuardianService
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Local DNS filtering VPN. All apps' DNS queries are routed to a virtual resolver inside the
 * tunnel. Blocked domains are answered immediately with NXDOMAIN; allowed queries are forwarded
 * over a protected socket to the selected upstream resolver. No browsing traffic is proxied.
 */
class AdBlockVpnService : VpnService() {
    private val running = AtomicBoolean(false)
    private val generation = AtomicLong(0L)
    private val stateLock = Any()
    private val blockedCounter = AtomicLong(0L)
    private val allowedCounter = AtomicLong(0L)
    private val pendingRecent = ArrayDeque<String>()
    private val pendingLogs = ArrayDeque<Pair<Long, String>>()
    private val lastBlockedLogAt = HashMap<String, Long>()

    @Volatile private var engine: AdBlockEngine? = null

    @Volatile private var tun: ParcelFileDescriptor? = null

    private var worker: Thread? = null
    private var heartbeat: Thread? = null
    private var lastStatsFlushAt = 0L
    private var packetId = 0

    private val prefs: SharedPreferences
        get() = getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_STOP -> stopFilter(clearEnabled = true)
            ACTION_RELOAD -> {
                if (prefs.getBoolean(AdBlockController.KEY_ENABLED, false)) {
                    // Keep the foreground notification and the enabled flag while swapping filters.
                    stopFilter(clearEnabled = false, keepForeground = true, stopSelfAfter = false)
                    startFilter()
                } else {
                    stopFilter(clearEnabled = true)
                }
            }
            ACTION_START -> startFilter()
            null -> {
                if (prefs.getBoolean(AdBlockController.KEY_ENABLED, false)) {
                    startFilter()
                } else {
                    stopFilter(clearEnabled = false)
                }
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        stopFilter(clearEnabled = true, revoked = true)
        super.onRevoke()
    }

    override fun onDestroy() {
        // Do not clear KEY_ENABLED here: if Android kills the process, START_STICKY redelivers a
        // null intent and the filter should come back up when the user had it enabled.
        stopFilter(clearEnabled = false, keepForeground = true, stopSelfAfter = false)
        super.onDestroy()
    }

    private fun startFilter() {
        if (!running.compareAndSet(false, true)) return
        val myGeneration = generation.incrementAndGet()
        val prepareIntent = runCatching { VpnService.prepare(this) }.getOrNull()
        if (prepareIntent != null) {
            failStart(myGeneration, getString(R.string.adblock_error_consent))
            return
        }
        prefs
            .edit()
            .putBoolean(AdBlockController.KEY_RUNNING, true)
            .putLong(AdBlockController.KEY_HEARTBEAT, System.currentTimeMillis())
            .putString(AdBlockController.KEY_LAST_ERROR, "")
            .apply()
        try {
            startForeground(NOTIFICATION_ID, buildNotification())
            worker =
                Thread({ runTunnel(myGeneration) }, "NetKeeperAdBlock").apply {
                    isDaemon = true
                    start()
                }
            heartbeat =
                Thread({ runHeartbeat(myGeneration) }, "NetKeeperAdBlockHeartbeat").apply {
                    isDaemon = true
                    start()
                }
        } catch (t: Throwable) {
            failStart(myGeneration, t.message ?: getString(R.string.adblock_error_unknown))
        }
    }

    private fun failStart(
        myGeneration: Long,
        message: String,
    ) {
        if (generation.get() != myGeneration) return
        running.set(false)
        recordError(message)
        prefs
            .edit()
            .putBoolean(AdBlockController.KEY_RUNNING, false)
            .putBoolean(AdBlockController.KEY_ENABLED, false)
            .apply()
        // The service may have been started with startForegroundService(); always satisfy the
        // foreground contract before stopping, even when startup failed early.
        runCatching { startForeground(NOTIFICATION_ID, buildNotification()) }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { stopSelf() }
    }

    private fun stopFilter(
        clearEnabled: Boolean,
        revoked: Boolean = false,
        keepForeground: Boolean = false,
        stopSelfAfter: Boolean = true,
    ) {
        var oldTun: ParcelFileDescriptor? = null
        synchronized(stateLock) {
            generation.incrementAndGet()
            running.set(false)
            oldTun = tun
            tun = null
            engine = null
            heartbeat?.interrupt()
            heartbeat = null
            worker = null
        }
        runCatching { oldTun?.close() }
        flushStats()
        val editor = prefs.edit().putBoolean(AdBlockController.KEY_RUNNING, false)
        if (clearEnabled) editor.putBoolean(AdBlockController.KEY_ENABLED, false)
        editor.apply()
        if (revoked) {
            recordError(getString(R.string.adblock_error_revoked))
        }
        if (!keepForeground) runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        if (stopSelfAfter) runCatching { stopSelf() }
    }

    private fun isActive(myGeneration: Long): Boolean = running.get() && generation.get() == myGeneration

    private fun failTunnel(
        myGeneration: Long,
        message: String,
    ) {
        if (generation.get() != myGeneration) return
        running.set(false)
        recordError(message)
        prefs
            .edit()
            .putBoolean(AdBlockController.KEY_RUNNING, false)
            .putBoolean(AdBlockController.KEY_ENABLED, false)
            .apply()
        runCatching { heartbeat?.interrupt() }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { stopSelf() }
    }

    private fun runTunnel(myGeneration: Long) {
        var descriptor: ParcelFileDescriptor? = null
        try {
            val loaded = AdBlockEngine.load(applicationContext, prefs)
            synchronized(stateLock) {
                if (!isActive(myGeneration)) return
                engine = loaded
            }
            val builder =
                Builder()
                    .setSession(getString(R.string.app_name) + " Ad Block")
                    .setMtu(1500)
                    .addAddress(VIRTUAL_ADDRESS, 30)
                    .addDnsServer(VIRTUAL_DNS)
                    .addRoute(VIRTUAL_DNS, 32)
            descriptor = builder.establish()
            if (descriptor == null) {
                if (isActive(myGeneration)) {
                    failTunnel(myGeneration, getString(R.string.adblock_error_establish))
                }
                return
            }
            val established = descriptor
            synchronized(stateLock) {
                if (!isActive(myGeneration)) return
                tun = established
            }
            prefs
                .edit()
                .putBoolean(AdBlockController.KEY_RUNNING, true)
                .putLong(AdBlockController.KEY_HEARTBEAT, System.currentTimeMillis())
                .apply()
            updateNotification()
            val input = FileInputStream(established.fileDescriptor)
            val output = FileOutputStream(established.fileDescriptor)
            val buffer = ByteArray(32767)
            while (isActive(myGeneration)) {
                val read =
                    try {
                        input.read(buffer)
                    } catch (t: Throwable) {
                        if (isActive(myGeneration)) {
                            failTunnel(myGeneration, t.message ?: getString(R.string.adblock_error_unknown))
                        }
                        break
                    }
                if (read <= 0) {
                    if (isActive(myGeneration)) {
                        failTunnel(myGeneration, getString(R.string.adblock_error_unknown))
                    }
                    break
                }
                runCatching { handlePacket(buffer, read, output) }
                if (System.currentTimeMillis() - lastStatsFlushAt > STATS_FLUSH_MS) {
                    flushStats()
                }
            }
        } catch (t: Throwable) {
            if (isActive(myGeneration)) {
                failTunnel(myGeneration, t.message ?: getString(R.string.adblock_error_unknown))
            }
        } finally {
            runCatching { descriptor?.close() }
            synchronized(stateLock) {
                if (tun === descriptor) tun = null
                if (generation.get() == myGeneration) engine = null
            }
            flushStats()
            if (generation.get() == myGeneration && running.compareAndSet(true, false)) {
                prefs
                    .edit()
                    .putBoolean(AdBlockController.KEY_RUNNING, false)
                    .apply()
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                runCatching { stopSelf() }
            }
        }
    }

    private fun runHeartbeat(myGeneration: Long) {
        while (isActive(myGeneration)) {
            try {
                Thread.sleep(HEARTBEAT_INTERVAL_MS)
            } catch (_: InterruptedException) {
                break
            }
            if (!isActive(myGeneration)) break
            flushStats()
            prefs.edit().putLong(AdBlockController.KEY_HEARTBEAT, System.currentTimeMillis()).apply()
            runCatching { updateNotification() }
        }
    }

    private fun handlePacket(
        buffer: ByteArray,
        length: Int,
        output: FileOutputStream,
    ) {
        if (length < 28) return
        val version = (buffer[0].toInt() and 0xF0) shr 4
        if (version != 4) return
        val ihl = (buffer[0].toInt() and 0x0F) * 4
        if (ihl < 20 || ihl + 8 > length) return
        val totalLength = AdBlockRules.u16(buffer, 2).coerceAtMost(length)
        val flagsAndFragment = AdBlockRules.u16(buffer, 6)
        if (flagsAndFragment and 0x1FFF != 0) return // non-first fragment
        val protocol = buffer[9].toInt() and 0xFF
        if (protocol != PROTOCOL_UDP) return
        val udpOffset = ihl
        val dstPort = AdBlockRules.u16(buffer, udpOffset + 2)
        if (dstPort != DNS_PORT) return
        val srcPort = AdBlockRules.u16(buffer, udpOffset)
        val udpLength = AdBlockRules.u16(buffer, udpOffset + 4)
        if (udpLength < 8) return
        val payloadLength = (udpLength - 8).coerceAtMost(totalLength - udpOffset - 8)
        if (payloadLength <= 0) return
        val payload = ByteArray(payloadLength)
        System.arraycopy(buffer, udpOffset + 8, payload, 0, payloadLength)
        val query = AdBlockRules.parseQuery(payload, payloadLength) ?: return
        val srcAddress = ByteArray(4) { buffer[12 + it] }
        val dstAddress = ByteArray(4) { buffer[16 + it] }
        val activeEngine = engine ?: return
        val dnsResponse: ByteArray
        if (activeEngine.shouldBlock(query.domain)) {
            blockedCounter.incrementAndGet()
            onBlocked(query.domain)
            dnsResponse = AdBlockRules.buildErrorResponse(payload, query.questionEnd, AdBlockRules.RCODE_NXDOMAIN)
        } else {
            allowedCounter.incrementAndGet()
            // Forward to the selected upstream. The response is always wrapped as coming from the
            // address the app queried, so hardcoded resolvers and the virtual DNS both work.
            dnsResponse =
                forwardUpstream(payload, payloadLength)
                    ?: AdBlockRules.buildErrorResponse(payload, query.questionEnd, AdBlockRules.RCODE_SERVFAIL)
        }
        val responsePacket =
            buildUdpIpPacket(
                srcAddress = dstAddress,
                dstAddress = srcAddress,
                srcPort = DNS_PORT,
                dstPort = srcPort,
                payload = dnsResponse,
            )
        runCatching { output.write(responsePacket) }
    }

    private fun forwardUpstream(
        payload: ByteArray,
        length: Int,
    ): ByteArray? {
        val upstream = AdBlockEngine.upstreamAddress(prefs.getString(AdBlockController.KEY_UPSTREAM, "") ?: "")
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            if (!protect(socket)) return null
            socket.soTimeout = UPSTREAM_TIMEOUT_MS
            val address = InetAddress.getByName(upstream)
            socket.send(DatagramPacket(payload, length, address, DNS_PORT))
            val responseBuffer = ByteArray(4096)
            val response = DatagramPacket(responseBuffer, responseBuffer.size)
            socket.receive(response)
            responseBuffer.copyOf(response.length)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun buildUdpIpPacket(
        srcAddress: ByteArray,
        dstAddress: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
    ): ByteArray {
        val udpLength = 8 + payload.size
        val totalLength = 20 + udpLength
        val packet = ByteArray(totalLength)
        packet[0] = 0x45
        packet[1] = 0
        AdBlockRules.writeU16(packet, 2, totalLength)
        packetId = (packetId + 1) and 0xFFFF
        AdBlockRules.writeU16(packet, 4, packetId)
        AdBlockRules.writeU16(packet, 6, 0x4000)
        packet[8] = 64
        packet[9] = PROTOCOL_UDP.toByte()
        System.arraycopy(srcAddress, 0, packet, 12, 4)
        System.arraycopy(dstAddress, 0, packet, 16, 4)
        AdBlockRules.writeU16(packet, 10, ipChecksum(packet))
        AdBlockRules.writeU16(packet, 20, srcPort)
        AdBlockRules.writeU16(packet, 22, dstPort)
        AdBlockRules.writeU16(packet, 24, udpLength)
        // UDP checksum 0 is valid for IPv4 and avoids recomputing over large responses.
        AdBlockRules.writeU16(packet, 26, 0)
        System.arraycopy(payload, 0, packet, 28, payload.size)
        return packet
    }

    private fun ipChecksum(header: ByteArray): Int {
        var sum = 0
        var index = 0
        while (index < 20) {
            sum += AdBlockRules.u16(header, index)
            index += 2
        }
        while (sum shr 16 != 0) {
            sum = (sum and 0xFFFF) + (sum shr 16)
        }
        return sum.inv() and 0xFFFF
    }

    private fun onBlocked(domain: String) {
        val now = System.currentTimeMillis()
        synchronized(pendingRecent) {
            pendingRecent.addFirst("$domain · ${formatTime(now)}")
            while (pendingRecent.size > AdBlockController.RECENT_LIMIT) pendingRecent.removeLast()
        }
        val last = lastBlockedLogAt[domain] ?: 0L
        if (now - last >= BLOCKED_LOG_THROTTLE_MS) {
            lastBlockedLogAt[domain] = now
            synchronized(pendingLogs) {
                pendingLogs.addFirst(now to domain)
                while (pendingLogs.size > 20) pendingLogs.removeLast()
            }
        }
    }

    @Synchronized
    private fun flushStats() {
        lastStatsFlushAt = System.currentTimeMillis()
        val prefs = prefs
        val editor = prefs.edit()
        val blocked = blockedCounter.getAndSet(0L)
        val allowed = allowedCounter.getAndSet(0L)
        if (blocked > 0L) editor.putLong(AdBlockController.KEY_BLOCKED, prefs.getLong(AdBlockController.KEY_BLOCKED, 0L) + blocked)
        if (allowed > 0L) editor.putLong(AdBlockController.KEY_ALLOWED, prefs.getLong(AdBlockController.KEY_ALLOWED, 0L) + allowed)
        if (blocked + allowed > 0L) {
            editor.putLong(AdBlockController.KEY_TOTAL, prefs.getLong(AdBlockController.KEY_TOTAL, 0L) + blocked + allowed)
        }
        var recentChanged = false
        synchronized(pendingRecent) {
            if (pendingRecent.isNotEmpty()) {
                val combined = LinkedHashSet<String>()
                val seenDomains = HashSet<String>()
                val previous = prefs.getString(AdBlockController.KEY_RECENT, "") ?: ""
                val candidates = pendingRecent + previous.lines().map { it.trim() }.filter { it.isNotEmpty() }
                candidates.forEach { line ->
                    val domain = line.substringBefore(" · ")
                    if (domain.isNotEmpty() && seenDomains.add(domain)) combined += line
                }
                pendingRecent.clear()
                editor.putString(
                    AdBlockController.KEY_RECENT,
                    combined.take(AdBlockController.RECENT_LIMIT).joinToString("\n"),
                )
                recentChanged = true
            }
        }
        val logLines = ArrayList<String>()
        synchronized(pendingLogs) {
            while (pendingLogs.isNotEmpty()) {
                val (time, domain) = pendingLogs.removeFirst()
                logLines += "${formatTimestamp(time)}  [ADBLOCK]  Blocked $domain"
            }
        }
        if (logLines.isNotEmpty()) {
            val retention = AdBlockController.logRetention(prefs)
            val old = prefs.getString(NetworkGuardianService.KEY_LOGS, "") ?: ""
            val merged = (logLines + old.lines().filter { it.isNotBlank() }).take(retention)
            editor.putString(NetworkGuardianService.KEY_LOGS, merged.joinToString("\n"))
        }
        if (blocked + allowed > 0L || recentChanged || logLines.isNotEmpty()) {
            editor.apply()
        }
    }

    private fun formatTime(time: Long): String = SimpleDateFormat("HH:mm", Locale.US).format(Date(time))

    private fun formatTimestamp(time: Long): String = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(time))

    @Synchronized
    private fun recordError(message: String) {
        val safe = message.take(160)
        runCatching {
            prefs.edit().putString(AdBlockController.KEY_LAST_ERROR, safe).apply()
            val line =
                "${formatTimestamp(System.currentTimeMillis())}  [ADBLOCK]  Stopped: $safe"
            val old = prefs.getString(NetworkGuardianService.KEY_LOGS, "") ?: ""
            val merged =
                (
                    listOf(line) +
                        old.lines().filter { it.isNotBlank() }
                ).take(AdBlockController.logRetention(prefs))
            prefs.edit().putString(NetworkGuardianService.KEY_LOGS, merged.joinToString("\n")).apply()
        }
    }

    private fun buildNotification(): Notification {
        val prefs = prefs
        val filterLabel =
            getString(
                if (prefs.getString(AdBlockController.KEY_FILTER, "") == AdBlockEngine.FILTER_STRICT) {
                    R.string.adblock_filter_strict
                } else {
                    R.string.adblock_filter_standard
                },
            )
        val blocked = prefs.getLong(AdBlockController.KEY_BLOCKED, 0L) + blockedCounter.get()
        val allowed = prefs.getLong(AdBlockController.KEY_ALLOWED, 0L) + allowedCounter.get()
        val openIntent =
            PendingIntent.getActivity(
                this,
                20,
                Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_ADBLOCK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val stopIntent =
            PendingIntent.getService(
                this,
                21,
                Intent(this, AdBlockVpnService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val stopAction =
            NotificationCompat.Action
                .Builder(0, getString(R.string.adblock_action_stop), stopIntent)
                .build()
        return NotificationCompat
            .Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_s_monogram)
            .setContentTitle(getString(R.string.adblock_notification_title))
            .setContentText(getString(R.string.adblock_notification_text, filterLabel, blocked, allowed))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(stopAction)
            .build()
    }

    private fun updateNotification() {
        runCatching {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_adblock),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    companion object {
        const val ACTION_START = "com.netoptimizer.app.adblock.action.START"
        const val ACTION_STOP = "com.netoptimizer.app.adblock.action.STOP"
        const val ACTION_RELOAD = "com.netoptimizer.app.adblock.action.RELOAD"
        const val CHANNEL_ID = "netkeeper_adblock"
        const val NOTIFICATION_ID = 6144
        const val VIRTUAL_ADDRESS = "10.111.222.1"
        const val VIRTUAL_DNS = "10.111.222.2"
        const val DNS_PORT = 53
        const val PROTOCOL_UDP = 17
        const val UPSTREAM_TIMEOUT_MS = 2500
        const val HEARTBEAT_INTERVAL_MS = 5_000L
        const val STATS_FLUSH_MS = 750L
        const val BLOCKED_LOG_THROTTLE_MS = 60_000L
    }
}
