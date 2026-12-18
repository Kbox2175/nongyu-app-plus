package com.nongyu.appplus.net.core

import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class ApiCallRateLimitTest {

    private fun error429(code: String, msg: String): Response<String> =
        Response.error(
            429,
            """{"code":"$code","message":"$msg"}""".toResponseBody("application/json".toMediaType()),
        )

    private val parser = ApiCall.ErrorEnvelopeParser { body ->
        val raw = body?.string().orEmpty()
        val code = Regex("\"code\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1)
        val msg = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1)
        ApiCall.ParsedEnvelope(code, msg)
    }

    @Test
    fun `全局429自动等1秒再等3秒重试并在第3次429弹出操作频繁提示`() = runTest {
        NetworkOverlayState.tooltipEvent.value?.let { NetworkOverlayState.consumeTooltip(it.id) }
        var attempts = 0
        val out = ApiCall.execute(
            method = "GET",
            url = "https://api.example.com/explore/posts",
            errorEnvelopeParser = parser,
        ) {
            attempts++
            error429(ApiErrorCode.RATE_LIMITED, "too fast")
        }

        assertEquals(3, attempts)
        assertTrue(out is ApiCall.Outcome.Failure)
        val tip = NetworkOverlayState.tooltipEvent.value
        assertNotNull(tip)
        assertEquals("操作频繁，请稍后再试", tip?.message)
        tip?.let { NetworkOverlayState.consumeTooltip(it.id) }
    }

    @Test
    fun `课表缓存刷新与登录限流不走全局重试与提示`() = runTest {
        NetworkOverlayState.tooltipEvent.value?.let { NetworkOverlayState.consumeTooltip(it.id) }
        var cacheAttempts = 0
        val cacheOut = ApiCall.execute(
            method = "DELETE",
            url = "https://api.example.com/school/jiaowu/cache/course",
            errorEnvelopeParser = parser,
        ) {
            cacheAttempts++
            error429(ApiErrorCode.REFRESH_TOO_SOON, "wait 60s")
        }
        assertEquals(1, cacheAttempts)
        assertTrue(cacheOut is ApiCall.Outcome.Failure)
        assertNull(NetworkOverlayState.tooltipEvent.value)

        var loginAttempts = 0
        val loginOut = ApiCall.execute(
            method = "POST",
            url = "https://api.example.com/identity/login",
            errorEnvelopeParser = parser,
        ) {
            loginAttempts++
            error429(ApiErrorCode.TOO_MANY_ATTEMPTS, "too many login")
        }
        assertEquals(1, loginAttempts)
        assertTrue(loginOut is ApiCall.Outcome.Failure)
        assertNull(NetworkOverlayState.tooltipEvent.value)
    }
}
