package com.nongyu.appplus.guide.data

import android.content.Context
import com.nongyu.appplus.guide.model.GuideConfigDto
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.NetJson

/**
 * 指导配置仓库（仅读后端真实接口，不做 mock 兜底）。
 */
class GuideRepository(private val context: Context) {

    suspend fun fetch(guideKey: String): Result<GuideConfigDto> = runCatching {
        val key = guideKey.trim()
        require(key.isNotEmpty()) { "guideKey 不能为空" }
        val resp = NetHolder.guide(context).getGuide(key)
        if (!resp.isSuccessful) {
            error(NetJson.backendErrorMessage(resp) ?: "获取指导配置失败：HTTP ${resp.code()}")
        }
        resp.body() ?: error("指导配置响应体为空")
    }

    suspend fun reportSeen(guideKey: String, version: Int, skipped: Boolean) {
        runCatching {
            NetHolder.guide(context).markSeen(
                key = guideKey.trim(),
                body = MarkGuideSeenBody(version = version, skipped = skipped),
            )
        }
    }
}
