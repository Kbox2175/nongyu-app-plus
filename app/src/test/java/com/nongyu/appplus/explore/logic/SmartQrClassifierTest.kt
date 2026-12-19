package com.nongyu.appplus.explore.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartQrClassifierTest {

    @Test
    fun `classifies nongyu deep link`() {
        val intent = SmartQrClassifier.classify("nongyu://page/second_class")
        assertTrue(intent is SmartQrClassifier.Intent.DeepLink)
        assertEquals("nongyu://page/second_class", (intent as SmartQrClassifier.Intent.DeepLink).uri)
    }

    @Test
    fun `classifies json check-in and check-out qr codes`() {
        val checkIn = SmartQrClassifier.classify("""{"activityId":"12345","qrCodeTimestamp":"1700000000000"}""")
        assertTrue(checkIn is SmartQrClassifier.Intent.SecondClassCheckIn)
        checkIn as SmartQrClassifier.Intent.SecondClassCheckIn
        assertEquals("12345", checkIn.actId)
        assertEquals("1700000000000", checkIn.timestamp)
        assertFalse(checkIn.isSignOutHint)

        val checkOut = SmartQrClassifier.classify("""{"actId":"9988","action":"signOut"}""")
        assertTrue(checkOut is SmartQrClassifier.Intent.SecondClassCheckIn)
        checkOut as SmartQrClassifier.Intent.SecondClassCheckIn
        assertEquals("9988", checkOut.actId)
        assertTrue(checkOut.isSignOutHint)
    }

    @Test
    fun `classifies url query and prefix second-class qr codes`() {
        val urlQr = SmartQrClassifier.classify("https://jk.sicau.edu.cn/act/signInOrOut?activityId=777&qrCodeTimestamp=123456")
        assertTrue(urlQr is SmartQrClassifier.Intent.SecondClassCheckIn)
        urlQr as SmartQrClassifier.Intent.SecondClassCheckIn
        assertEquals("777", urlQr.actId)
        assertEquals("123456", urlQr.timestamp)

        val prefixOut = SmartQrClassifier.classify("signOut:888")
        assertTrue(prefixOut is SmartQrClassifier.Intent.SecondClassCheckIn)
        prefixOut as SmartQrClassifier.Intent.SecondClassCheckIn
        assertEquals("888", prefixOut.actId)
        assertTrue(prefixOut.isSignOutHint)
    }

    @Test
    fun `classifies generic web url and social token`() {
        val web = SmartQrClassifier.classify("https://www.sicau.edu.cn")
        assertTrue(web is SmartQrClassifier.Intent.WebUrl)

        val social = SmartQrClassifier.classify("nq_qr_user_abc123")
        assertTrue(social is SmartQrClassifier.Intent.SocialOrUnknown)
    }
}
