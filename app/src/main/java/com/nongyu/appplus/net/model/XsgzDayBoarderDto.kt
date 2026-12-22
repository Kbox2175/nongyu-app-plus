package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 学工「校外住宿（走读）」（后端 `/school/xsgz/day-boarder/`）契约 DTO。
 *
 * 严格对齐 `docs/后端已就绪-学工请假走读文件查询对接.md` §三。
 */
@Serializable
data class DayBoarderBatchDto(
    val uuid: String = "",
    val batchName: String? = null,
    val beginYear: Int? = null,
    val endYear: Int? = null,
    val beginDate: String? = null,
    val endDate: String? = null,
    val state: String? = null,
    val batchApplyState: String? = null,
    val applyBeginDate: String? = null,
    val applyEndDate: String? = null,
    val flowBranchNo: Int? = null,
    val fileGroupUuid: String? = null,
    val termNo: Int? = null,
    val remark: String? = null,
)

@Serializable
data class DayBoarderActionResponse(
    val ok: Boolean = false,
    val data: JsonElement? = null,
)

@Serializable
data class DayBoarderAttachmentResponse(
    val ok: Boolean = false,
    val groupId: String = "",
)
