package com.nongyu.appplus.net.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RateLimitPolicyTest {

    @Test
    fun `课表缓存刷新与登录限流交给业务域处理不过滤`() {
        assertEquals(
            RateLimitPolicy.Decision.PassThrough,
            RateLimitPolicy.decide429(
                url = "https://api.example.com/school/jiaowu/cache/course",
                code = ApiErrorCode.REFRESH_TOO_SOON,
                rateLimitRetryCount = 0,
            ),
        )
        assertEquals(
            RateLimitPolicy.Decision.PassThrough,
            RateLimitPolicy.decide429(
                url = "https://api.example.com/identity/login",
                code = ApiErrorCode.TOO_MANY_ATTEMPTS,
                rateLimitRetryCount = 0,
            ),
        )
        assertEquals(
            RateLimitPolicy.Decision.PassThrough,
            RateLimitPolicy.decide429(
                url = "https://api.example.com/school/login",
                code = ApiErrorCode.RATE_LIMITED,
                rateLimitRetryCount = 0,
            ),
        )
    }

    @Test
    fun `全局429先等1秒再等3秒之后提示操作频繁`() {
        val url = "https://api.example.com/explore/posts"
        val first = RateLimitPolicy.decide429(url, ApiErrorCode.RATE_LIMITED, 0)
        assertTrue(first is RateLimitPolicy.Decision.RetryAfterDelay)
        assertEquals(1000L, (first as RateLimitPolicy.Decision.RetryAfterDelay).delayMs)

        val second = RateLimitPolicy.decide429(url, ApiErrorCode.RATE_LIMITED, 1)
        assertTrue(second is RateLimitPolicy.Decision.RetryAfterDelay)
        assertEquals(3000L, (second as RateLimitPolicy.Decision.RetryAfterDelay).delayMs)

        val third = RateLimitPolicy.decide429(url, ApiErrorCode.RATE_LIMITED, 2)
        assertEquals(RateLimitPolicy.Decision.ExhaustedShowTooltip, third)
    }
}
