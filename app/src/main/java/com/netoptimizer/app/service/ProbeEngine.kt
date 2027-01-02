package com.netoptimizer.app.service

import com.netoptimizer.app.util.normaliseHttpsUrl
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.Buffer
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

data class PhaseTimings(
    val dnsMs: Long? = null,
    val tcpMs: Long? = null,
    val tlsMs: Long? = null,
    val ttfbMs: Long? = null,
)

/** Classified probe failure codes shown on Home, in logs and in target checks. */
object ProbeFailure {
    const val CAPTIVE = "CAPTIVE"
    const val CONNECT = "CONNECT"
    const val DNS = "DNS"
    const val HTTP_4XX = "HTTP_4XX"
    const val HTTP_5XX = "HTTP_5XX"
    const val INVALID = "INVALID"
    const val NETWORK = "NETWORK"
    const val TIMEOUT = "TIMEOUT"
    const val TLS = "TLS"
    const val UNKNOWN = "UNKNOWN"

    val ALL =
        setOf(
            CAPTIVE,
            CONNECT,
            DNS,
            HTTP_4XX,
            HTTP_5XX,
            INVALID,
            NETWORK,
            TIMEOUT,
            TLS,
            UNKNOWN,
        )
}

data class ProbeResult(
    val ok: Boolean,
    val latencyMs: Long?,
    val code: Int?,
    val method: String,
    val target: String,
    val bytesRead: Long = 0L,
    val captivePortal: Boolean = false,
    val timings: PhaseTimings = PhaseTimings(),
    val failureReason: String = "",
)

/**
 * HTTPS reachability probe built on OkHttp.
 * HEAD first; falls back to a capped GET on HTTP 405/501; records DNS/TCP/TLS/TTFB phases
 * and classifies failures (DNS, timeout, TLS, connect, HTTP status, captive portal).
 */
