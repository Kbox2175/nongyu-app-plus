package com.nongyu.appplus.academic.model

/**
 * 学务工作台功能状态（纯 Kotlin，无 Android / Compose 依赖）。
 */
enum class AcademicServiceStatus {
    /** 已接入真实数据或既有页面，可直接使用。 */
    READY,

    /** 后端接口尚未对齐，先保留入口与校内网站直达引导（不写 mock）。 */
    COMING_SOON,
}

/**
 * 学务工作台服务卡片模型（纯 Kotlin）。
 */
data class AcademicServiceItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val targetPage: String,
    val status: AcademicServiceStatus,
)

/**
 * 课程列表纯输入模型（避免 academic/logic 依赖 timetable 其它层或 Android）。
 */
data class AcademicRawCourse(
    val name: String,
    val teacher: String,
    val room: String,
    val dayLabel: String,
    val startPeriod: Int,
    val endPeriod: Int,
    val weekRangeText: String,
)

/**
 * 按课程名聚合后的课程列表展示项（纯 Kotlin）。
 */
data class AcademicCourseGroup(
    val name: String,
    val teachers: String,
    val rooms: String,
    val scheduleSummaries: List<String>,
)
