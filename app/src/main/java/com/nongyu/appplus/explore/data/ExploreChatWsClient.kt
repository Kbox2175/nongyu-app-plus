package com.nongyu.appplus.explore.data

import android.content.Context
import com.nongyu.appplus.net.NetConfig
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.core.UrlBuilder
import com.nongyu.appplus.net.model.ChatMessageDto
import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import kotlin.math.min

internal enum class ChatWsState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
}

internal sealed interface ChatWsEvent {
    data class Message(val conversationId: Long, val message: ChatMessageDto) : ChatWsEvent
    data class Ack(val clientMsgId: String, val message: ChatMessageDto) : ChatWsEvent
    data class Read(val conversationId: Long, val userId: Long, val seq: Long) : ChatWsEvent
    data class Sync(
        val conversationId: Long,
        val messages: List<ChatMessageDto>,
        val hasMore: Boolean,
        val lastSeq: Long,
    ) : ChatWsEvent
    data class Recall(val conversationId: Long, val message: ChatMessageDto) : ChatWsEvent
    data class Error(val code: String, val message: String, val clientMsgId: String) : ChatWsEvent
    data class ConversationChanged(val conversationId: Long, val reason: String) : ChatWsEvent
}

@Serializable
private data class ChatWsClientFrame(
    val type: String,
    val conversationId: Long? = null,
    val kind: String? = null,
    val body: String? = null,
    val attachmentKey: String? = null,
    val clientMsgId: String? = null,
    val seq: Long? = null,
    val sinceSeq: Long? = null,
    val limit: Int? = null,
    val messageId: Long? = null,
)

@Serializable
private data class ChatWsServerFrame(
    val type: String = "",
    val conversationId: Long = 0L,
    val message: ChatMessageDto? = null,
    val messages: List<ChatMessageDto> = emptyList(),
    val hasMore: Boolean = false,
    val lastSeq: Long = 0L,
    val userId: Long = 0L,
    val seq: Long = 0L,
    val reason: String = "",
    val clientMsgId: String = "",
    val code: String = "",
    // 当 type == "error" 时，服务端将错误文案放在 errorFrame.message（string）而非 object；
    // 这里由预解析判断 type 后分流，不混用同字段。
)

@Serializable
private data class ChatWsErrorFrame(
    val type: String = "",
    val code: String = "",
    val message: String = "",
    val clientMsgId: String = "",
)

@Serializable
private data class ChatWsTypePeek(
    val type: String = "",
)

/**
 * 实时聊天 WebSocket 客户端（对齐 `internal/content/chat/ws.go` 与 `bus.go`）。
 *
 * 所有发送文本/图片、标记已读、断线补发（sync）与撤回均走 `/chat/ws` 单通道。
 */