class ProbeEngine(
    private val client: OkHttpClient = defaultClient(),
) {
    fun probe(
        rawTarget: String,
        mode: String = MODE_HTTPS,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    ): ProbeResult {
        val target =
            normaliseHttpsUrl(rawTarget)
                ?: return ProbeResult(
                    ok = false,
                    latencyMs = null,
                    code = null,
                    method = "INVALID",
                    target = rawTarget.take(120),
                    failureReason = ProbeFailure.INVALID,
                )
        if (mode == MODE_TCP) return probeTcp(target, timeoutMs)
        val head = request(target, "HEAD", timeoutMs)
        return if (head.code == 405 || head.code == 501) request(target, "GET", timeoutMs) else head
    }

    /** Plain TCP connect check (port 443 or explicit URL port). Used when the user selects TCP mode. */
    private fun probeTcp(
        target: String,
        timeoutMs: Long,
    ): ProbeResult {
        val uri = runCatching { java.net.URI(target) }.getOrNull()
        val host = uri?.host
        if (host.isNullOrBlank()) {
            return ProbeResult(false, null, null, "INVALID", target, failureReason = ProbeFailure.INVALID)
        }
        val port = if (uri.port in 1..65535) uri.port else 443
        val timeout = timeoutMs.coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS)
        val started = System.nanoTime()
        return try {
            java.net.Socket().use { socket ->
                socket.connect(java.net.InetSocketAddress(host, port), timeout.toInt())
                val elapsed = (System.nanoTime() - started) / 1_000_000
                ProbeResult(
                    ok = true,
                    latencyMs = elapsed,
                    code = null,
                    method = "TCP",
                    target = target,
                    timings = PhaseTimings(tcpMs = elapsed),
                )
            }
        } catch (t: Throwable) {
            ProbeResult(
                ok = false,
                latencyMs = null,
                code = null,
                method = "TCP",
                target = target,
                failureReason = classifyFailure(t),
            )
        }
    }

    private fun request(
        target: String,
        method: String,
        timeoutMs: Long,
    ): ProbeResult {
        val recorder = PhaseRecorder()
        val baseClient =
            if (timeoutMs.coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS) == DEFAULT_TIMEOUT_MS) {
                client
            } else {
                val timeout = timeoutMs.coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS)
                client
                    .newBuilder()
                    .connectTimeout(timeout, TimeUnit.MILLISECONDS)
                    .readTimeout(timeout, TimeUnit.MILLISECONDS)
                    .writeTimeout(timeout, TimeUnit.MILLISECONDS)
                    .callTimeout(timeout + 500L, TimeUnit.MILLISECONDS)
                    .build()
            }
        val callClient = baseClient.newBuilder().eventListener(recorder).build()
        val builder =
            Request
                .Builder()
                .url(target)
                .cacheControl(CacheControl.Builder().noCache().build())
                .header("Cache-Control", "no-cache")
        if (method == "GET") {
            builder.header("Range", "bytes=0-1023")
            builder.header("Accept-Encoding", "identity")
        }
        val request = builder.method(method, null).build()
        val started = System.nanoTime()
        return try {
            callClient.newCall(request).execute().use { response: Response ->
                var bytes = 0L
                if (method == "GET") {
                    val body = response.body
                    if (body != null) {
                        val source = body.source()
                        val buffer = Buffer()
                        while (buffer.size < MAX_GET_BYTES) {
                            val read = source.read(buffer, minOf(1024L, MAX_GET_BYTES - buffer.size))
                            if (read <= 0) break
                        }
                        bytes = buffer.size
                    }
                }
                val elapsed = (System.nanoTime() - started) / 1_000_000
                val finalUrl = response.request.url.toString()
                val captive = PingerMath.isCaptivePortal(target, finalUrl)
                val ok = response.code in 200..399 && !captive
                val failure =
                    when {
                        ok -> ""
                        captive -> ProbeFailure.CAPTIVE
                        response.code >= 500 -> ProbeFailure.HTTP_5XX
                        response.code >= 400 -> ProbeFailure.HTTP_4XX
                        else -> ProbeFailure.UNKNOWN
                    }
                ProbeResult(
                    ok = ok,
                    latencyMs = elapsed,
                    code = response.code,
                    method = method,
                    target = target,
                    bytesRead = bytes,
                    captivePortal = captive,
                    timings = recorder.snapshot(),
                    failureReason = failure,
                )
            }
        } catch (t: Throwable) {
            ProbeResult(
                ok = false,
                latencyMs = null,
                code = null,
                method = "ERROR",
                target = target,
                failureReason = classifyFailure(t),
            )
        }
    }

    private fun classifyFailure(error: Throwable): String =
        when (error) {
            is UnknownHostException -> ProbeFailure.DNS
            is SocketTimeoutException, is InterruptedIOException -> ProbeFailure.TIMEOUT
            is SSLException -> ProbeFailure.TLS
            is ConnectException -> ProbeFailure.CONNECT
            is IOException -> ProbeFailure.NETWORK
            else -> ProbeFailure.UNKNOWN
        }

    private class PhaseRecorder : EventListener() {
        @Volatile private var dnsStart = 0L

        @Volatile private var dnsEnd = 0L

        @Volatile private var connectStart = 0L

        @Volatile private var connectEnd = 0L

        @Volatile private var secureStart = 0L

        @Volatile private var secureEnd = 0L

        @Volatile private var headersStart = 0L

        override fun dnsStart(
            call: Call,
            domainName: String,
        ) {
            dnsStart = System.nanoTime()
        }

        override fun dnsEnd(
            call: Call,
            domainName: String,
            inetAddressList: List<InetAddress>,
        ) {
            dnsEnd = System.nanoTime()
        }

        override fun connectStart(
            call: Call,
            inetSocketAddress: InetSocketAddress,
            proxy: Proxy,
        ) {
            connectStart = System.nanoTime()
        }

        override fun secureConnectStart(call: Call) {
            secureStart = System.nanoTime()
        }

        override fun secureConnectEnd(
            call: Call,
            handshake: okhttp3.Handshake?,
        ) {
            secureEnd = System.nanoTime()
        }

        override fun connectEnd(
            call: Call,
            inetSocketAddress: InetSocketAddress,
            proxy: Proxy,
            protocol: okhttp3.Protocol?,
        ) {
            connectEnd = System.nanoTime()
        }

        override fun responseHeadersStart(call: Call) {
            headersStart = System.nanoTime()
        }

        private fun diff(
            start: Long,
            end: Long,
        ): Long? = if (start > 0L && end > start) (end - start) / 1_000_000 else null

        fun snapshot(): PhaseTimings {
            val dns = diff(dnsStart, dnsEnd)
            val tcp =
                if (secureStart > 0L) {
                    diff(connectStart, secureStart) ?: diff(connectStart, connectEnd)
                } else {
                    diff(connectStart, connectEnd)
                }
            val tls = if (secureEnd > 0L) diff(secureStart, secureEnd) else null
            val connectedAt =
                when {
                    secureEnd > 0L -> secureEnd
                    connectEnd > 0L -> connectEnd
                    else -> 0L
                }
            val ttfb = diff(connectedAt, headersStart)
            return PhaseTimings(dnsMs = dns, tcpMs = tcp, tlsMs = tls, ttfbMs = ttfb)
        }
    }

    companion object {
        const val MODE_HTTPS = "https"
        const val MODE_TCP = "tcp"
        const val MAX_GET_BYTES = 4096L
        const val DEFAULT_TIMEOUT_MS = 3500L
        const val MIN_TIMEOUT_MS = 1000L
        const val MAX_TIMEOUT_MS = 10_000L

        fun defaultClient(timeoutMs: Long = DEFAULT_TIMEOUT_MS): OkHttpClient {
            val timeout = timeoutMs.coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS)
            return OkHttpClient
                .Builder()
                .connectTimeout(timeout, TimeUnit.MILLISECONDS)
                .readTimeout(timeout, TimeUnit.MILLISECONDS)
                .writeTimeout(timeout, TimeUnit.MILLISECONDS)
                .callTimeout(timeout + 500L, TimeUnit.MILLISECONDS)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }
    }
}
