package com.nongyu.appplus.school.logic

import com.nongyu.appplus.net.model.DayBoarderBatchDto
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DayBoarderLogicTest {

    @Test
    fun isBatchOpen_checksCanApplyState() {
        assertTrue(DayBoarderLogic.isBatchOpen(DayBoarderBatchDto(batchApplyState = "CAN_APPLY")))
        assertFalse(DayBoarderLogic.isBatchOpen(DayBoarderBatchDto(batchApplyState = "CLOSED")))
        assertFalse(DayBoarderLogic.isBatchOpen(null))
    }

    @Test
    fun buildApplyPayload_matchesContractFields() {
        val payload = DayBoarderLogic.buildApplyPayload(
            applyType = 2,
            batchUuid = "batch-1",
            flowBranchNo = 1,
            beginDate = "2026-10-01",
            endDate = "2026-12-22",
            roomManagerName = "王房东",
            roomManagerTel = "13800000000",
            address = "雅安市雨城区",
            guardianName = "李监护",
            guardianTel = "13900000000",
            applicationDate = "2026-12-22",
            attachmentGroupUuid = "att-1",
        )
        assertEquals(2, payload["applyType"]?.jsonPrimitive?.int)
        assertEquals("batch-1", payload["batchUuid"]?.jsonPrimitive?.content)
        assertEquals("2026-10-01~2026-12-22", payload["beginAndEndDate"]?.jsonPrimitive?.content)
        assertEquals("att-1", payload["attachmentGroupUuid"]?.jsonPrimitive?.content)
    }

    @Test
    fun formatErrorMessage_mapsKnownCodes() {
        assertTrue(DayBoarderLogic.formatErrorMessage("school_auth_required", null).contains("学校"))
        assertEquals("批次已截止", DayBoarderLogic.formatErrorMessage("request_rejected", "批次已截止"))
        assertEquals("走读", DayBoarderLogic.applyTypeLabel(2))
    }
}
