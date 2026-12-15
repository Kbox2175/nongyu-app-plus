package com.nongyu.appplus.secondclass.model

/**
 * 我参与过的二课活动卡片模型（纯 Kotlin，无 Android 依赖）。
 *
 * 字段对应后端 `internal/school/secondclass/schema/myActList.json`。
 */
data class SecondClassActivityItem(
    val id: String,
    val title: String,
    val addr: String? = null,
    val logo: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val status: String? = null,
    val statusName: String? = null,
    val type: String? = null,
    val typeName: String? = null,
    val period: String? = null,
    val signFlag: String? = null,
    val signUpTime: String? = null,
    val signOutTime: String? = null,
)

/**
 * 二课活动详情模型（对应后端 `internal/school/secondclass/schema/actDetail.json`）。
 *
 * ## 全部 37 个字段，分组说明
 * - **基础信息**：id / gid / title / type / typeName / level / levelName / status / statusName /
 *   addr / logo / description / startTime / endTime / signupStartTime / signupEndTime /
 *   realPeriod / activityMemberCounts / allowUserCount / allowCollegeNames / allowClassNames /
 *   allowClassIds / allowCollegeIds / tagNames / signUpType / signWay / groupName / schoolName
 * - **用户态（可空）**：collectFlag / signInTime / signBackTime / currentUserButton /
 *   currentUserIdentity / evaluationScore / triviaStatus / bulletinReadFlag / canJoin
 *
 * 用户态字段来自「当前登录用户」：任一存在即视为私有数据，不能共享缓存键。
 *
 * ⚠️ 群号 / QQ / 手机号 / 联系人 / 赋分**不在** actDetail 里——它们由后端从 description
 * 正文提取，存在内容流 feed 的 `payload`（groupNos/qqs/phones/contactNames/scoreText）。
 * 详见 `nongyu-backend-plus/docs/tech/实测-二课活动新接口与字段提取.md`。
 */
data class SecondClassActivityDetail(
    val id: String? = null,
    val title: String,
    val gid: String? = null,
    val groupName: String? = null,
    val schoolName: String? = null,
    /** 类型码（上游原始码值，无权威字典时原样展示）。 */
    val type: String? = null,
    val typeName: String? = null,
    /** 级别码（上游原始码值）。 */
    val level: String? = null,
    val levelName: String? = null,
    /** 状态码（上游原始码值）。 */
    val status: String? = null,
    val statusName: String? = null,
    val addr: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val signupStartTime: String? = null,
    val signupEndTime: String? = null,
    /** 学时分值：结算前上游恒为 0。 */
    val realPeriod: String? = null,
    val activityMemberCounts: Int? = null,
    val allowUserCount: Int? = null,
    val allowCollegeNames: List<String> = emptyList(),
    val allowClassNames: List<String> = emptyList(),
    val allowCollegeIds: String? = null,
    val allowClassIds: String? = null,
    val tagNames: List<String> = emptyList(),
    /** 报名方式（上游码值）。 */
    val signUpType: String? = null,
    val signWay: String? = null,
    // ── 用户态字段（可空） ──
    val collectFlag: String? = null,
    val signInTime: String? = null,
    val signBackTime: String? = null,
    val currentUserButton: String? = null,
    val currentUserIdentity: String? = null,
    val evaluationScore: Double? = null,
    val triviaStatus: String? = null,
    val bulletinReadFlag: String? = null,
    val canJoin: String? = null,
)

/** 活动成员（对应 `actMemberList.json`）。 */
data class SecondClassActivityMember(
    val uid: String? = null,
    val realName: String? = null,
    val face: String? = null,
    val schoolName: String? = null,
    val userStatus: String? = null,
    val userType: String? = null,
)

/** 活动评价（对应 `actEvalList.json`）。 */
data class SecondClassActivityEval(
    val id: String? = null,
    val activityId: String? = null,
    val content: String? = null,
    val createDate: String? = null,
    val score: Double? = null,
    val uid: String? = null,
    val realName: String? = null,
    val face: String? = null,
    val schoolName: String? = null,
    /** 评价标签（后端说「两次接口共用」，结构以 schema 为准：字符串或数组）。 */
    val evaluateTag: String? = null,
)

/** 活动花絮（对应 `actTriviaList.json`）。 */
data class SecondClassActivityTrivia(
    val id: String? = null,
    val activityId: String? = null,
    val content: String? = null,
    val createDate: String? = null,
    val uid: String? = null,
    val realName: String? = null,
    val face: String? = null,
)
