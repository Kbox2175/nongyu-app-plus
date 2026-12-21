package com.nongyu.appplus.explore.model

/**
 * 聊天消息在 UI 列表里的展示模型（纯数据，无 Android / Compose 依赖）。
 *
 * - [key] 是 LazyColumn 的唯一 key；确认消息用 `msg_<id>_<seq>`，本地待确认用 `pending_<clientMsgId>`；
 * - [clientMsgId] 用于把服务端广播的 message 事件 / ack 与本地 pending 条目对上。
 */
data class ChatUiMessage(
    val key: String,
    val id: Long,
    val seq: Long,
    val senderId: Long,
    val kind: String,
    val body: String,
    val attachmentUrl: String = "",
    val recalled: Boolean,
    val createdAt: String,
    val clientMsgId: String = "",
    val pending: Boolean = false,
    val failed: Boolean = false,
)
