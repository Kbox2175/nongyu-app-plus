package com.nongyu.appplus.net.core

import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

/**
 * 429 退避（1s / 3s）与「操作频繁」提示的执行已从 [ApiCall] 迁到
 * `BackendResponseInterceptor`（见 `BackendResponseInterceptorTest`）；
 * 这里只保留**纯策略**断言，不再驱动真实执行层。
 */
class ApiCallRateLimitTest {

    private fun error429(code: String, msg: String): Response<String> =
        Response.error(
            429,
            """{"code":"$code","message":"$msg"}""".toResponseBody("application/json".toMediaType()),
        )

    @Test
    fun `全局 429 决策为 1s 再 3s 之后提示操作频繁`() {
        val url = "https://api.example.com/explore/posts"
        val first = RateLimitPolicy.decide429(url, ApiErrorCode.RATE_LIMITED, 0)
        assertEquals(RateLimitPolicy.Decision.RetryAfterDelay(1000L), first)
        val second = RateLimitPolicy.decide429(url, ApiErrorCode.RATE_LIMITED, 1)
        assertEquals(RateLimitPolicy.Decision.RetryAfterDelay(3000L), second)
        assertEquals(
            RateLimitPolicy.Decision.ExhaustedShowTooltip,
            RateLimitPolicy.decide429(url, ApiErrorCode.RATE_LIMITED, 2),
        )
    }

    @Test
    fun `ApiCall 只做单次解析，429 原样成为 Http 失败`() = runTest {
        var calls = 0
        val parser = ApiCall.ErrorEnvelopeParser { body ->
            val raw = body?.string().orEmpty()
            val code = Regex("\"code\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1)
            val message = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1)
            ApiCall.ParsedEnvelope(code, message)
        }
        val out = ApiCall.execute("GET", "https://api.example.com/explore/posts", parser) {
            calls++
            error429(ApiErrorCode.RATE_LIMITED, "too fast")
        }
        assertEquals(1, calls)
        val failure = (out as ApiCall.Outcome.Failure).failure as ApiFailure.Http
        assertEquals(429, failure.status)
        assertEquals(ApiErrorCode.RATE_LIMITED, failure.code)
    }
}
