package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * 学工「请假申请」（后端 `/school/xsgz/leave/`）契约 DTO。
 *
 * 严格对齐 `docs/后端已就绪-学工请假走读文件查询对接.md` §二。
 */
@Serializable
data class LeaveConfigDto(
    val isOpenApply: Int = 0,
    val isNeedAdvanced: Int = 0,
    val needAdvanceHours: Int = 0,
    val isAllowHaveUnreportedLeave: Int = 1,
    val isOpenRenewal: Int = 0,
    val renewalTimes: Int = 0,
    val reportBackWay: String? = null,
    val leaveNotice: String? = null,
    val leavePromise: String? = null,
    val leaveMaterial: String? = null,
    val redLeaveDays: Int = 0,
    val isNeedSign: Boolean = false,
)

@Serializable
data class LeaveListRequest(
    val currentPage: Int = 1,
    val pageSize: Int = 10,
)

@Serializable
data class LeaveDetailRequest(
    val uuid: String,
    val isExtend: Int = 0,
)

@Serializable
data class LeavePageResponse(
    val currentPage: Int = 1,
    val pageSize: Int = 10,
    val totalCount: Int = 0,
    val pages: Int = 1,
    val data: List<LeaveListItemDto> = emptyList(),
)

@Serializable
data class LeaveListItemDto(
    val uuid: String = "",
    val studentName: String? = null,
    val studentNo: String? = null,
    val leaveTypeName: String? = null,
    val leaveBeginTime: String? = null,
    val leaveEndTime: String? = null,
    val leaveDays: Double? = null,
    val flowCurrNodeOperateRole: String? = null,
    val flowCurrMsg: String? = null,
    val canReport: Boolean = false,
    val canCancel: Boolean = false,
    val canExtend: Boolean = false,
)

@Serializable
data class LeaveActionResponse(
    val ok: Boolean = false,
    val data: JsonElement? = null,
)

@Serializable
data class LeaveAttachmentResponse(
    val ok: Boolean = false,
    val groupId: String = "",
)

@Serializable
data class LeaveDetailPayload(
    val studentBasicRespDto: JsonObject? = null,
    val leaveInfoRespDto: JsonObject? = null,
    val leaveOutInfoRespDto: JsonObject? = null,
    val primaryLeaveInfoRespDto: JsonObject? = null,
)
