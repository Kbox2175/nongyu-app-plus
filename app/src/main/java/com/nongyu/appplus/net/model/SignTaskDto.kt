package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 学工「回校签到」（后端 `/school/xsgz/sign-task/`，上游 `/mobile/signTask`）契约 DTO。
 *
 * 严格对齐 `docs/后端已就绪-学工周点名对接.md`。
 * 面向用户的展示文案统一使用「回校签到」语义。
 */
@Serializable
data class SignTaskListResponse(
    val tasks: List<SignTaskDto> = emptyList(),
)

@Serializable
data class SignTaskDto(
    val uuid: String = "",
    val taskBatchUuid: String? = null,
    val taskName: String = "",
    val signInTimeDescription: String? = null,
    val signInType: List<String> = emptyList(),
    val signInTypeName: String? = null,
    val remark: String? = null,
    val state: String? = null,
    val stateName: String? = null,
    val listBatch: Map<String, String>? = null,
    val isBackSign: Boolean = false,
    val backState: String? = null,
    val backStateName: String? = null,
    val taskBackBeginDate: String? = null,
    val taskBackEndDate: String? = null,
    val signInBackBeginTime: String? = null,
    val signInBackEndTime: String? = null,
    val signInBackTimeDescription: String? = null,
    val isOutSign: Boolean = false,
    val signTimeInterval: Int = -1,
    val signInTime: String? = null,
)

@Serializable
data class SignTaskLocationDto(
    val taskLocationUuid: String = "",
    val locationName: String = "",
    val longitude: String? = null,
    val latitude: String? = null,
    val rangeDistance: Double = 0.0,
)

@Serializable
data class SignTaskDetailResponse(
    val task: SignTaskDto? = null,
    val locations: List<SignTaskLocationDto> = emptyList(),
)

@Serializable
data class SignAttachmentResponse(
    val ok: Boolean = false,
    val groupId: String = "",
)

/**
 * 签到/签退请求体（后端转发至学工 `task-record/my-sign-in`）。
 *
 * 注意：签退地点字段名按上游契约为 `taskLocationBackUuidBack`。
 */
@Serializable
data class SignInRequest(
    val taskUuid: String,
    val taskBatchUuid: String? = null,
    // 签到字段
    val signInType: String? = null,
    val latitude: String? = null,
    val longitude: String? = null,
    val taskLocationUuid: String? = null,
    val attachmentUuid: String? = null,
    // 签退字段
    val signInBackType: String? = null,
    val latitudeBack: String? = null,
    val longitudeBack: String? = null,
    val taskLocationBackUuidBack: String? = null,
    val attachmentBackUuid: String? = null,
    // 共用定位范围与地址
    val signInOutRange: Int? = null,
    val signInAddress: String? = null,
)

@Serializable
data class SignInResponse(
    val ok: Boolean = false,
    val message: String? = null,
)

@Serializable
data class SignTaskErrorResponse(
    val code: String? = null,
    val message: String? = null,
)
