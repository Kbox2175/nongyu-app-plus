package com.nongyu.appplus.guide.data

import android.content.Context

/**
 * 本地持久化记录各 `guideKey` 已经看过/跳过的版本号。
 */
class GuideSeenStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("nongyu_guide_seen", Context.MODE_PRIVATE)

    fun seenVersionOf(guideKey: String): Int? {
        val k = keyOf(guideKey)
        if (!prefs.contains(k)) return null
        return prefs.getInt(k, 0)
    }

    fun markSeen(guideKey: String, version: Int) {
        prefs.edit().putInt(keyOf(guideKey), version).apply()
    }

    fun clear(guideKey: String) {
        prefs.edit().remove(keyOf(guideKey)).apply()
    }

    private fun keyOf(guideKey: String): String = "seen_v_${guideKey.trim()}"
}
