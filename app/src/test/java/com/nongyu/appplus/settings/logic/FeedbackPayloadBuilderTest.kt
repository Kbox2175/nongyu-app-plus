package com.nongyu.appplus.settings.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackPayloadBuilderTest {

    private val meta = FeedbackPayloadBuilder.Meta(
        categoryLabel = "课程表（timetable）",
        issueLabel = "功能异常（bug）",
        frequencyLabel = "偶尔出现（sometimes）",
        steps = "1. 打开课表 2. 点设置",
        contact = "qq:123456",
        appVersion = "0.0.82test (90)",
        osVersion = "Android 15 (API 35)",
        device = "LENOVO TB-1",
        sourcePage = "profile:setting:timetable",
        submittedAt = "2026-12-17 21:30",
    )

    @Test
    fun `title carries category issue and draft summary`() {
        val title = FeedbackPayloadBuilder.buildTitle("课程表", "功能异常", "  课表加载失败  ")
        assertEquals("[课程表·功能异常] 课表加载失败", title)
    }

    @Test
    fun `blank draft falls back to generic title and body`() {
        val title = FeedbackPayloadBuilder.buildTitle("课程表", "功能异常", "   ")
        assertEquals("[课程表·功能异常] 问题反馈", title)

        val body = FeedbackPayloadBuilder.buildBody("", meta, logText = null)
        assertTrue(body.startsWith("用户提交了课程表（timetable）「功能异常（bug）」反馈（见附件）"))
    }

    @Test
    fun `body includes metadata steps contact and logs`() {
        val body = FeedbackPayloadBuilder.buildBody(
            draft = "课表打开后白屏",
            meta = meta,
            logText = "12-17 21:30:01 I Nongyu: hello\n12-17 21:30:02 E Nongyu: boom",
        )
        assertTrue(body.startsWith("课表打开后白屏"))
        assertTrue(body.contains("所属模块：课程表（timetable）"))
        assertTrue(body.contains("问题类型：功能异常（bug）"))
        assertTrue(body.contains("出现频率：偶尔出现（sometimes）"))
        assertTrue(body.contains("复现步骤：1. 打开课表 2. 点设置"))
        assertTrue(body.contains("联系方式：qq:123456"))
        assertTrue(body.contains("应用版本：0.0.82test (90)"))
        assertTrue(body.contains("来源页面：profile:setting:timetable"))
        assertTrue(body.contains("—— 运行日志 ——"))
        assertTrue(body.contains("E Nongyu: boom"))
    }

    @Test
    fun `null logText omits log section`() {
        val body = FeedbackPayloadBuilder.buildBody("白屏", meta, logText = null)
        assertFalse(body.contains("—— 运行日志 ——"))
        assertFalse(body.contains("未采集到运行日志"))
    }

    @Test
    fun `blank logText marks no log captured`() {
        val body = FeedbackPayloadBuilder.buildBody("白屏", meta, logText = "   ")
        assertTrue(body.contains("—— 运行日志 ——"))
        assertTrue(body.contains("（未采集到运行日志）"))
    }

    @Test
    fun `body never exceeds backend limit and keeps the latest log tail`() {
        val hugeDraft = "描".repeat(20_000)
        val hugeLog = buildString {
            for (i in 0 until 20_000) append("旧日志行 $i\n")
            append("最新日志最后一行")
        }
        val body = FeedbackPayloadBuilder.buildBody(hugeDraft, meta, logText = hugeLog)
        val bytes = body.toByteArray(Charsets.UTF_8).size
        assertTrue("body 字节数 $bytes 应不超过 20000", bytes <= FeedbackPayloadBuilder.MAX_BODY_BYTES)
        assertTrue(body.contains("最新日志最后一行"))
        assertTrue(body.contains("—— 反馈信息 ——"))
        assertFalse(body.contains("\uFFFD"))
    }

    @Test
    fun `truncateUtf8Bytes never splits a multibyte character`() {
        // 「中」是 3 字节；上限 4 可以再带上 1 字节的 'a'。
        val cut = FeedbackPayloadBuilder.truncateUtf8Bytes("中ab", 4)
        assertEquals("中a", cut)
        assertTrue(cut.toByteArray(Charsets.UTF_8).size <= 4)
        assertEquals("中", FeedbackPayloadBuilder.truncateUtf8Bytes("中ab", 3))

        val emoji = FeedbackPayloadBuilder.truncateUtf8Bytes("😀a", 4)
        assertEquals("😀", emoji)
        assertEquals("", FeedbackPayloadBuilder.truncateUtf8Bytes("中", 2))
    }

    @Test
    fun `tailUtf8Bytes keeps the newest bytes within limit`() {
        val tail = FeedbackPayloadBuilder.tailUtf8Bytes("abc中文", 4)
        assertEquals("文", tail)
        assertEquals("中文", FeedbackPayloadBuilder.tailUtf8Bytes("abc中文", 6))
    }
}
