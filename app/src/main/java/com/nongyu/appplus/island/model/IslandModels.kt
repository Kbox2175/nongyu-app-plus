package com.nongyu.appplus.island.model

/** 农屿 3D 星球视角模式（纯 Kotlin，无 Android 依赖）。 */
enum class IslandCameraMode {
    /** 状态 1：外部浮岛上帝视角（可环绕拖拽、点击地标）。 */
    GOD_VIEW,

    /** 状态 2：岛内第三人称漫游视角。 */
    THIRD_PERSON,
}

/** 星球地标节点（对应 5 个核心校园域）。 */
data class IslandPoi(
    val id: String,
    val label: String,
    val fullLabel: String,
    val badge: String,
    val targetPage: String,
    val x: Float,
    val y: Float,
    val z: Float,
)

object IslandPoiCatalog {
    val entries: List<IslandPoi> = listOf(
        IslandPoi("wheat", "课表", "今日课表 · 麦田风车", "麦", "timetable", -2.4f, 0.8f, 1.4f),
        IslandPoi("plaza", "探索", "校园广场 · 探索动态", "广", "explore", 0.0f, 0.9f, 2.2f),
        IslandPoi("ginkgo", "校园", "银杏林 · 学习平台", "学", "learning_platform", 2.4f, 1.0f, 0.9f),
        IslandPoi("hall", "二课", "二课礼堂 · 活动学分", "二", "second_class", 1.7f, 1.1f, -2.0f),
        IslandPoi("cottage", "我的", "个人小屋 · 我的农屿", "我", "profile", -1.9f, 0.9f, -1.8f),
    )
}
