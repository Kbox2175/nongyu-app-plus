package com.nongyu.appplus.secondclass.logic

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** 二课 payload → 内容流回灌请求体的映射测试。 */
class SecondClassIngestMapperTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `activities 映射活动列表字段并按后端字段名输出`() {
        val payload = Json.parseToJsonElement(
            """
            [
              {
                "id": 100387402,
                "title": "（院精品）测试活动",
                "description": "正文里的群号 123456",
                "logo": "https://file.sicau.edu.cn/a.jpg",
                "addr": "雅安校区",
                "signupStartTime": "2026-12-17 09:00:00",
                "signupEndTime": "2026-12-18 18:00:00",
                "startTime": "2026-12-19 09:00:00",
                "endTime": "2026-12-19 18:00:00",
                "realPeriod": "0.50",
                "statusName": "报名中",
                "typeName": "文化活动",
                "tagNames": ["志愿志愿", {"name": "文体活动"}],
                "allowCollegeNames": ["园艺学院"],
                "allowClassNames": ["2025"],
                "groupName": "园艺学院",
                "gid": "123"
              },
              {"id": 100000001}
            ]
            """.trimIndent(),
        )

        val list = SecondClassIngestMapper.activities(payload)
        assertEquals(1, list.size)
        val it = list.first()
        assertEquals("100387402", it.id)
        assertEquals("（院精品）测试活动", it.title)
        assertEquals("正文里的群号 123456", it.description)
        assertEquals("https://file.sicau.edu.cn/a.jpg", it.logo)
        assertEquals("雅安校区", it.addr)
        assertEquals("2026-12-17 09:00:00", it.signupStartTime)
        assertEquals("0.50", it.realPeriod)
        assertEquals("报名中", it.statusName)
        assertEquals("文化活动", it.typeName)
        assertEquals(listOf("志愿志愿", "文体活动"), it.tagNames)
        assertEquals(listOf("园艺学院"), it.allowCollegeNames)
        assertEquals(listOf("2025"), it.allowClassNames)
        assertEquals("园艺学院", it.groupName)
        assertEquals("123", it.gid)
    }

    @Test
    fun `activities 非数组或空返回空列表`() {
        assertEquals(0, SecondClassIngestMapper.activities(null).size)
        assertEquals(0, SecondClassIngestMapper.activities(JsonObject(emptyMap())).size)
        assertEquals(0, SecondClassIngestMapper.activities(JsonArray(emptyList())).size)
    }

    @Test
    fun `detail 把详情 payload 映射成补全请求`() {
        val payload = Json.parseToJsonElement(
            """
            {
              "id": 100387402,
              "description": "活动正文",
              "signupStartTime": "2026-12-17 09:00:00",
              "signupEndTime": "2026-12-18 18:00:00",
              "realPeriod": 0.50,
              "statusName": "报名中"
            }
            """.trimIndent(),
        )

        val req = SecondClassIngestMapper.detail("100387402", payload)
        assertNotNull(req)
        assertEquals("100387402", req!!.id)
        assertEquals("活动正文", req.description)
        assertEquals("2026-12-17 09:00:00", req.signupStartTime)
        assertEquals("2026-12-18 18:00:00", req.signupEndTime)
        assertEquals("报名中", req.statusName)
        assertEquals(0.5, (req.realPeriod as JsonPrimitive).doubleOrNull)
    }

    @Test
    fun `detail 接受字符串 realPeriod 并在缺失时按 0 兜底`() {
        val withString = Json.parseToJsonElement("{\"id\":1,\"realPeriod\":\"0.25\"}")
        val req1 = SecondClassIngestMapper.detail("1", withString)
        assertNotNull(req1)
        assertEquals(0.25, (req1!!.realPeriod as JsonPrimitive).doubleOrNull)

        val missing = SecondClassIngestMapper.detail("2", Json.parseToJsonElement("{}"))
        assertNotNull(missing)
        assertEquals(0.0, (missing!!.realPeriod as JsonPrimitive).doubleOrNull)
    }

    @Test
    fun `detail 非对象返回 null`() {
        assertNull(SecondClassIngestMapper.detail("1", null))
        assertNull(SecondClassIngestMapper.detail("1", JsonArray(emptyList())))
    }
}
