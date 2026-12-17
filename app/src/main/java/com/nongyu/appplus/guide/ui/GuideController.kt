package com.nongyu.appplus.guide.ui

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nongyu.appplus.guide.model.GuideConfigDto
import java.util.concurrent.atomic.AtomicLong

/** 一次「请求展示某份指导」。`force = true` 表示深链/手动重播，跳过「是否首次」判定。 */
data class GuideRequest(val key: String, val force: Boolean, val id: Long)

/** 正在展示的指导会话。 */
data class GuideSession(val key: String, val config: GuideConfigDto, val stepIndex: Int)

/**
 * 指导覆盖层的全局状态持有者（与 PageNavigator 同构：任意位置发请求，壳层 [GuideHost] 消费）。
 */
object GuideController {
    private val seq = AtomicLong(1L)
    private val _pending = mutableStateOf<GuideRequest?>(null)
    private val autoRequested = mutableSetOf<String>()

    val pending: State<GuideRequest?> get() = _pending

    var session: GuideSession? by mutableStateOf(null)
        private set

    /** 深链 / 设置里「重播教程」：必然展示（配置未启用或为空除外）。 */
    fun requestForce(key: String) {
        val k = key.trim()
        if (k.isEmpty()) return
        _pending.value = GuideRequest(k, force = true, id = seq.getAndIncrement())
    }

    /** 进入某功能时自动检查：同一进程内同一 key 只检查一次，且仅「首次/版本更新」才展示。 */
    fun requestAuto(key: String) {
        val k = key.trim()
        if (k.isEmpty() || session != null) return
        if (!autoRequested.add(k)) return
        _pending.value = GuideRequest(k, force = false, id = seq.getAndIncrement())
    }

    internal fun consume(id: Long) {
        if (_pending.value?.id == id) _pending.value = null
    }

    internal fun start(key: String, config: GuideConfigDto) {
        session = GuideSession(key = key, config = config, stepIndex = 0)
    }

    internal fun goTo(index: Int) {
        val s = session ?: return
        if (index in s.config.steps.indices) session = s.copy(stepIndex = index)
    }

    internal fun end() {
        session = null
    }
}
