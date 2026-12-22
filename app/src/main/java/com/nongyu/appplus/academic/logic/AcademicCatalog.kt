package com.nongyu.appplus.academic.logic

import com.nongyu.appplus.academic.model.AcademicCourseGroup
import com.nongyu.appplus.academic.model.AcademicRawCourse
import com.nongyu.appplus.academic.model.AcademicServiceItem
import com.nongyu.appplus.academic.model.AcademicServiceStatus

/**
 * 学务工作台目录与课程聚合逻辑（纯 JVM，无 Android / Compose 依赖）。
 */
object AcademicCatalog {
    val entries: List<AcademicServiceItem> = listOf(
        AcademicServiceItem(
            id = "course_selection",
            title = "选课 / 抢课",
            subtitle = "选课提醒与教务直达",
            badge = "选",
            targetPage = "academic:course_selection",
            status = AcademicServiceStatus.COMING_SOON,
        ),
        AcademicServiceItem(
            id = "courses",
            title = "课程列表",
            subtitle = "本学期全部课程与教室",
            badge = "课",
            targetPage = "academic:courses",
            status = AcademicServiceStatus.READY,
        ),
        AcademicServiceItem(
            id = "score",
            title = "分数",
            subtitle = "成绩单与绩点排名",
            badge = "分",
            targetPage = "profile:score",
            status = AcademicServiceStatus.READY,
        ),
        AcademicServiceItem(
            id = "evaluation",
            title = "评教",
            subtitle = "课程评价与教学反馈",
            badge = "评",
            targetPage = "academic:evaluation",
            status = AcademicServiceStatus.READY,
        ),
        AcademicServiceItem(
            id = "learning_platform",
            title = "课程学习平台",
            subtitle = "作业任务与课程平台",
            badge = "平",
            targetPage = "learning_platform",
            status = AcademicServiceStatus.READY,
        ),
        AcademicServiceItem(
            id = "return_checkin",
            title = "回校签到",
            subtitle = "返校签到与签退任务",
            badge = "签",
            targetPage = "academic:return_checkin",
            status = AcademicServiceStatus.READY,
        ),
        AcademicServiceItem(
            id = "file_query",
            title = "文件查询",
            subtitle = "学工文件与PDF预览",
            badge = "文",
            targetPage = "academic:file_query",
            status = AcademicServiceStatus.READY,
        ),
        AcademicServiceItem(
            id = "leave",
            title = "请假申请",
            subtitle = "请假查询、申请与销假",
            badge = "假",
            targetPage = "academic:leave",
            status = AcademicServiceStatus.READY,
        ),
        AcademicServiceItem(
            id = "day_boarder",
            title = "校外住宿",
            subtitle = "走读申请与安全承诺书",
            badge = "宿",
            targetPage = "academic:day_boarder",
            status = AcademicServiceStatus.READY,
        ),
    )
}

object AcademicCourseGrouper {
    fun group(items: List<AcademicRawCourse>): List<AcademicCourseGroup> {
        if (items.isEmpty()) return emptyList()
        return items
            .filter { it.name.isNotBlank() }
            .groupBy { it.name.trim() }
            .entries
            .sortedBy { it.key }
            .map { (name, list) ->
                val teachers = list.map { it.teacher.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" / ")
                val rooms = list.map { it.room.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" / ")
                val schedules = list.map { c ->
                    val periodText = if (c.startPeriod == c.endPeriod) {
                        "第${c.startPeriod}节"
                    } else {
                        "第${c.startPeriod}-${c.endPeriod}节"
                    }
                    listOfNotNull(
                        c.dayLabel.takeIf { it.isNotBlank() },
                        periodText,
                        c.weekRangeText.takeIf { it.isNotBlank() },
                    ).joinToString(" ")
                }.distinct()
                AcademicCourseGroup(
                    name = name,
                    teachers = teachers,
                    rooms = rooms,
                    scheduleSummaries = schedules,
                )
            }
    }
}
