package com.nongyu.appplus.explore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.UserAvatar
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.ChatConversationDto
import com.nongyu.appplus.net.model.MessageDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun Modifier.exploreStaggeredFadeUp(
    enabled: Boolean,
    index: Int,
): Modifier = if (!enabled) {
    this
} else {
    composed {
        val alpha = remember { Animatable(0f) }
        val offsetY = remember { Animatable(36f) }
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(index * 55L)
            launch { alpha.animateTo(1f, tween(260)) }
            launch { offsetY.animateTo(0f, tween(260)) }
        }
        this.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value
        }
    }
}

@Composable
internal fun ExploreMeMessagesSheet(
    uiScale: Float,
    isNight: Boolean,
    animateStagger: Boolean = false,
    onUnreadChanged: (Int) -> Unit,
    onSwitchToFriends: ((viaSwipe: Boolean) -> Unit)? = null,
    onOpenConversation: ((ChatLaunchTarget) -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors

    val bg = if (isNight) Color(0xFF0E1412) else Color(0xFFF4F7F5)
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand
    val purpleColor = if (isNight) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    val blueColor = if (isNight) Color(0xFF60A5FA) else Color(0xFF2463EB)
    val dangerColor = if (isNight) Color(0xFFF87171) else Color(0xFFDC2626)

    var activeTab by remember { mutableIntStateOf(0) } // 0 = 最近会话, 1 = 站内通知
    var conversations by remember { mutableStateOf<List<ChatConversationDto>>(emptyList()) }
    var peerNames by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var isLoadingConvs by remember { mutableStateOf(true) }

    var messages by remember { mutableStateOf<List<MessageDto>>(emptyList()) }
    var unreadCount by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val api = NetHolder.messages(context)
            val social = NetHolder.social(context)
            val convResp = runCatching { social.listConversations(limit = 100) }.getOrNull()
            val listResp = runCatching { api.list(limit = 50) }.getOrNull()
            val countResp = runCatching { api.unreadCount() }.getOrNull()

            val convItems = if (convResp?.isSuccessful == true) convResp.body()?.items.orEmpty() else emptyList()
            val directPeerIds = convItems.filter { it.type == "direct" && it.peerId > 0L }
                .map { it.peerId }.distinct()
            val resolvedPeers = mutableMapOf<Long, String>()
            directPeerIds.forEach { pid ->
                val pResp = runCatching { social.getUserPublicProfile(pid) }.getOrNull()
                val nick = pResp?.body()?.nickname?.trim().orEmpty()
                if (nick.isNotEmpty()) resolvedPeers[pid] = nick
            }

            withContext(Dispatchers.Main) {
                conversations = convItems
                peerNames = resolvedPeers
                isLoadingConvs = false

                if (listResp?.isSuccessful == true) {
                    val items = listResp.body()?.items.orEmpty()
                    messages = items
                    val count = if (countResp?.isSuccessful == true) {
                        countResp.body()?.count ?: items.count { it.readAt.isNullOrBlank() }
                    } else {
                        items.count { it.readAt.isNullOrBlank() }
                    }
                    unreadCount = count
                    onUnreadChanged(count)
                    errorMessage = null
                } else {
                    errorMessage = "暂时无法加载站内信息"
                }
                isLoading = false
            }
        }
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .pointerInput(onSwitchToFriends) {
                var totalDx = 0f
                var triggered = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        totalDx = 0f
                        triggered = false
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        totalDx += dragAmount
                        if (!triggered && totalDx > 110f) {
                            triggered = true
                            onSwitchToFriends?.invoke(true)
                        }
                    },
                )
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部栏
            Row(
                modifier = Modifier
                    .exploreStaggeredFadeUp(animateStagger, 0)
                    .fillMaxWidth()
                    .background(cardBg)
                    .border(1.dp, cardBorder)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_me_back),
                        contentDescription = "返回",
                        tint = titleColor,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Text(
                    text = "信息",
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                if (unreadCount > 0) {
                    Text(
                        text = "全部已读",
                        color = accent,
                        fontSize = (12.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.12f))
                            .clickable {
                                scope.launch(Dispatchers.IO) {
                                    val ok = runCatching {
                                        NetHolder.messages(context).markAllRead().isSuccessful
                                    }.getOrDefault(false)
                                    withContext(Dispatchers.Main) {
                                        if (ok) {
                                            messages = messages.map {
                                                if (it.readAt.isNullOrBlank()) it.copy(readAt = "read") else it
                                            }
                                            unreadCount = 0
                                            onUnreadChanged(0)
                                            showTextToast(context, "已全部标为已读", uiScale = uiScale)
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
                if (onSwitchToFriends != null) {
                    // 右侧单按钮切换：当前为「信息」，显示 XML 矢量图「朋友」按钮
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(cardSoftBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable { onSwitchToFriends.invoke(false) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_me_friends),
                            contentDescription = "切换到朋友",
                            tint = titleColor,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }

            // 分段切换：最近会话 / 站内通知
            val chatUnreadTotal = conversations.sumOf { it.unread }.toInt()
            Row(
                modifier = Modifier
                    .exploreStaggeredFadeUp(animateStagger, 1)
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "最近会话" + if (chatUnreadTotal > 0) " ($chatUnreadTotal)" else "",
                    "站内通知" + if (unreadCount > 0) " ($unreadCount)" else "",
                ).forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accent.copy(alpha = 0.12f) else cardBg)
                            .border(
                                1.dp,
                                if (selected) accent else cardBorder,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { activeTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) accent else subColor,
                            fontSize = (13f * uiScale).sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .exploreStaggeredFadeUp(animateStagger, 2)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (activeTab == 0) {
                    when {
                        isLoadingConvs -> {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "加载会话中...",
                                    color = subColor,
                                    fontSize = (13f * uiScale).sp,
                                )
                            }
                        }
                        conversations.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "暂无最近会话，去「朋友」页发起聊天吧",
                                    color = subColor,
                                    fontSize = (13f * uiScale).sp,
                                )
                            }
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp)),
                            ) {
                                conversations.forEachIndexed { idx, conv ->
                                    val isGroup = conv.type == "group"
                                    val convTitle = if (isGroup) {
                                        conv.title.ifBlank { "群聊 ${conv.id}" }
                                    } else {
                                        peerNames[conv.peerId]
                                            ?: conv.title.ifBlank { "用户 ${conv.peerId}" }
                                    }
                                    val lastPreview = conv.lastMessage?.let { lm ->
                                        if (lm.kind == "image") "[图片]" else lm.body
                                    }.orEmpty()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onOpenConversation?.invoke(
                                                    ChatLaunchTarget(
                                                        conversationId = conv.id,
                                                        peerUserId = conv.peerId.takeIf { it > 0L },
                                                        initialTitle = convTitle,
                                                        isGroup = isGroup,
                                                    ),
                                                )
                                            }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        if (isGroup) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(11.dp))
                                                    .background(purpleColor.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = convTitle.firstOrNull()?.toString() ?: "群",
                                                    color = purpleColor,
                                                    fontSize = (14f * uiScale).sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        } else {
                                            UserAvatar(
                                                avatarUrl = null,
                                                userId = conv.peerId,
                                                clickAble = false,
                                                size = 40.dp,
                                                containerColor = accent.copy(alpha = 0.16f),
                                                contentColor = accent,
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = convTitle,
                                                    color = titleColor,
                                                    fontSize = (14f * uiScale).sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (isGroup) {
                                                    Text(
                                                        text = "群聊",
                                                        color = purpleColor,
                                                        fontSize = (10f * uiScale).sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(purpleColor.copy(alpha = 0.14f))
                                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                            if (lastPreview.isNotBlank()) {
                                                Text(
                                                    text = lastPreview,
                                                    color = subColor,
                                                    fontSize = (12f * uiScale).sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (conv.unread > 0L) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(dangerColor)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = if (conv.unread > 99) "99+" else conv.unread.toString(),
                                                    color = Color.White,
                                                    fontSize = (10.5f * uiScale).sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                    if (idx != conversations.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 64.dp, end = 14.dp)
                                                .height(0.8.dp)
                                                .background(cardBorder.copy(alpha = 0.6f)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "加载信息中...",
                                color = subColor,
                                fontSize = (13f * uiScale).sp,
                            )
                        }
                    }
                    errorMessage != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = subColor,
                                fontSize = (13f * uiScale).sp,
                            )
                        }
                    }
                    messages.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "暂无站内信息",
                                color = subColor,
                                fontSize = (13f * uiScale).sp,
                            )
                        }
                    }
                    else -> {
                        messages.forEach { msg ->
                            val isUnread = msg.readAt.isNullOrBlank()
                            val msgId = msg.id ?: 0L
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        if (isUnread) blueColor.copy(alpha = 0.45f) else cardBorder,
                                        RoundedCornerShape(16.dp),
                                    )
                                    .clickable {
                                        if (isUnread && msgId > 0L) {
                                            scope.launch(Dispatchers.IO) {
                                                val ok = runCatching {
                                                    NetHolder.messages(context).markRead(msgId).isSuccessful
                                                }.getOrDefault(false)
                                                if (ok) {
                                                    withContext(Dispatchers.Main) {
                                                        messages = messages.map {
                                                            if (it.id == msgId) it.copy(readAt = "read") else it
                                                        }
                                                        val nextUnread = (unreadCount - 1).coerceAtLeast(0)
                                                        unreadCount = nextUnread
                                                        onUnreadChanged(nextUnread)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    if (isUnread) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(dangerColor),
                                        )
                                    }
                                    Text(
                                        text = msg.title?.ifBlank { "系统信息" }.orEmpty().ifBlank { "系统信息" },
                                        color = titleColor,
                                        fontSize = (13.5f * uiScale).sp,
                                        fontWeight = if (isUnread) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (msgId > 0L) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_composer_close),
                                            contentDescription = "删除消息",
                                            tint = subColor,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable {
                                                    scope.launch(Dispatchers.IO) {
                                                        val ok = runCatching {
                                                            NetHolder.messages(context).delete(msgId).isSuccessful
                                                        }.getOrDefault(false)
                                                        if (ok) {
                                                            withContext(Dispatchers.Main) {
                                                                messages = messages.filterNot { it.id == msgId }
                                                                if (isUnread) {
                                                                    val nextUnread = (unreadCount - 1).coerceAtLeast(0)
                                                                    unreadCount = nextUnread
                                                                    onUnreadChanged(nextUnread)
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                        )
                                    }
                                }
                                if (!msg.body.isNullOrBlank()) {
                                    Text(
                                        text = msg.body.trim(),
                                        color = subColor,
                                        fontSize = (12f * uiScale).sp,
                                        lineHeight = (17f * uiScale).sp,
                                    )
                                }
                                Spacer(Modifier.height(1.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = msg.sourceDomain?.takeIf { it.isNotBlank() }
                                            ?: msg.kind?.takeIf { it.isNotBlank() }
                                            ?: "站内信",
                                        color = accent,
                                        fontSize = (10.5f * uiScale).sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = msg.createdAt.orEmpty().take(16).replace("T", " "),
                                        color = subColor.copy(alpha = 0.8f),
                                        fontSize = (10.5f * uiScale).sp,
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
