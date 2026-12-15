package com.nongyu.appplus.secondclass.model

/**
 * 二课活动的**参与方式/联系方式**，来自内容流 feed 条目的 `payload`。
 *
 * ## 为什么不放在 actDetail 里
 * 后端 `getActDetail` 的 37 个字段里**没有**群号/QQ/手机/联系人/赋分。
 * 它们由后端从活动 `description` 正文里正则提取，写入 feed 的 `payload`
 * （`internal/content/feed/contact.go` 的 `ExtractContact`）。
 * 客户端按 actId 调 `GET /feed/secondclass/activities/:sourceId` 取回。
 *
 * ## 覆盖率（后端实测 1203 条）
 * - groupNos 86.4%
 * - qqs 29.6%
 * - phones 40.2%
 * - contactNames 94.0%
 * - scoreText 98.4%
 *
 * 所以**全空是正常态**：没有群号时 UI 不显示「加群」按钮。
 */
data class SecondClassActivityContact(
    /** 活动 QQ 群号（可多个；后端按「标签含『群』字」判定）。 */
    val groupNos: List<String> = emptyList(),
    /** 个人 QQ 号。 */
    val qqs: List<String> = emptyList(),
    /** 手机号。 */
    val phones: List<String> = emptyList(),
    /** 联系人姓名（后端已剔除「综合办」等误抓词）。 */
    val contactNames: List<String> = emptyList(),
    /** 赋分说明原文（多段文本，不解析成数值）。 */
    val scoreText: String? = null,
) {
    /** 全空：没有任何联系方式可展示。 */
    val isEmpty: Boolean
        get() = groupNos.isEmpty() && qqs.isEmpty() && phones.isEmpty() &&
            contactNames.isEmpty() && scoreText.isNullOrBlank()

    /**
     * 「复制群号并跳转 QQ 报名」按钮的数据依据。
     *
     * 只要没有群号就不显示按钮——不是置灰，是整条不出现。
     */
    val primaryGroupNo: String?
        get() = groupNos.firstOrNull()?.takeIf { it.isNotBlank() }
}
