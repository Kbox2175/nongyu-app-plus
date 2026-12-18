package com.nongyu.appplus.net.core

/**
 * 全局 429 限流退避策略（纯 Kotlin，零 Android/Compose 依赖）。
 *
 * - 非排除业务域的 429：第 1 次等 1 秒重试，第 2 次等 3 秒重试，第 3 次仍 429 则不再重试并触发「操作频繁」提示；
 * - **课表缓存刷新限流** 与 **登录限流** 直接透传给业务域自己处理（不在这里拦截）。
 */
object RateLimitPolicy {

    /** 全局 429 重试退避时长（毫秒）：先等 1 秒，再等 3 秒。 */
    val BACKOFF_MS: LongArray = longArrayOf(1000L, 3000L)

    sealed interface Decision {
        /** 交给业务域自己处理（不过滤）。 */
        data object PassThrough : Decision

        /** 等待 [delayMs] 毫秒后重试。 */
        data class RetryAfterDelay(val delayMs: Long) : Decision

        /** 1s + 3s 重试后仍被限流：不再重试，触发「操作频繁」提示。 */
        data object ExhaustedShowTooltip : Decision
    }

    /**
     * 是否属于「交由业务域处理、不走全局 429 拦截」的请求。
     */
    fun isExcludedFromGlobal429(url: String, code: String?): Boolean {
        if (code == ApiErrorCode.REFRESH_TOO_SOON || code == ApiErrorCode.TOO_MANY_ATTEMPTS) {
            return true
        }
        val lower = url.lowercase()
        return lower.contains("school/jiaowu/cache/") ||
            lower.contains("school/secondclass/cache/") ||
            lower.contains("identity/login") ||
            lower.contains("identity/mailcode/send") ||
            lower.contains("school/login")
    }

    fun decide429(url: String, code: String?, rateLimitRetryCount: Int): Decision {
        if (isExcludedFromGlobal429(url, code)) {
            return Decision.PassThrough
        }
        return if (rateLimitRetryCount < BACKOFF_MS.size) {
            Decision.RetryAfterDelay(BACKOFF_MS[rateLimitRetryCount])
        } else {
            Decision.ExhaustedShowTooltip
        }
    }
}
