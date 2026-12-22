package com.nongyu.appplus.academic.logic

import com.nongyu.appplus.academic.model.AcademicRawCourse
import com.nongyu.appplus.academic.model.AcademicServiceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicCatalogTest {

    @Test
    fun `catalog contains all academic modules in order`() {
        val ids = AcademicCatalog.entries.map { it.id }
        assertEquals(
            listOf("course_selection", "courses", "score", "evaluation", "learning_platform", "return_checkin", "file_query", "leave", "day_boarder"),
            ids,
        )
        assertEquals(
            AcademicServiceStatus.READY,
            AcademicCatalog.entries.first { it.id == "courses" }.status,
        )
        assertEquals(
            "profile:score",
            AcademicCatalog.entries.first { it.id == "score" }.targetPage,
        )
        assertEquals(
            "learning_platform",
            AcademicCatalog.entries.first { it.id == "learning_platform" }.targetPage,
        )
        assertEquals(
            "academic:return_checkin",
            AcademicCatalog.entries.first { it.id == "return_checkin" }.targetPage,
        )
        assertEquals(
            "回校签到",
            AcademicCatalog.entries.first { it.id == "return_checkin" }.title,
        )
    }

    @Test
    fun `grouper merges same course entries and deduplicates metadata`() {
        val raw = listOf(
            AcademicRawCourse("高等数学", "张老师", "10教-201", "周一", 1, 2, "1-16周"),
            AcademicRawCourse("高等数学", "张老师", "10教-201", "周一", 1, 2, "1-16周"),
            AcademicRawCourse("高等数学", "张老师", "10教-204", "周三", 3, 3, "1-16周"),
            AcademicRawCourse("线性代数", "李老师", "4教-102", "周二", 5, 6, "1-12周"),
            AcademicRawCourse("  ", "王老师", "1教-101", "周四", 1, 2, "1-8周"),
        )
        val grouped = AcademicCourseGrouper.group(raw)
        assertEquals(2, grouped.size)
        val math = grouped.first { it.name == "高等数学" }
        assertEquals("张老师", math.teachers)
        assertEquals("10教-201 / 10教-204", math.rooms)
        assertEquals(2, math.scheduleSummaries.size)
        assertTrue(math.scheduleSummaries.any { it.contains("第1-2节") })
        assertTrue(math.scheduleSummaries.any { it.contains("第3节") })
    }
}
