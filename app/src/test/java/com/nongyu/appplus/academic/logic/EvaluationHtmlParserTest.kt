package com.nongyu.appplus.academic.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluationHtmlParserTest {

    @Test
    fun `parses unevaluated and evaluated rows from evaluation index html`() {
        val sampleHtml = """
            <table>
              <tr>
                <td>序号</td><td>学期</td><td>课程</td><td>教师</td>
                <td>课程性质</td><td>开通否</td><td>评价否</td>
                <td>评价结论</td><td>教学建议</td><td>评教</td>
              </tr>
              <tr>
                <td>1</td><td>2026-2027-1</td><td>大学物理实验A</td><td>张义</td>
                <td>必修</td><td><font color="red">已开通</font></td><td><font color="red">未评价</font></td>
                <td>&nbsp;</td><td>&nbsp;</td>
                <td><a href="baojia.asp?bh=19164703&amp;jshi=张义&amp;kc=大学物理实验A">我要评教</a></td>
              </tr>
              <tr>
                <td>2</td><td>2026-2027-1&nbsp</td><td>高等数学&nbsp</td><td>李老师&nbsp</td>
                <td>必修&nbsp</td><td>已开通</td><td><font color="blue">已评价</font></td>
                <td>满意</td><td>无</td>
                <td><font>已评价</font></td>
              </tr>
            </table>
        """.trimIndent()

        val items = EvaluationHtmlParser.parse(sampleHtml)
        assertEquals(2, items.size)

        val first = items[0]
        assertEquals("大学物理实验A", first.courseName)
        assertEquals("张义", first.teacher)
        assertEquals("19164703", first.bh)
        assertFalse(first.evaluated)
        assertNotNull(first.rawHref)

        val second = items[1]
        assertEquals("高等数学", second.courseName)
        assertEquals("李老师", second.teacher)
        assertTrue(second.evaluated)
        assertEquals("满意", second.conclusion)
    }

    @Test
    fun `resolveFormUrl builds gbk-encoded baojia url against list url`() {
        val item = EvaluationItem(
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
        val url = EvaluationHtmlParser.resolveFormUrl(
            "https://webvpn.sicau.edu.cn/https/777264/xuesheng/pj/pj/index.asp",
            item,
        )
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://webvpn.sicau.edu.cn/https/777264/xuesheng/pj/pj/baojia.asp?bh=19164703&jshi="))
        assertTrue(url.contains("&kc="))
    }
}