internal class ExploreChatWsClient(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ChatWsState.DISCONNECTED)
    val state: StateFlow<ChatWsState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ChatWsEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<ChatWsEvent> = _events.asSharedFlow()

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var active = false

    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var pingJob: Job? = null

    fun ensureConnected() {
        active = true
        if (_state.value == ChatWsState.DISCONNECTED && reconnectJob == null) {
            openSocket()
        }
    }

    fun disconnect() {
        active = false
        reconnectJob?.cancel()
        reconnectJob = null
        pingJob?.cancel()
        pingJob = null
        webSocket?.close(1000, "client close")
        webSocket = null
        _state.value = ChatWsState.DISCONNECTED
    }

    fun sendText(conversationId: Long, body: String, clientMsgId: String): Boolean =
        sendFrame(
            ChatWsClientFrame(
                type = "send",
                conversationId = conversationId,
                kind = "text",
                body = body,
                clientMsgId = clientMsgId,
            ),
        )

    fun sendImage(conversationId: Long, attachmentKey: String, clientMsgId: String): Boolean =
        sendFrame(
            ChatWsClientFrame(
                type = "send",
                conversationId = conversationId,
                kind = "image",
                attachmentKey = attachmentKey,
                clientMsgId = clientMsgId,
            ),
        )

    fun sendRead(conversationId: Long, seq: Long): Boolean =
        sendFrame(
            ChatWsClientFrame(
                type = "read",
                conversationId = conversationId,
                seq = seq,
            ),
        )

    fun sendSync(conversationId: Long, sinceSeq: Long, limit: Int = 100): Boolean =
        sendFrame(
            ChatWsClientFrame(
                type = "sync",
                conversationId = conversationId,
                sinceSeq = sinceSeq,
                limit = limit,
            ),
        )

    fun sendRecall(conversationId: Long, messageId: Long): Boolean =
        sendFrame(
            ChatWsClientFrame(
                type = "recall",
                conversationId = conversationId,
                messageId = messageId,
            ),
        )

    private fun sendFrame(frame: ChatWsClientFrame): Boolean {
        val ws = webSocket ?: return false
        val json = NetJson.instance.encodeToString(frame)
        return ws.send(json)
    }

    private fun buildWsUrl(): String {
        val normalized = UrlBuilder.normalize(NetConfig.BASE_URL)
        val wsBase = when {
            normalized.startsWith("https://") -> "wss://" + normalized.removePrefix("https://")
            normalized.startsWith("http://") -> "ws://" + normalized.removePrefix("http://")
            else -> normalized
        }
        return "${wsBase}chat/ws"
    }

    private fun openSocket() {
        if (!active) return
        _state.value = ChatWsState.CONNECTING
        val client = NetHolder.sharedOkHttpClient(appContext)
        val request = Request.Builder()
            .url(buildWsUrl())
            .build()

        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    reconnectAttempt = 0
                    _state.value = ChatWsState.CONNECTED
                    startPingLoop()
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleIncoming(text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    handleClosed()
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    handleClosed()
                }
            },
        )
    }

    private fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (active && _state.value == ChatWsState.CONNECTED) {
                delay(25_000L)
                sendFrame(ChatWsClientFrame(type = "ping"))
            }
        }
    }

    private fun handleClosed() {
        pingJob?.cancel()
        pingJob = null
        webSocket = null
        _state.value = ChatWsState.DISCONNECTED
        if (!active) return
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            val delayMs = min(10_000L, 1_000L * (1L shl min(reconnectAttempt, 4)))
            reconnectAttempt++
            delay(delayMs)
            reconnectJob = null
            if (active && _state.value == ChatWsState.DISCONNECTED) {
                openSocket()
            }
        }
    }

    private fun handleIncoming(raw: String) {
        val peek = runCatching { NetJson.instance.decodeFromString<ChatWsTypePeek>(raw) }.getOrNull() ?: return
        if (peek.type == "error") {
            val err = runCatching { NetJson.instance.decodeFromString<ChatWsErrorFrame>(raw) }.getOrNull() ?: return
            _events.tryEmit(ChatWsEvent.Error(err.code, err.message, err.clientMsgId))
            return
        }
        val frame = runCatching { NetJson.instance.decodeFromString<ChatWsServerFrame>(raw) }.getOrNull() ?: return
        when (frame.type) {
            "message" -> frame.message?.let {
                _events.tryEmit(ChatWsEvent.Message(frame.conversationId, it))
            }
            "ack" -> frame.message?.let {
                _events.tryEmit(ChatWsEvent.Ack(frame.clientMsgId, it))
            }
            "read" -> _events.tryEmit(ChatWsEvent.Read(frame.conversationId, frame.userId, frame.seq))
            "sync" -> _events.tryEmit(
                ChatWsEvent.Sync(
                    conversationId = frame.conversationId,
                    messages = frame.messages,
                    hasMore = frame.hasMore,
                    lastSeq = frame.lastSeq,
                ),
            )
            "recall" -> frame.message?.let {
                _events.tryEmit(ChatWsEvent.Recall(frame.conversationId, it))
            }
            "conversation" -> _events.tryEmit(ChatWsEvent.ConversationChanged(frame.conversationId, frame.reason))
        }
    }
}

internal object ExploreChatWsHolder {
    @Volatile
    private var instance: ExploreChatWsClient? = null

    fun get(context: Context): ExploreChatWsClient =
        instance ?: synchronized(this) {
            instance ?: ExploreChatWsClient(context.applicationContext).also { instance = it }
        }
}
