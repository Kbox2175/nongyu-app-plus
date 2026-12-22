package com.nongyu.appplus.academic.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLEncoder

class EvaluationHtmlParserTest {

    private val sampleItem = EvaluationItem(
        term = "2026-2027-1",
        courseName = "大学物理实验A",
        teacher = "张义",
        courseNature = "必修",
        openedText = "已开通",
        evaluated = false,
        conclusion = "",
        suggestion = "",
        bh = "19164703",
        rawHref = "baojia.asp?bh=19164703&jshi=张义&kc=大学物理实验A",
    )

    @Test
    fun parseForm_extractsActionAndHiddenFields() {
        val html = """
            <form method="post" action="pjsave.asp">
              <input type="hidden" name="jshi" value="张义">
              <input type="hidden" name="kc" value="大学物理实验A">
              <input type="hidden" name="bh" value="19164703">
              <input type="submit" name="cmdok" value="确 定">
            </form>
        """.trimIndent()
        val formUrl = "https://webvpn.sicau.edu.cn/https/abc/xuesheng/pj/pj/baojia.asp?bh=19164703"

        val spec = EvaluationHtmlParser.parseForm(html, formUrl, sampleItem)

        assertEquals(
            "https://webvpn.sicau.edu.cn/https/abc/xuesheng/pj/pj/pjsave.asp",
            spec.actionUrl,
        )
        assertEquals("张义", spec.hiddenFields["jshi"])
        assertEquals("大学物理实验A", spec.hiddenFields["kc"])
        assertEquals("19164703", spec.hiddenFields["bh"])
        assertEquals("cmdok", spec.submitName)
        assertEquals("确 定", spec.submitValue)
        assertEquals(5, spec.dimensions.size)
    }

    @Test
    fun buildSubmitBody_encodesFieldsInGbk() {
        val spec = EvaluationFormSpec(
            actionUrl = "https://webvpn.sicau.edu.cn/https/abc/xuesheng/pj/pj/pjsave.asp",
            hiddenFields = linkedMapOf("jshi" to "张义", "kc" to "大学物理实验A", "bh" to "19164703"),
            submitName = "cmdok",
            submitValue = "确 定",
            dimensions = listOf(
                EvaluationDimension("pj1", "jy1", "授课内容", ""),
                EvaluationDimension("pj2", "jy2", "授课方法", ""),
            ),
        )

        val body = EvaluationHtmlParser.buildSubmitBody(
            form = spec,
            ratings = mapOf("pj1" to 1, "pj2" to 2),
            suggestions = mapOf("jy1" to "", "jy2" to "很好"),
        )

        val expectedTeacher = URLEncoder.encode("张义", "GBK")
        val expectedSuggestion = URLEncoder.encode("很好", "GBK")
        assertTrue(body.contains("pj1=1"))
        assertTrue(body.contains("pj2=2"))
        assertTrue(body.contains("jy2=$expectedSuggestion"))
        assertTrue(body.contains("jshi=$expectedTeacher"))
        assertTrue(body.contains("bh=19164703"))
        assertTrue(body.contains("cmdok=${URLEncoder.encode("确 定", "GBK")}"))
    }

    @Test
    fun interpretSubmitResponse_handlesRedirectsAndAlerts() {
        val redirectOk = EvaluationHtmlParser.interpretSubmitResponse(
            statusCode = 302,
            location = "index.asp",
            html = "",
        )
        assertTrue(redirectOk is EvaluationSubmitOutcome.Success)

        val redirectLogin = EvaluationHtmlParser.interpretSubmitResponse(
            statusCode = 302,
            location = "/wui/index.html",
            html = "",
        )
        assertTrue(redirectLogin is EvaluationSubmitOutcome.Error)

        val alertOk = EvaluationHtmlParser.interpretSubmitResponse(
            statusCode = 200,
            location = null,
            html = "<script>alert('评价成功！');location.href='index.asp';</script>",
        )
        assertEquals(EvaluationSubmitOutcome.Success("评价成功！"), alertOk)
    }

    @Test
    fun toCourseReviewPayload_mapsRatingsAndSuggestions() {
        val dims = listOf(
            EvaluationDimension("pj1", "jy1", "授课内容", ""),
            EvaluationDimension("pj2", "jy2", "授课方法", ""),
        )
        val payload = EvaluationHtmlParser.toCourseReviewPayload(
            item = sampleItem,
            dimensions = dims,
            ratings = mapOf("pj1" to 1, "pj2" to 2),
            suggestions = mapOf("jy2" to "节奏不错"),
        )
        assertEquals("大学物理实验A", payload.courseName)
        assertEquals("张义", payload.teacherName)
        assertEquals(4, payload.rating)
        assertTrue(payload.body.contains("授课内容：满意"))
        assertTrue(payload.body.contains("授课方法建议：节奏不错"))
    }
}
