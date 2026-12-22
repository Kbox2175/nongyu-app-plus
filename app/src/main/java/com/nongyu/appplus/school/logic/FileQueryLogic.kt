package com.nongyu.appplus.school.logic

import com.nongyu.appplus.net.model.FileQueryResourceDto
import java.util.Base64
import java.util.Locale

/**
 * 学工「文件查询」纯逻辑工具（无 Android / Compose 依赖）。
 */
object FileQueryLogic {

    /** 按 `sort` 升序排列 PDF 逐页图片资源（`sort=0` 为第 1 页）。 */
    fun sortResources(resources: List<FileQueryResourceDto>): List<FileQueryResourceDto> =
        resources.sortedBy { it.sort }

    /**
     * 解码 `data:image/...;base64,...` 为原始字节数组；格式非法时返回 `null`。
     */
    fun decodeDataUrl(dataUrl: String?): ByteArray? {
        val raw = dataUrl?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val commaIdx = raw.indexOf(',')
        val b64 = if (raw.startsWith("data:", ignoreCase = true) && commaIdx >= 0) {
            raw.substring(commaIdx + 1)
        } else {
            raw
        }
        val clean = b64.replace("\n", "").replace("\r", "").trim()
        if (clean.isEmpty()) return null
        return runCatching { Base64.getDecoder().decode(clean) }.getOrNull()
    }

    /** 人类可读文件大小。 */
    fun formatFileSize(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    /** 去除简单 HTML 标签用于纯文本展示 `content`。 */
    fun stripSimpleHtml(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "\n\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .trim()
    }

    /** 把后端错误码映射为可读提示文案。 */
    fun formatErrorMessage(code: String?, serverMessage: String?, httpCode: Int? = null): String =
        when (code) {
            "school_auth_required" -> "学校登录态已失效，请重新完成学校统一身份认证登录"
            "not_found" -> "文件或预览资源不存在"
            "invalid_params" -> serverMessage?.takeIf { it.isNotBlank() } ?: "查询参数有误"
            "upstream_error" -> "学工系统暂时不可达，请稍后重试"
            "unauthorized" -> "登录状态已失效，请重新登录"
            else -> serverMessage?.takeIf { it.isNotBlank() }
                ?: httpCode?.let { "请求失败（HTTP $it）" }
                ?: "网络异常，请稍后重试"
        }
}
