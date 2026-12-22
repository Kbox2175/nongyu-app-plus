package com.nongyu.appplus.school.logic

import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaveLogicTest {

    @Test
    fun parseReportBackWays_splitsAndDeduplicates() {
        assertEquals(listOf(1, 4, 3, 2), LeaveLogic.parseReportBackWays("1,4,3,2,4"))
        assertTrue(LeaveLogic.parseReportBackWays(null).isEmpty())
    }

    @Test
    fun buildApplyPayload_matchesContractShape() {
        val payload = LeaveLogic.buildApplyPayload(
            beginTime = "2026-12-22 08:00:00",
            endTime = "2026-12-22 18:00:00",
            reason = "医院复查",
            isOut = true,
            isLeaveCity = false,
            beginYear = 2026,
            endYear = 2027,
            termNo = 1,
            attachmentGroupUuid = "att-123",
        )
        assertEquals("XS01", payload["handleType"]?.jsonPrimitive?.content)
        val info = payload["leaveInfoReqDto"]!!.jsonObject
        assertEquals(2026, info["beginYear"]?.jsonPrimitive?.int)
        assertEquals(1, info["isOut"]?.jsonPrimitive?.int)
        assertEquals(0, info["isLeaveCity"]?.jsonPrimitive?.int)
        assertEquals("att-123", info["attachmentGroupUuid"]?.jsonPrimitive?.content)
        assertEquals("医院复查", info["leaveReason"]?.jsonPrimitive?.content)
    }

    @Test
    fun buildCancelAndReportBackPayloads_andErrors() {
        assertEquals("u1", LeaveLogic.buildCancelPayload("u1")["uuid"]?.jsonPrimitive?.content)
        val rb = LeaveLogic.buildReportBackPayload("u1", 1, "2026-12-22 18:00:00", "已返校")
        assertEquals(1, rb["reportBackWay"]?.jsonPrimitive?.int)
        assertEquals("已返校", rb["remark"]?.jsonPrimitive?.content)
        assertEquals("时间冲突", LeaveLogic.formatErrorMessage("request_rejected", "时间冲突"))
        assertTrue(LeaveLogic.formatErrorMessage("school_auth_required", null).contains("学校"))
    }
}
