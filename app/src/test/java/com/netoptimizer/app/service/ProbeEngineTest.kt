package com.netoptimizer.app.service

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class ProbeEngineTest {
    private lateinit var server: MockWebServer
    private lateinit var engine: ProbeEngine
    private var port: Int = 0

    @Before
    fun setUp() {
        val certificate =
            HeldCertificate
                .Builder()
                .addSubjectAlternativeName("localhost")
                .build()
        val serverCertificates =
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
        val clientCertificates =
            HandshakeCertificates
                .Builder()
                .addTrustedCertificate(certificate.certificate)
                .build()
        server = MockWebServer()
        server.useHttps(serverCertificates.sslSocketFactory(), false)
        server.start()
        port = server.port
        val client =
            ProbeEngine
                .defaultClient()
                .newBuilder()
                .sslSocketFactory(clientCertificates.sslSocketFactory(), clientCertificates.trustManager)
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .callTimeout(8, TimeUnit.SECONDS)
                .build()
        engine = ProbeEngine(client)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun url(path: String = "/generate_204"): String = "https://localhost:$port$path"

    @Test
    fun head204_isSuccessWithTimings() {
        server.enqueue(MockResponse().setResponseCode(204))
        val result = engine.probe(url())
        assertTrue(result.ok)
        assertEquals(204, result.code)
        assertEquals("HEAD", result.method)
        assertEquals(url(), result.target)
        assertFalse(result.captivePortal)
        assertNotNull(result.latencyMs)
        assertNotNull(result.timings.tcpMs)
        assertNotNull(result.timings.tlsMs)
        assertNotNull(result.timings.ttfbMs)
    }

    @Test
    fun head405_fallsBackToCappedGet() {
        server.enqueue(MockResponse().setResponseCode(405))
        server.enqueue(MockResponse().setResponseCode(200).setBody("x".repeat(10_000)))
        val result = engine.probe(url())
        assertTrue(result.ok)
        assertEquals(200, result.code)
        assertEquals("GET", result.method)
        assertEquals(ProbeEngine.MAX_GET_BYTES, result.bytesRead)
        assertEquals(2, server.requestCount)
        assertEquals("HEAD", server.takeRequest().method)
        val get = server.takeRequest()
        assertEquals("GET", get.method)
        assertEquals("bytes=0-1023", get.getHeader("Range"))
    }

    @Test
    fun serverError_isFailure() {
        server.enqueue(MockResponse().setResponseCode(503))
        val result = engine.probe(url())
        assertFalse(result.ok)
        assertEquals(503, result.code)
        assertEquals("HEAD", result.method)
    }

    @Test
    fun invalidUrl_isRejectedWithoutRequest() {
        val result = engine.probe("http://insecure.example")
        assertFalse(result.ok)
        assertEquals("INVALID", result.method)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun redirectToHttp_isFlaggedAsCaptivePortal() {
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader("Location", "http://localhost:$port/login"),
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("<html>Sign in</html>"))
        val result = engine.probe(url())
        assertFalse(result.ok)
        assertTrue(result.captivePortal)
        assertEquals("HEAD", result.method)
    }

    @Test
    fun timeout_isFailure() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val result = engine.probe(url())
        assertFalse(result.ok)
        assertEquals("ERROR", result.method)
    }
}
