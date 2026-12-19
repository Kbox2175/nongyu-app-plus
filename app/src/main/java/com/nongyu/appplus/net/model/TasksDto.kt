package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 课程学习平台（EOL 任务板）契约 DTO，严格对齐后端 `internal/school/tasks/`。
 *
 * ## 后端当前已提供能力
 * - `GET /school/tasks/board?includeDismissed=false` —— 任务板列表、汇总与同步水位
 * - `GET /school/tasks/recipes?semester=` —— 两段式 WebVPN 抓取配方
 * - `POST /school/tasks/sync` —— 回传解析结果（`op=sync`）或标记已读/忽略（`op=ack`）
 *
 * ## 后端当前缺失能力（仅记录，不在客户端造假数据）
 * - 独立「在学课程列表」接口（当前仅能从任务条目中反推有作业的课程）
 * - 课件/章节/公告/测验/讨论区接口
 * - 作业详情（正文、附件、成绩/评语）与在线提交接口
 * - 任务板筛选/分页参数（仅 `includeDismissed`）
 * - 手动强制刷新配方开关（`shouldSync` 固定 1h/6h 间隔）
 */
@Serializable
data class TaskBoardResponse(
    val items: List<TaskBoardItemDto> = emptyList(),
    val summary: TaskBoardSummaryDto = TaskBoardSummaryDto(),
    val syncState: TaskSyncStateDto = TaskSyncStateDto(),
)

@Serializable
data class TaskBoardItemDto(
    val taskKey: String,
    val classId: String,
    val taskId: String,
    val courseName: String,
    val taskName: String,
    val taskType: String? = null,
    val deadline: String? = null,
    val status: String,
    val canSubmit: Boolean = false,
    val canResubmit: Boolean = false,
    val isNew: Boolean = false,
    val read: Boolean = false,
    val dismissed: Boolean = false,
    val firstSeenAt: String = "",
    val lastSyncedAt: String = "",
)

@Serializable
data class TaskBoardSummaryDto(
    val total: Int = 0,
    val unsubmitted: Int = 0,
    val unread: Int = 0,
    val nearestDeadline: String? = null,
)

@Serializable
data class TaskSyncStateDto(
    val lastSyncAt: String? = null,
    val stale: Boolean = false,
)

@Serializable
data class TaskAckRequest(
    val op: String = "ack",
    val action: String,
    val taskKeys: List<String>,
)

@Serializable
data class TaskRecipesResponse(
    val needSync: Boolean = false,
    val reason: String? = null,
    val semester: String? = null,
    val steps: List<TaskRecipeStepDto> = emptyList(),
    val mode: String? = null,
    val session: String = "",
)

@Serializable
data class TaskRecipeStepDto(
    val step: Int,
    val purpose: String,
    val parser: String,
    val address: String? = null,
    val addressTemplate: String? = null,
    val repeatFor: String? = null,
    val method: String,
    val cookies: List<TaskCookieDto> = emptyList(),
)

@Serializable
data class TaskCookieDto(
    val name: String,
    val value: String,
)
