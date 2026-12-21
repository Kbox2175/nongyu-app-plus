package com.nongyu.appplus.explore.data

import android.content.Context
import com.nongyu.appplus.net.model.ChatMessageDto
import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * 聊天记录本地缓存（按账号 + 会话隔离，存应用私有目录 JSON 文件）。
 *
 * 只缓存已确认消息（id > 0），按 seq 排序并保留最近 [MAX_CACHED_MESSAGES] 条；
 * 重新进入会话时先展示缓存，再用服务端最新一页合并更新。
 */
class ChatHistoryCacheStore(context: Context) {

    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "chat_history")

    suspend fun load(userId: Long, conversationId: Long): List<ChatMessageDto> = withContext(Dispatchers.IO) {
        if (userId <= 0L || conversationId <= 0L) return@withContext emptyList()
        val file = fileFor(userId, conversationId)
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val text = file.readText()
            NetJson.instance.decodeFromString(ListSerializer(ChatMessageDto.serializer()), text)
        }.getOrDefault(emptyList())
    }

    suspend fun save(userId: Long, conversationId: Long, messages: List<ChatMessageDto>) =
        withContext(Dispatchers.IO) {
            if (userId <= 0L || conversationId <= 0L) return@withContext
            val clean = messages.asSequence()
                .filter { it.id > 0L }
                .sortedBy { it.seq }
                .distinctBy { it.id }
                .toList()
                .takeLast(MAX_CACHED_MESSAGES)
            if (clean.isEmpty()) return@withContext
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val file = fileFor(userId, conversationId)
                val tmp = File(dir, file.name + ".tmp")
                tmp.writeText(
                    NetJson.instance.encodeToString(ListSerializer(ChatMessageDto.serializer()), clean),
                )
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText())
                    tmp.delete()
                }
            }
        }

    private fun fileFor(userId: Long, conversationId: Long): File =
        File(dir, "u${userId}_c${conversationId}.json")

    private companion object {
        const val MAX_CACHED_MESSAGES = 600
    }
}
