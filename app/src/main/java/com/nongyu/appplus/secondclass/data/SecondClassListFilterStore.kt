package com.nongyu.appplus.secondclass.data

import android.content.Context
import android.content.SharedPreferences

/**
 * 「记住上次筛选条件」的本地存储（活动列表的搜索词 + 类别筛选）。
 *
 * 仅当设置 `activityRememberFilter` 开启时由列表页读写；该开关关闭时不读旧值、
 * 并清掉已保存值，避免下次重新开启时恢复过期筛选。
 */
class SecondClassListFilterStore(context: Context) {

    data class SavedFilter(
        val query: String = "",
        val selectedType: String? = null,
    )

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SavedFilter = SavedFilter(
        query = prefs.getString(KEY_QUERY, "") ?: "",
        selectedType = prefs.getString(KEY_TYPE, null)?.takeIf { it.isNotBlank() },
    )

    fun save(query: String, selectedType: String?) {
        prefs.edit()
            .putString(KEY_QUERY, query)
            .putString(KEY_TYPE, selectedType)
            .apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_QUERY).remove(KEY_TYPE).apply()
    }

    private companion object {
        const val PREFS_NAME = "nongyu_secondclass_list_filter"
        const val KEY_QUERY = "filter_query"
        const val KEY_TYPE = "filter_type"
    }
}
