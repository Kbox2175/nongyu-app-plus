package com.nongyu.appplus.shell.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageNavigationTest {

    @Test
    fun `parses tabs, timetable setting, profile subpages, and dialogs`() {
        assertEquals(ParsedPageTarget.Tab(0), PageNavigationParser.parse(AppPageId.ALL))
        assertEquals(ParsedPageTarget.Tab(1), PageNavigationParser.parse(AppPageId.TIMETABLE))
        assertEquals(ParsedPageTarget.Tab(2), PageNavigationParser.parse(AppPageId.EXPLORE))
        assertEquals(
            ParsedPageTarget.TimetableSettings("timetable"),
            PageNavigationParser.parse(AppPageId.TIMETABLE_SETTING),
        )
        assertEquals(
            ParsedPageTarget.ProfilePage(AppPageId.PROFILE_ABOUT_HISTORY),
            PageNavigationParser.parse(AppPageId.PROFILE_ABOUT_HISTORY),
        )
        assertEquals(
            ParsedPageTarget.SecondClassPage(AppPageId.SECOND_CLASS),
            PageNavigationParser.parse(AppPageId.SECOND_CLASS),
        )
        assertEquals(
            ParsedPageTarget.SecondClassPage(AppPageId.secondClassActivityDetail("88231")),
            PageNavigationParser.parse("second_class:detail:88231"),
        )
        assertEquals(
            ParsedPageTarget.GlobalDialog(AppPageId.DIALOG_UPDATE),
            PageNavigationParser.parse("profile:about:intro@dialog:update"),
        )
        assertEquals(
            ParsedPageTarget.Guide("timetable_intro", hostPage = null),
            PageNavigationParser.parse(AppPageId.guide("timetable_intro")),
        )
        assertEquals(
            ParsedPageTarget.Guide("timetable_intro", hostPage = AppPageId.TIMETABLE),
            PageNavigationParser.parse("timetable@guide:timetable_intro"),
        )
        assertNull(PageNavigationParser.parse("unknown_page"))
    }
}
