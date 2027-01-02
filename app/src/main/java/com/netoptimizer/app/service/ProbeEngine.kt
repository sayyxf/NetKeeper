package com.netoptimizer.app.service

import com.netoptimizer.app.util.normaliseHttpsUrl
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.Buffer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

data class PhaseTimings(
    val dnsMs: Long? = null,
    val tcpMs: Long? = null,
    val tlsMs: Long? = null,
    val ttfbMs: Long? = null,
)

data class ProbeResult(
    val ok: Boolean,
    val latencyMs: Long?,
    val code: Int?,
    val method: String,
    val target: String,
    val bytesRead: Long = 0L,
    val captivePortal: Boolean = false,
    val timings: PhaseTimings = PhaseTimings(),
)

/**
 * HTTPS reachability probe built on OkHttp.
 * HEAD first; falls back to a capped GET on HTTP 405/501; records DNS/TCP/TLS/TTFB phases.
 */
class ProbeEngine(
    private val client: OkHttpClient = defaultClient(),
) {
    fun probe(rawTarget: String): ProbeResult {
        val target =
            normaliseHttpsUrl(rawTarget)
                ?: return ProbeResult(false, null, null, "INVALID", rawTarget.take(120))
        val head = request(target, "HEAD")
        return if (head.code == 405 || head.code == 501) request(target, "GET") else head
    }

    private fun request(
        target: String,
        method: String,
    ): ProbeResult {
        val recorder = PhaseRecorder()
        val callClient = client.newBuilder().eventListener(recorder).build()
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
                ProbeResult(
                    ok = response.code in 200..399 && !captive,
                    latencyMs = elapsed,
                    code = response.code,
                    method = method,
                    target = target,
                    bytesRead = bytes,
                    captivePortal = captive,
                    timings = recorder.snapshot(),
                )
            }
        } catch (t: Throwable) {
            ProbeResult(false, null, null, "ERROR", target)
        }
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
        const val MAX_GET_BYTES = 4096L

        fun defaultClient(): OkHttpClient =
            OkHttpClient
                .Builder()
                .connectTimeout(3000, TimeUnit.MILLISECONDS)
                .readTimeout(3000, TimeUnit.MILLISECONDS)
                .writeTimeout(3000, TimeUnit.MILLISECONDS)
                .callTimeout(3500, TimeUnit.MILLISECONDS)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
    }
}
