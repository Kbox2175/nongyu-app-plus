package com.nongyu.appplus.settings.logic

/**
 * 问题反馈帖的标题与正文拼装（`POST /posts`，`board = feedback`）。
 *
 * ## 后端契约（internal/content/post）
 * - `feedback` 板块没有专属字段规则，`detail` 必须为空；
 *   带非空 `detail` 会被 400 拒绝。
 * - `POST /posts/attachments` 按内容嗅探只接受图片（jpeg / png / webp / gif），
 *   文本日志作为附件上传会被 415 拒绝。
 * - 标题上限 200 字节、正文上限 20000 字节（按 UTF-8 字节数算）。
 *
 * 因此反馈的分类、问题类型、复现步骤、联系方式、设备信息与运行日志
 * 全部拼进正文文本，不占用 `detail`，日志也不作为附件上传。
 */
object FeedbackPayloadBuilder {

    /** 与后端 `post.MaxBodyLen` 对齐（字节数）。 */
    const val MAX_BODY_BYTES = 20_000

    /** 与后端 `post.MaxTitleLen` 对齐（字节数）。 */
    const val MAX_TITLE_BYTES = 200

    /** 附带日志时给日志尾部预留的字节数（描述再长也保证日志能带上一段）。 */
    const val LOG_RESERVE_BYTES = 6_000

    /** 反馈元信息（全部写进正文，供维护者查看）。 */
    data class Meta(
        val categoryLabel: String,
        val issueLabel: String,
        val frequencyLabel: String,
        val steps: String,
        val contact: String,
        val appVersion: String,
        val osVersion: String,
        val device: String,
        val sourcePage: String,
        val submittedAt: String,
    )

    /**
     * 拼反馈帖标题：`[分类·问题类型] 摘要`；未填描述时用「问题反馈」。
     * 超出 [MAX_TITLE_BYTES] 会截断在合法 UTF-8 字符边界。
     */
    fun buildTitle(
        categoryLabel: String,
        issueLabel: String,
        draft: String,
    ): String {
        val trimmed = draft.trim()
        val raw = if (trimmed.isNotEmpty()) {
            "[$categoryLabel·$issueLabel] ${trimmed.take(28)}"
        } else {
            "[$categoryLabel·$issueLabel] 问题反馈"
        }
        return truncateUtf8Bytes(raw, MAX_TITLE_BYTES)
    }

    /**
     * 拼反馈帖正文：问题描述 + 反馈信息 +（可选）运行日志。
     *
     * @param logText 传 null 表示不附带日志；传空串/纯空白表示附带但未采集到日志。
     *   日志超长时保留**末尾**（最新的日志行），并保证总字节数不超过 [maxBytes]。
     */
    fun buildBody(
        draft: String,
        meta: Meta,
        logText: String?,
        maxBytes: Int = MAX_BODY_BYTES,
    ): String {
        val description = draft.trim().ifEmpty {
            "用户提交了${meta.categoryLabel}「${meta.issueLabel}」反馈（见附件）"
        }
        val metaBlock = buildString {
            append("\n\n—— 反馈信息 ——\n")
            append("所属模块：${meta.categoryLabel}\n")
            append("问题类型：${meta.issueLabel}\n")
            append("出现频率：${meta.frequencyLabel}\n")
            if (meta.steps.isNotBlank()) append("复现步骤：${meta.steps}\n")
            if (meta.contact.isNotBlank()) append("联系方式：${meta.contact}\n")
            append("应用版本：${meta.appVersion}\n")
            append("系统版本：${meta.osVersion}\n")
            append("设备：${meta.device}\n")
            append("来源页面：${meta.sourcePage}\n")
            append("提交时间：${meta.submittedAt}")
        }

        val available = maxBytes.coerceAtLeast(0)
        val header = "\n\n—— 运行日志 ——\n"
        val headerBytes = if (logText != null) utf8Length(header) else 0
        val metaBytes = utf8Length(metaBlock)
        // 附带日志时先给日志尾部留出一段固定预算，避免长描述把日志挤没。
        val logReserve = if (logText != null) {
            val roomAfterMetaAndHeader = available - metaBytes - headerBytes
            if (roomAfterMetaAndHeader > 0) minOf(LOG_RESERVE_BYTES, roomAfterMetaAndHeader) else 0
        } else {
            0
        }
        val introBudget = (available - headerBytes - logReserve).coerceAtLeast(0)
        val intro = buildIntro(description, metaBlock, introBudget)

        if (logText == null) return intro

        val remaining = available - utf8Length(intro) - headerBytes
        if (remaining <= 0) return intro
        val content = logText.trim().ifEmpty { "（未采集到运行日志）" }
        return intro + header + tailUtf8Bytes(content, remaining)
    }

    /** 在 [budget] 字节内拼「描述 + 反馈信息块」；信息块完整优先于描述。 */
    private fun buildIntro(description: String, metaBlock: String, budget: Int): String {
        if (budget <= 0) return ""
        val metaBytes = utf8Length(metaBlock)
        return when {
            utf8Length(description) + metaBytes <= budget -> description + metaBlock
            metaBytes < budget -> truncateUtf8Bytes(description, budget - metaBytes) + metaBlock
            else -> truncateUtf8Bytes(metaBlock, budget)
        }
    }

    /** 从头部截断到不超过 [maxBytes] 个 UTF-8 字节，且不切断多字节字符。 */
    fun truncateUtf8Bytes(text: String, maxBytes: Int): String {
        if (maxBytes <= 0) return ""
        if (utf8Length(text) <= maxBytes) return text
        val out = StringBuilder()
        var used = 0
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val piece = String(Character.toChars(codePoint))
            val size = utf8Length(piece)
            if (used + size > maxBytes) break
            out.append(piece)
            used += size
            index += Character.charCount(codePoint)
        }
        return out.toString()
    }

    /** 从尾部截断到不超过 [maxBytes] 个 UTF-8 字节，且不切断多字节字符；用于保留最新日志。 */
    fun tailUtf8Bytes(text: String, maxBytes: Int): String {
        if (maxBytes <= 0) return ""
        if (utf8Length(text) <= maxBytes) return text
        var used = 0
        var index = text.length
        while (index > 0) {
            val codePoint = text.codePointBefore(index)
            val piece = String(Character.toChars(codePoint))
            val size = utf8Length(piece)
            if (used + size > maxBytes) break
            used += size
            index -= Character.charCount(codePoint)
        }
        return text.substring(index)
    }

    private fun utf8Length(text: String): Int = text.toByteArray(Charsets.UTF_8).size
}
