package com.nongyu.appplus.academic.logic

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 开课目录单条记录（严格对齐后端 `internal/school/jiaowu/schema/kaike.json`）。
 */
data class KaikeCourseItem(
    val index: String,
    val courseCode: String,
    val courseName: String,
    val department: String,
    val teacher: String,
    val classroom: String,
    val scheduleTime: String,
    val weekRange: String,
    val credits: String,
    val plannedCount: String,
    val selectedCount: String,
    val remainingCount: String,
    val campus: String,
    val courseType: String,
    val courseCategory: String,
) {
    val remainingInt: Int?
        get() = remainingCount.trim().toIntOrNull()
}

data class KaikeCatalogPayload(
    val semester: String,
    val courses: List<KaikeCourseItem>,
)

/**
 * 开课目录 JSON 解析与前端检索过滤（纯 JVM，无 Android / Compose 依赖）。
 */
object KaikeParser {

    fun parse(payload: JsonElement?): KaikeCatalogPayload? {
        val obj = payload as? JsonObject ?: return null
        val semester = obj.str("semester").orEmpty()
        val arr = obj["courses"] as? JsonArray ?: return null
        val items = arr.mapNotNull { el ->
            val c = el as? JsonObject ?: return@mapNotNull null
            val name = c.str("courseName")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            KaikeCourseItem(
                index = c.str("index").orEmpty(),
                courseCode = c.str("courseCode").orEmpty(),
                courseName = name,
                department = c.str("department").orEmpty(),
                teacher = c.str("teacher").orEmpty(),
                classroom = c.str("classroom").orEmpty(),
                scheduleTime = c.str("scheduleTime").orEmpty(),
                weekRange = c.str("weekRange").orEmpty(),
                credits = c.str("credits").orEmpty(),
                plannedCount = c.str("plannedCount").orEmpty(),
                selectedCount = c.str("selectedCount").orEmpty(),
                remainingCount = c.str("remainingCount").orEmpty(),
                campus = c.str("campus").orEmpty(),
                courseType = c.str("courseType").orEmpty(),
                courseCategory = c.str("courseCategory").orEmpty(),
            )
        }
        return KaikeCatalogPayload(semester = semester, courses = items)
    }

    fun filter(
        courses: List<KaikeCourseItem>,
        query: String,
        onlyWithRemaining: Boolean,
    ): List<KaikeCourseItem> {
        val q = query.trim().lowercase()
        return courses.filter { item ->
            if (onlyWithRemaining) {
                val rem = item.remainingInt
                if (rem == null || rem <= 0) return@filter false
            }
            if (q.isEmpty()) return@filter true
            item.courseName.lowercase().contains(q) ||
                item.teacher.lowercase().contains(q) ||
                item.courseCode.lowercase().contains(q) ||
                item.department.lowercase().contains(q) ||
                item.campus.lowercase().contains(q)
        }
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()
}
