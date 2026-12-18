package com.nongyu.appplus.net.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * 全局网络 I/O 阻塞与 429 重试/提示状态（纯 Kotlin，供 UI 根层展示全屏加载遮板与「操作频繁」提示）。
 */
object NetworkOverlayState {

    data class TooltipEvent(val id: Long, val message: String)

    private val seq = AtomicLong(1L)
    private val foregroundIoCount = AtomicInteger(0)
    private val retry429Count = AtomicInteger(0)

    private val _activeForegroundIoCount = MutableStateFlow(0)
    val activeForegroundIoCount: StateFlow<Int> = _activeForegroundIoCount.asStateFlow()

    private val _isRetrying429 = MutableStateFlow(false)
    val isRetrying429: StateFlow<Boolean> = _isRetrying429.asStateFlow()

    private val _tooltipEvent = MutableStateFlow<TooltipEvent?>(null)
    val tooltipEvent: StateFlow<TooltipEvent?> = _tooltipEvent.asStateFlow()

    fun isSilentBackgroundUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("healthz") ||
            lower.contains("school/presence") ||
            lower.contains("releases/android/latest") ||
            lower.contains("telemetry")
    }

    fun beginForegroundIo(url: String): Boolean {
        if (isSilentBackgroundUrl(url)) return false
        _activeForegroundIoCount.value = foregroundIoCount.incrementAndGet()
        return true
    }

    fun endForegroundIo(tracked: Boolean) {
        if (!tracked) return
        val next = foregroundIoCount.decrementAndGet().coerceAtLeast(0)
        if (next == 0 && foregroundIoCount.get() < 0) foregroundIoCount.set(0)
        _activeForegroundIoCount.value = next
    }

    fun enterRetrying429() {
        _isRetrying429.value = retry429Count.incrementAndGet() > 0
    }

    fun exitRetrying429() {
        val next = retry429Count.decrementAndGet().coerceAtLeast(0)
        if (next == 0 && retry429Count.get() < 0) retry429Count.set(0)
        _isRetrying429.value = next > 0
    }

    fun showRateLimitTooltip(message: String = "操作频繁，请稍后再试") {
        _tooltipEvent.value = TooltipEvent(id = seq.getAndIncrement(), message = message)
    }

    fun consumeTooltip(id: Long) {
        if (_tooltipEvent.value?.id == id) {
            _tooltipEvent.value = null
        }
    }
}
