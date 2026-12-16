package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.SettingsSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 活动设置分区（条目是否齐全、默认值、跳转说明）回归测试。 */
class ActivitySettingsTest {

    private val section = ActivitySettings.build(SettingsSnapshot())

    private fun keys() = section.entries.map { it.key.name }

    @Test
    fun `活动设置分区包含全部已选条目与分组`() {
        val k = keys()
        listOf(
            ActivitySettings.Keys.GroupSecondClass.name,
            ActivitySettings.Keys.PuLogin.name,
            ActivitySettings.Keys.SignupStartReminder.name,
            ActivitySettings.Keys.SignupStartLead.name,
            ActivitySettings.Keys.NearbyWindow.name,
            ActivitySettings.Keys.SignupEndReminder.name,
            ActivitySettings.Keys.SignupEndLead.name,
            ActivitySettings.Keys.GoTimetableReminder.name,
            ActivitySettings.Keys.ScheduleBoth.name,
            ActivitySettings.Keys.ScheduleConflictWarn.name,
            ActivitySettings.Keys.ScheduleAutoCleanup.name,
            ActivitySettings.Keys.ScheduleColorByType.name,
            ActivitySettings.Keys.ScheduleTitlePrefix.name,
            ActivitySettings.Keys.ScheduleNoteActId.name,
            ActivitySettings.Keys.ScheduleDuration.name,
            ActivitySettings.Keys.GoCustomSchedules.name,
            ActivitySettings.Keys.DefaultSort.name,
            ActivitySettings.Keys.RememberFilter.name,
            ActivitySettings.Keys.ShowPersonalizedAds.name,
            ActivitySettings.Keys.UserProfiling.name,
            ActivitySettings.Keys.GoPermissionChecker.name,
            ActivitySettings.Keys.RefreshSecondClass.name,
            ActivitySettings.Keys.Feedback.name,
        ).forEach { assertTrue("缺少活动设置条目 $it", k.contains(it)) }
    }

    @Test
    fun `默认值符合约定`() {
        assertTrue(section.entries.any {
            it.key == ActivitySettings.Keys.SignupStartReminder && (it as? com.nongyu.appplus.settings.model.SettingsSwitchEntry)?.isOn == true
        })
        // 默认提前量 15 分钟 → 选项列表第 3 个
        val lead = section.entries.first { it.key == ActivitySettings.Keys.SignupStartLead }
            as com.nongyu.appplus.settings.model.SettingsChoiceEntry
        assertEquals(2, lead.selectedIndex)
        assertEquals("15 分钟", lead.options[lead.selectedIndex])

        val nearby = section.entries.first { it.key == ActivitySettings.Keys.NearbyWindow }
            as com.nongyu.appplus.settings.model.SettingsChoiceEntry
        assertEquals("20 分钟", nearby.options[nearby.selectedIndex])

        // 个性化广告与用户画像默认开
        assertTrue(section.entries.any {
            it.key == ActivitySettings.Keys.ShowPersonalizedAds && (it as? com.nongyu.appplus.settings.model.SettingsSwitchEntry)?.isOn == true
        })
        assertTrue(section.entries.any {
            it.key == ActivitySettings.Keys.UserProfiling && (it as? com.nongyu.appplus.settings.model.SettingsSwitchEntry)?.isOn == true
        })
    }

    @Test
    fun `关闭个性化广告时 snapshot 为 false 且不会消失`() {
        val off = ActivitySettings.build(SettingsSnapshot(showPersonalizedAds = false, userProfilingEnabled = false))
        assertFalse(off.entries.isEmpty())
        assertTrue(off.entries.any {
            it.key == ActivitySettings.Keys.ShowPersonalizedAds && (it as? com.nongyu.appplus.settings.model.SettingsSwitchEntry)?.isOn == false
        })
        assertTrue(off.entries.any {
            it.key == ActivitySettings.Keys.UserProfiling && (it as? com.nongyu.appplus.settings.model.SettingsSwitchEntry)?.isOn == false
        })
    }
}
