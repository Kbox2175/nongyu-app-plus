package com.nongyu.appplus.school.logic

import com.nongyu.appplus.net.model.FileQueryResourceDto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class FileQueryLogicTest {

    @Test
    fun sortResources_ordersBySortAscending() {
        val list = listOf(
            FileQueryResourceDto(uuid = "p3", sort = 2),
            FileQueryResourceDto(uuid = "p1", sort = 0),
            FileQueryResourceDto(uuid = "p2", sort = 1),
        )
        assertEquals(listOf("p1", "p2", "p3"), FileQueryLogic.sortResources(list).map { it.uuid })
    }

    @Test
    fun decodeDataUrl_decodesBase64AndRejectsEmpty() {
        val raw = byteArrayOf(1, 2, 3, 4)
        val encoded = Base64.getEncoder().encodeToString(raw)
        assertArrayEquals(raw, FileQueryLogic.decodeDataUrl("data:image/png;base64,$encoded"))
        assertNull(FileQueryLogic.decodeDataUrl(""))
        assertNull(FileQueryLogic.decodeDataUrl("data:image/png;base64,"))
    }

    @Test
    fun formatFileSize_andStripHtml_workAsExpected() {
        assertEquals("72 KB", FileQueryLogic.formatFileSize(73728))
        assertEquals("1.5 MB", FileQueryLogic.formatFileSize(1572864))
        assertEquals("第一行\n第二行", FileQueryLogic.stripSimpleHtml("<p>第一行<br/>第二行</p>"))
        assertTrue(FileQueryLogic.formatErrorMessage("school_auth_required", null).contains("学校"))
    }
}
