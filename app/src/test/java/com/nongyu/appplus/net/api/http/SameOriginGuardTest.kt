package com.nongyu.appplus.net.api.http

import com.nongyu.appplus.net.auth.AuthTokenProvider
import com.nongyu.appplus.net.auth.SessionInvalidListener
import com.nongyu.appplus.net.sign.AppRequestSigner
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * 「非同源 URL 不附带 Authorization 和 NY1 签名」的防护（2026-12-21）。
 *
 * 共享 OkHttp 客户端同时被图片加载器等复用：外部图片地址若被叠加鉴权头，
 * 等于把用户令牌与签名泄露给第三方。这里锁住两条缺口：
 *   1. AuthInterceptor：非同源请求不挂 Bearer，也不因缺票短路；
 *   2. AppSignInterceptor：非同源请求不挂 NY1 头。
 * 同源行为保持不变（有 token 照挂、照签）。
 */
class SameOriginGuardTest {
    private lateinit var server: MockWebServer
    private val noopListener = SessionInvalidListener { }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun client(backendOrigin: String?) = OkHttpFactory.build(
        tokenProvider = AuthTokenProvider { "TOKEN-ABC" },
        sessionInvalidListener = noopListener,
        loggingEnabled = false,
        requestSigner = AppRequestSigner.dev(),
        backendResponseHandling = false,
        backendOrigin = backendOrigin?.toHttpUrl(),
    )

    @Test
    fun `同源请求照旧挂 Authorization 与 NY1 签名`() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        val origin = server.url("/").toString()
        val req = Request.Builder().url(server.url("/chat/attachments/chat/1/a.png")).build()

        client(origin).newCall(req).execute().close()

        val seen = server.takeRequest()
        assertEquals("Bearer TOKEN-ABC", seen.getHeader("Authorization"))
        assertEquals("dev", seen.getHeader(AppRequestSigner.HEADER_KEY_ID))
        assertEquals(true, !seen.getHeader(AppRequestSigner.HEADER_SIGNATURE).isNullOrBlank())
    }

    @Test
    fun `非同源请求不挂 Authorization，也不因缺票短路`() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        // 后端源指向另一个 host：发往 MockWebServer 的请求属于「非同源」。
        val req = Request.Builder().url(server.url("/external.png")).build()

        client("https://cdn.example.com/").newCall(req).execute().use { resp ->
            assertEquals(200, resp.code)
        }

        val seen = server.takeRequest()
        assertNull("非同源请求不应带 Authorization", seen.getHeader("Authorization"))
    }

    @Test
    fun `非同源请求不挂 NY1 签名头`() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        val req = Request.Builder().url(server.url("/external.png")).build()

        client("https://cdn.example.com/").newCall(req).execute().close()

        val seen = server.takeRequest()
        assertNull(seen.getHeader(AppRequestSigner.HEADER_KEY_ID))
        assertNull(seen.getHeader(AppRequestSigner.HEADER_TIMESTAMP))
        assertNull(seen.getHeader(AppRequestSigner.HEADER_NONCE))
        assertNull(seen.getHeader(AppRequestSigner.HEADER_SIGNATURE))
    }

    @Test
    fun `未配置后端源时保持旧行为（不做同源限制）`() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        val req = Request.Builder().url(server.url("/identity/me")).build()

        client(null).newCall(req).execute().close()

        val seen = server.takeRequest()
        assertEquals("Bearer TOKEN-ABC", seen.getHeader("Authorization"))
        assertEquals("dev", seen.getHeader(AppRequestSigner.HEADER_KEY_ID))
    }
}
