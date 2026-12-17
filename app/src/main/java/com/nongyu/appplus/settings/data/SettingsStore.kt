package com.nongyu.appplus.settings.data

import android.content.Context
import android.content.SharedPreferences
import com.nongyu.appplus.settings.logic.SettingsLinkage
import com.nongyu.appplus.settings.model.AlarmRingtoneOption
import com.nongyu.appplus.settings.model.BrowserUaMode
import com.nongyu.appplus.settings.model.NightMode
import com.nongyu.appplus.settings.model.SettingsSnapshot
import com.nongyu.appplus.settings.model.TimetableAlertMode
import com.nongyu.appplus.settings.model.VibrationFrequency
import com.nongyu.appplus.settings.model.VibrationIntensity

/**
 * 设置项本地持久化存储（`settings/data`）。
 */
class SettingsStore(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun read(): SettingsSnapshot = SettingsLinkage.normalize(
        SettingsSnapshot(
            dayMode = prefs.getBoolean(KEY_DAY_MODE, false),
            showWeekends = prefs.getBoolean(KEY_SHOW_WEEKENDS, true),
            quietRefresh = prefs.getBoolean(KEY_QUIET_REFRESH, false),
            nightMode = NightMode.fromIndex(prefs.getInt(KEY_NIGHT_MODE, NightMode.SYSTEM.index)),
            startupTab = prefs.getInt(KEY_STARTUP_TAB, 0),
            autoCompletePastAttendance = prefs.getBoolean(KEY_AUTO_ATTENDANCE, false),
            notifyBeforeEvent = prefs.getBoolean(KEY_NOTIFY_EVENT, false),
            alertMode = TimetableAlertMode.fromIndex(prefs.getInt(KEY_ALERT_MODE, 0)),
            reminderLeadMinutes = prefs.getInt(KEY_REMINDER_LEAD_MINUTES, 15).coerceIn(1, 60),
            vibrationFrequency = VibrationFrequency.fromIndex(prefs.getInt(KEY_VIBRATION_FREQUENCY, 1)),
            vibrationIntensity = VibrationIntensity.fromIndex(prefs.getInt(KEY_VIBRATION_INTENSITY, 1)),
            ringtoneOption = AlarmRingtoneOption.fromIndex(prefs.getInt(KEY_RINGTONE_OPTION, 0)),
            customRingtoneUri = prefs.getString(KEY_CUSTOM_RINGTONE_URI, "") ?: "",
            ringtoneVolumePercent = prefs.getInt(KEY_RINGTONE_VOLUME, 80).coerceIn(20, 100),
            ringtoneGradualIncrease = prefs.getBoolean(KEY_RINGTONE_GRADUAL, true),
            mutedCourseNames = prefs.getStringSet(KEY_MUTED_COURSES, emptySet())?.toSet() ?: emptySet(),
            syncToSystemCalendar = prefs.getBoolean(KEY_SYNC_SYSTEM_CALENDAR, false),
            lastTimetableSyncMillis = prefs.getLong(KEY_LAST_SYNC_MILLIS, 0L),
            saveWebVpnCredentials = prefs.getBoolean(KEY_SAVE_WEBVPN_CRED, true),
            clearBrowserOnClose = prefs.getBoolean(KEY_CLEAR_BROWSER_ON_CLOSE, false),
            browserUaMode = BrowserUaMode.fromIndex(prefs.getInt(KEY_BROWSER_UA, 0)),
            alwaysUseWebVpnInBrowser = prefs.getBoolean(KEY_ALWAYS_WEBVPN, false),
            disableWebVpn = prefs.getBoolean(KEY_DISABLE_WEBVPN, false),
            useSystemBrowserForPartialOps = prefs.getBoolean(KEY_USE_SYSTEM_BROWSER, false),
            termStartEpochDay = prefs.getLong(KEY_TERM_START_EPOCH_DAY, 0L),
            cardColorPreset = prefs.getInt(KEY_CARD_COLOR_PRESET, 0).coerceIn(0, 5),
            cardCustomColors = parseColorList(prefs.getString(KEY_CARD_CUSTOM_COLORS, null)),
            nonUniformTimeAxis = prefs.getBoolean(KEY_NON_UNIFORM_TIME_AXIS, true),
            activitySignupStartReminder = prefs.getBoolean(KEY_ACT_SIGNUP_START_REMINDER, true),
            activitySignupStartLeadMinutes = prefs.getInt(KEY_ACT_SIGNUP_START_LEAD, 15).coerceIn(5, 120),
            activityNearbyWindowMinutes = prefs.getInt(KEY_ACT_NEARBY_WINDOW, 20).coerceIn(5, 60),
            activitySignupEndReminder = prefs.getBoolean(KEY_ACT_SIGNUP_END_REMINDER, true),
            activitySignupEndLeadMinutes = prefs.getInt(KEY_ACT_SIGNUP_END_LEAD, 60).coerceIn(5, 24 * 60),
            activityScheduleBothSignupTimes = prefs.getBoolean(KEY_ACT_SCHEDULE_BOTH, false),
            activityScheduleConflictWarn = prefs.getBoolean(KEY_ACT_SCHEDULE_CONFLICT, true),
            activityScheduleAutoCleanup = prefs.getBoolean(KEY_ACT_SCHEDULE_CLEANUP, false),
            activityScheduleColorByType = prefs.getBoolean(KEY_ACT_SCHEDULE_COLOR_BY_TYPE, false),
            activityScheduleTitlePrefix = prefs.getBoolean(KEY_ACT_SCHEDULE_TITLE_PREFIX, true),
            activityScheduleNoteActId = prefs.getBoolean(KEY_ACT_SCHEDULE_NOTE_ACT_ID, true),
            activityScheduleDurationMode = prefs.getInt(KEY_ACT_SCHEDULE_DURATION, 0).coerceIn(0, 1),
            activityDefaultSort = prefs.getInt(KEY_ACT_DEFAULT_SORT, 0).coerceIn(0, 2),
            activityRememberFilter = prefs.getBoolean(KEY_ACT_REMEMBER_FILTER, true),
            showPersonalizedAds = prefs.getBoolean(KEY_SHOW_PERSONALIZED_ADS, true),
            userProfilingEnabled = prefs.getBoolean(KEY_USER_PROFILING_ENABLED, true),
        ),
    )

    fun write(snapshot: SettingsSnapshot) {
        val clean = SettingsLinkage.normalize(snapshot)
        prefs.edit()
            .putBoolean(KEY_DAY_MODE, clean.dayMode)
            .putBoolean(KEY_SHOW_WEEKENDS, clean.showWeekends)
            .putBoolean(KEY_QUIET_REFRESH, clean.quietRefresh)
            .putInt(KEY_NIGHT_MODE, clean.nightMode.index)
            .putInt(KEY_STARTUP_TAB, clean.startupTab)
            .putBoolean(KEY_AUTO_ATTENDANCE, clean.autoCompletePastAttendance)
            .putBoolean(KEY_NOTIFY_EVENT, clean.notifyBeforeEvent)
            .putInt(KEY_ALERT_MODE, clean.alertMode.index)
            .putInt(KEY_REMINDER_LEAD_MINUTES, clean.reminderLeadMinutes)
            .putInt(KEY_VIBRATION_FREQUENCY, clean.vibrationFrequency.index)
            .putInt(KEY_VIBRATION_INTENSITY, clean.vibrationIntensity.index)
            .putInt(KEY_RINGTONE_OPTION, clean.ringtoneOption.index)
            .putString(KEY_CUSTOM_RINGTONE_URI, clean.customRingtoneUri)
            .putInt(KEY_RINGTONE_VOLUME, clean.ringtoneVolumePercent)
            .putBoolean(KEY_RINGTONE_GRADUAL, clean.ringtoneGradualIncrease)
            .putStringSet(KEY_MUTED_COURSES, clean.mutedCourseNames.toSet())
            .putBoolean(KEY_SYNC_SYSTEM_CALENDAR, clean.syncToSystemCalendar)
            .putLong(KEY_LAST_SYNC_MILLIS, clean.lastTimetableSyncMillis)
            .putBoolean(KEY_SAVE_WEBVPN_CRED, clean.saveWebVpnCredentials)
            .putBoolean(KEY_CLEAR_BROWSER_ON_CLOSE, clean.clearBrowserOnClose)
            .putInt(KEY_BROWSER_UA, clean.browserUaMode.index)
            .putBoolean(KEY_ALWAYS_WEBVPN, clean.alwaysUseWebVpnInBrowser)
            .putBoolean(KEY_DISABLE_WEBVPN, clean.disableWebVpn)
            .putBoolean(KEY_USE_SYSTEM_BROWSER, clean.useSystemBrowserForPartialOps)
            .putLong(KEY_TERM_START_EPOCH_DAY, clean.termStartEpochDay)
            .putInt(KEY_CARD_COLOR_PRESET, clean.cardColorPreset)
            .putString(KEY_CARD_CUSTOM_COLORS, clean.cardCustomColors.joinToString(",") { it.toString() })
            .putBoolean(KEY_NON_UNIFORM_TIME_AXIS, clean.nonUniformTimeAxis)
            .putBoolean(KEY_ACT_SIGNUP_START_REMINDER, clean.activitySignupStartReminder)
            .putInt(KEY_ACT_SIGNUP_START_LEAD, clean.activitySignupStartLeadMinutes)
            .putInt(KEY_ACT_NEARBY_WINDOW, clean.activityNearbyWindowMinutes)
            .putBoolean(KEY_ACT_SIGNUP_END_REMINDER, clean.activitySignupEndReminder)
            .putInt(KEY_ACT_SIGNUP_END_LEAD, clean.activitySignupEndLeadMinutes)
            .putBoolean(KEY_ACT_SCHEDULE_BOTH, clean.activityScheduleBothSignupTimes)
            .putBoolean(KEY_ACT_SCHEDULE_CONFLICT, clean.activityScheduleConflictWarn)
            .putBoolean(KEY_ACT_SCHEDULE_CLEANUP, clean.activityScheduleAutoCleanup)
            .putBoolean(KEY_ACT_SCHEDULE_COLOR_BY_TYPE, clean.activityScheduleColorByType)
            .putBoolean(KEY_ACT_SCHEDULE_TITLE_PREFIX, clean.activityScheduleTitlePrefix)
            .putBoolean(KEY_ACT_SCHEDULE_NOTE_ACT_ID, clean.activityScheduleNoteActId)
            .putInt(KEY_ACT_SCHEDULE_DURATION, clean.activityScheduleDurationMode)
            .putInt(KEY_ACT_DEFAULT_SORT, clean.activityDefaultSort)
            .putBoolean(KEY_ACT_REMEMBER_FILTER, clean.activityRememberFilter)
            .putBoolean(KEY_SHOW_PERSONALIZED_ADS, clean.showPersonalizedAds)
            .putBoolean(KEY_USER_PROFILING_ENABLED, clean.userProfilingEnabled)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = "nongyu_settings"
        const val KEY_DAY_MODE = "timetable.dayWeekView"
        const val KEY_SHOW_WEEKENDS = "timetable.showWeekends"
        const val KEY_QUIET_REFRESH = "timetable.quietRefresh"
        const val KEY_NIGHT_MODE = "appearance.nightMode"
        const val KEY_STARTUP_TAB = "app.startupTab"
        const val KEY_AUTO_ATTENDANCE = "timetable.autoAttendance"
        const val KEY_NOTIFY_EVENT = "timetable.notifyEvent"
        const val KEY_ALERT_MODE = "timetable.alertMode"
        const val KEY_REMINDER_LEAD_MINUTES = "timetable.reminderLeadMinutes"
        const val KEY_VIBRATION_FREQUENCY = "timetable.vibrationFrequency"
        const val KEY_VIBRATION_INTENSITY = "timetable.vibrationIntensity"
        const val KEY_RINGTONE_OPTION = "timetable.ringtoneOption"
        const val KEY_CUSTOM_RINGTONE_URI = "timetable.customRingtoneUri"
        const val KEY_RINGTONE_VOLUME = "timetable.ringtoneVolume"
        const val KEY_RINGTONE_GRADUAL = "timetable.ringtoneGradual"
        const val KEY_MUTED_COURSES = "timetable.mutedCourses"
        const val KEY_SYNC_SYSTEM_CALENDAR = "timetable.syncSystemCalendar"
        const val KEY_LAST_SYNC_MILLIS = "timetable.lastSyncMillis"
        const val KEY_SAVE_WEBVPN_CRED = "browser.saveWebVpnCred"
        const val KEY_CLEAR_BROWSER_ON_CLOSE = "browser.clearOnClose"
        const val KEY_BROWSER_UA = "browser.uaMode"
        const val KEY_ALWAYS_WEBVPN = "browser.alwaysWebVpn"
        const val KEY_DISABLE_WEBVPN = "browser.disableWebVpn"
        const val KEY_USE_SYSTEM_BROWSER = "browser.useSystemBrowser"
        const val KEY_TERM_START_EPOCH_DAY = "timetable.termStartEpochDay"
        const val KEY_CARD_COLOR_PRESET = "timetable.cardColorPreset"
        const val KEY_CARD_CUSTOM_COLORS = "timetable.cardCustomColors"
        const val KEY_NON_UNIFORM_TIME_AXIS = "timetable.nonUniformTimeAxis"

        private fun parseColorList(raw: String?): List<Long> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split(",").mapNotNull { it.trim().toLongOrNull() }
        }

        // 活动（第二课堂）设置
        const val KEY_ACT_SIGNUP_START_REMINDER = "activity.signupStartReminder"
        const val KEY_ACT_SIGNUP_START_LEAD = "activity.signupStartLeadMinutes"
        const val KEY_ACT_NEARBY_WINDOW = "activity.nearbyWindowMinutes"
        const val KEY_ACT_SIGNUP_END_REMINDER = "activity.signupEndReminder"
        const val KEY_ACT_SIGNUP_END_LEAD = "activity.signupEndLeadMinutes"
        const val KEY_ACT_SCHEDULE_BOTH = "activity.scheduleBothSignupTimes"
        const val KEY_ACT_SCHEDULE_CONFLICT = "activity.scheduleConflictWarn"
        const val KEY_ACT_SCHEDULE_CLEANUP = "activity.scheduleAutoCleanup"
        const val KEY_ACT_SCHEDULE_COLOR_BY_TYPE = "activity.scheduleColorByType"
        const val KEY_ACT_SCHEDULE_TITLE_PREFIX = "activity.scheduleTitlePrefix"
        const val KEY_ACT_SCHEDULE_NOTE_ACT_ID = "activity.scheduleNoteActId"
        const val KEY_ACT_SCHEDULE_DURATION = "activity.scheduleDurationMode"
        const val KEY_ACT_DEFAULT_SORT = "activity.defaultSort"
        const val KEY_ACT_REMEMBER_FILTER = "activity.rememberFilter"
        const val KEY_SHOW_PERSONALIZED_ADS = "activity.showPersonalizedAds"
        const val KEY_USER_PROFILING_ENABLED = "activity.userProfilingEnabled"
    }
}
