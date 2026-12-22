package com.nongyu.appplus.school.logic

import com.nongyu.appplus.net.model.SignTaskDto
import com.nongyu.appplus.net.model.SignTaskLocationDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReturnCheckinLogicTest {

    @Test
    fun actionOf_matchesSpecRules() {
        val checkIn = SignTaskDto(uuid = "u1", state = "NO", isBackSign = false, backState = "CANNOT")
        val checkOut = SignTaskDto(uuid = "u2", state = "YES", isBackSign = true, backState = "NO")
        val done = SignTaskDto(uuid = "u3", state = "YES", isBackSign = false, backState = "CANNOT")

        assertEquals(ReturnCheckinAction.CHECK_IN, ReturnCheckinLogic.actionOf(checkIn))
        assertEquals(ReturnCheckinAction.CHECK_OUT, ReturnCheckinLogic.actionOf(checkOut))
        assertEquals(ReturnCheckinAction.DETAIL, ReturnCheckinLogic.actionOf(done))
    }

    @Test
    fun matchLocation_detectsInRangeAndOutOfRange() {
        val yaan = SignTaskLocationDto(
            taskLocationUuid = "loc-yaan",
            locationName = "雅安校区",
            latitude = "29.977959",
            longitude = "102.994811",
            rangeDistance = 1000.0,
        )
        val inside = ReturnCheckinLogic.matchLocation(29.9780, 102.9950, listOf(yaan))
        assertEquals(0, inside.signInOutRange)
        assertEquals("loc-yaan", inside.location?.taskLocationUuid)

        val outside = ReturnCheckinLogic.matchLocation(30.71, 103.86, listOf(yaan))
        assertEquals(1, outside.signInOutRange)
        assertTrue(outside.distanceMeters > 1000.0)
    }

    @Test
    fun buildSignInRequest_usesExactFieldNamesForCheckInAndCheckOut() {
        val task = SignTaskDto(uuid = "task-1", taskBatchUuid = "batch-1", state = "NO")
        val match = MatchedCheckinLocation(
            location = SignTaskLocationDto(taskLocationUuid = "loc-1"),
            distanceMeters = 50.0,
            signInOutRange = 0,
        )

        val inReq = ReturnCheckinLogic.buildSignInRequest(
            task = task,
            action = ReturnCheckinAction.CHECK_IN,
            method = "PHOTO_LOCATION",
            latitude = 29.9779,
            longitude = 102.9948,
            matched = match,
            attachmentGroupId = "att-1",
        )
        assertEquals("PHOTO_LOCATION", inReq.signInType)
        assertEquals("loc-1", inReq.taskLocationUuid)
        assertEquals("att-1", inReq.attachmentUuid)
        assertNull(inReq.signInBackType)
        assertNull(inReq.taskLocationBackUuidBack)

        val outReq = ReturnCheckinLogic.buildSignInRequest(
            task = task,
            action = ReturnCheckinAction.CHECK_OUT,
            method = "LOCATION",
            latitude = 29.9779,
            longitude = 102.9948,
            matched = match,
        )
        assertEquals("LOCATION", outReq.signInBackType)
        assertEquals("loc-1", outReq.taskLocationBackUuidBack)
        assertEquals(0, outReq.signInOutRange)
        assertNull(outReq.signInType)
    }

    @Test
    fun formatErrorMessage_mapsKnownCodes() {
        assertTrue(ReturnCheckinLogic.formatErrorMessage("school_auth_required", null).contains("学校"))
        assertEquals("不在签到范围内", ReturnCheckinLogic.formatErrorMessage("sign_rejected", "不在签到范围内"))
        assertTrue(ReturnCheckinLogic.formatErrorMessage("payload_too_large", null).contains("10 MiB"))
    }
}
