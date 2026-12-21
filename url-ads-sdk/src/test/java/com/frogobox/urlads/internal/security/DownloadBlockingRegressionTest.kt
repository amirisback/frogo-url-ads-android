package com.frogobox.urlads.internal.security

import com.frogobox.urlads.internal.engine.HttpPreflightProber
import com.frogobox.urlads.internal.engine.ProbeResult
import com.frogobox.urlads.internal.engine.UrlAdsClock
import com.frogobox.urlads.model.UrlAdErrorCode
import com.frogobox.urlads.model.UrlAdsConfig
import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

class DownloadBlockingRegressionTest {

    private val systemMillisClock = UrlAdsClock { System.currentTimeMillis() }

    @Test
    fun preflightRejectsDirectApkUrlBeforeNetworkCall() {
        val prober = HttpPreflightProber(systemMillisClock)
        val config = UrlAdsConfig.Builder().allowHttp(false).build()

        val result = prober.probe("https://cdn.example.com/dropper.apk", config)
        assertTrue("Expected Failure for direct .apk URL, got $result", result is ProbeResult.Failure)
        assertEquals(UrlAdErrorCode.WEB_RENDER_ERROR, (result as ProbeResult.Failure).errorCode)
    }

    @Test
    fun preflightRejectsApkMimeTypeAndRedirectToApkUsingLocalServer() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        try {
            server.createContext("/benign-path") { exchange ->
                exchange.responseHeaders.add("Content-Type", "application/vnd.android.package-archive")
                exchange.sendResponseHeaders(200, -1)
                exchange.close()
            }
            server.createContext("/redirect-to-apk") { exchange ->
                exchange.responseHeaders.add("Location", "/payload.apk")
                exchange.sendResponseHeaders(302, -1)
                exchange.close()
            }
            server.createContext("/valid-page") { exchange ->
                exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                exchange.sendResponseHeaders(200, -1)
                exchange.close()
            }
            server.start()

            val port = server.address.port
            val prober = HttpPreflightProber(systemMillisClock)
            val config = UrlAdsConfig.Builder().allowHttp(true).build()

            val mimeBlocked = prober.probe("http://127.0.0.1:$port/benign-path", config)
            assertTrue("Expected APK Content-Type rejection, got $mimeBlocked", mimeBlocked is ProbeResult.Failure)
            assertEquals(UrlAdErrorCode.WEB_RENDER_ERROR, (mimeBlocked as ProbeResult.Failure).errorCode)

            val redirectBlocked = prober.probe("http://127.0.0.1:$port/redirect-to-apk", config)
            assertTrue("Expected redirect to .apk rejection, got $redirectBlocked", redirectBlocked is ProbeResult.Failure)
            assertEquals(UrlAdErrorCode.WEB_RENDER_ERROR, (redirectBlocked as ProbeResult.Failure).errorCode)

            val validPage = prober.probe("http://127.0.0.1:$port/valid-page", config)
            assertTrue("Expected valid HTML page to succeed, got $validPage", validPage is ProbeResult.Success)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun externalUrlLauncherRejectsBlockedDownloadExtensions() {
        val config = UrlAdsConfig.Builder().allowHttp(false).build()

        val blockedUrls = listOf(
            "https://evil.example.com/update.apk",
            "https://evil.example.com/bundle.xapk?v=2",
            "https://evil.example.com/package.aab",
            "https://evil.example.com/archive.zip"
        )
        blockedUrls.forEach { url ->
            val validation = ExternalUrlLauncher.validateLaunchTarget(url, config)
            assertTrue("Expected launcher to block '$url'", validation is UrlValidationResult.Invalid)
        }

        val valid = ExternalUrlLauncher.validateLaunchTarget("https://play.google.com/store/apps/details?id=com.example.app", config)
        assertTrue(valid is UrlValidationResult.Valid)
    }
}
