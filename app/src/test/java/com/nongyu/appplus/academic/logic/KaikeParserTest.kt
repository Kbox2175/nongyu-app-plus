package com.nongyu.appplus.academic.logic

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class KaikeParserTest {

    @Test
    fun `parses kaike payload and filters by query and remaining seats`() {
        val raw = """
            {
              "semester": "2026-2027-1",
              "courses": [
                {
                  "index": "1",
                  "courseCode": "CS101",
                  "courseName": "人工智能导论",
                  "teacher": "林野",
                  "department": "信息工程学院",
                  "classroom": "10-B308",
                  "scheduleTime": "周一1-2",
                  "weekRange": "1-16周",
                  "credits": "2.0",
                  "plannedCount": "60",
                  "selectedCount": "48",
                  "remainingCount": "12",
                  "campus": "雅安校区"
                },
                {
                  "index": "2",
                  "courseCode": "MA102",
                  "courseName": "高等数学A",
                  "teacher": "张老师",
                  "remainingCount": "0",
                  "campus": "雅安校区"
                }
              ]
            }
        """.trimIndent()

        val parsed = KaikeParser.parse(Json.parseToJsonElement(raw))
        assertNotNull(parsed)
        assertEquals("2026-2027-1", parsed!!.semester)
        assertEquals(2, parsed.courses.size)

        val onlyOpen = KaikeParser.filter(parsed.courses, query = "", onlyWithRemaining = true)
        assertEquals(1, onlyOpen.size)
        assertEquals("CS101", onlyOpen[0].courseCode)
        assertEquals(12, onlyOpen[0].remainingInt)

        val byTeacher = KaikeParser.filter(parsed.courses, query = "张老师", onlyWithRemaining = false)
        assertEquals(1, byTeacher.size)
        assertEquals("高等数学A", byTeacher[0].courseName)
    }
}
