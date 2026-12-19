package com.nongyu.appplus.secondclass.ui

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.model.SecondClassDataType
import com.nongyu.appplus.net.model.SecondClassH5EntryDto
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.secondclass.data.PuLoginDialogScheduler
import com.nongyu.appplus.secondclass.data.PuLoginTrigger
import com.nongyu.appplus.secondclass.data.SecondClassCacheRepository
import com.nongyu.appplus.secondclass.data.SecondClassSessionRepository
import com.nongyu.appplus.secondclass.data.SecondClassWriteRepository
import com.nongyu.appplus.secondclass.logic.SecondClassActionCatalog
import com.nongyu.appplus.secondclass.logic.SecondClassFeatureStatus
import com.nongyu.appplus.secondclass.logic.SecondClassWriteGateway
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Composable
fun SecondClassCreditsScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sessionRepo = remember(context) { SecondClassSessionRepository(context) }
    val cacheRepo = remember(context) { SecondClassCacheRepository.from(context) }

    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var loading by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<Map<SecondClassDataType, SecondClassCacheRepository.Loaded>>(emptyMap()) }

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        loading = true
        val held = sessionRepo.isHeld()
        if (!held) PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
        val targets = listOf(
            SecondClassDataType.SECOND_CLASS_CREDIT to emptyMap(),
            SecondClassDataType.RANKING to emptyMap(),
            SecondClassDataType.CREDIT_RECORD_DETAIL to emptyMap(),
            SecondClassDataType.PER_INTEGRATE_DETAIL to emptyMap(),
            SecondClassDataType.APPLY_CREDIT to mapOf("page" to "1"),
        )
        results = coroutineScope {
            targets.map { (type, params) ->
                async<Pair<SecondClassDataType, SecondClassCacheRepository.Loaded>> {
                    type to cacheRepo.load(type, held, params)
                }
            }.associate { it.await() }
        }
        loading = false
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "学分与综测",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = if (loading) "加载中..." else "刷新数据",
                    color = accent,
                    fontSize = (12.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.12f))
                        .clickable(enabled = !loading) { refreshTick++ }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            SecondClassDataCard(
                title = "学期学时总览",
                loaded = results[SecondClassDataType.SECOND_CLASS_CREDIT],
                cardBg = cardBg,
                cardBorder = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                uiScale = uiScale,
            )
            SecondClassDataCard(
                title = "校内与专业排名",
                loaded = results[SecondClassDataType.RANKING],
                cardBg = cardBg,
                cardBorder = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                uiScale = uiScale,
            )
            SecondClassDataCard(
                title = "学分获得明细",
                loaded = results[SecondClassDataType.CREDIT_RECORD_DETAIL],
                cardBg = cardBg,
                cardBorder = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                uiScale = uiScale,
            )
            SecondClassDataCard(
                title = "个人综测明细",
                loaded = results[SecondClassDataType.PER_INTEGRATE_DETAIL],
                cardBg = cardBg,
                cardBorder = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                uiScale = uiScale,
            )
            SecondClassDataCard(
                title = "学分申请记录",
                loaded = results[SecondClassDataType.APPLY_CREDIT],
                cardBg = cardBg,
                cardBorder = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                uiScale = uiScale,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun SecondClassCollectScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionRepo = remember(context) { SecondClassSessionRepository(context) }
    val cacheRepo = remember(context) { SecondClassCacheRepository.from(context) }
    val writeRepo = remember(context) { SecondClassWriteRepository(context) }

    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var loaded by remember { mutableStateOf<SecondClassCacheRepository.Loaded?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var clearing by remember { mutableStateOf(false) }

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        val held = sessionRepo.isHeld()
        if (!held) PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
        loaded = cacheRepo.load(SecondClassDataType.MY_COLLECT_LIST, held, mapOf("page" to "1"))
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "我的收藏",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (val res = loaded) {
                null -> Text("加载收藏中…", color = subColor, fontSize = (13f * uiScale).sp)
                is SecondClassCacheRepository.Loaded.Miss -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                            .padding(16.dp),
                    ) {
                        Text(res.reason, color = subColor, fontSize = (12.5f * uiScale).sp)
                    }
                }
                is SecondClassCacheRepository.Loaded.Hit -> {
                    val items = extractJsonList(res.payload)
                    if (items.isEmpty()) {
                        Text("暂无收藏活动", color = subColor, fontSize = (13f * uiScale).sp)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "共 ${items.size} 条收藏",
                                color = subColor,
                                fontSize = (12f * uiScale).sp,
                            )
                            Text(
                                text = if (clearing) "清空中…" else "清空收藏",
                                color = if (isNight) Color(0xFFF87171) else Color(0xFFDC2626),
                                fontSize = (12f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !clearing) {
                                        clearing = true
                                        scope.launch {
                                            when (val out = writeRepo.removeAllCollects()) {
                                                is SecondClassWriteGateway.WriteOutcome.Success -> {
                                                    showTextToast(context, out.message, uiScale = uiScale)
                                                    refreshTick++
                                                }
                                                is SecondClassWriteGateway.WriteOutcome.Failure -> {
                                                    showTextToast(context, out.reason, uiScale = uiScale)
                                                }
                                                is SecondClassWriteGateway.WriteOutcome.BackendPending -> {
                                                    showTextToast(context, out.missingDetail, uiScale = uiScale)
                                                }
                                            }
                                            clearing = false
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        items.forEach { obj ->
                            val id = obj.str("actId") ?: obj.str("activityId") ?: obj.str("id") ?: ""
                            val name = obj.str("actName") ?: obj.str("title") ?: obj.str("name") ?: "二课活动"
                            val time = obj.str("startTime") ?: obj.str("time") ?: ""
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                                    .clickable(enabled = id.isNotBlank()) { onOpenDetail(id) }
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = name,
                                    color = titleColor,
                                    fontSize = (14f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (time.isNotBlank()) {
                                    Text(text = time, color = subColor, fontSize = (11.5f * uiScale).sp)
                                }
                                if (id.isNotBlank()) {
                                    Text(
                                        text = "点击查看活动详情 ›",
                                        color = accent,
                                        fontSize = (11.5f * uiScale).sp,
                                        fontWeight = FontWeight.Medium,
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

@Composable
fun SecondClassHonestyScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sessionRepo = remember(context) { SecondClassSessionRepository(context) }
    val cacheRepo = remember(context) { SecondClassCacheRepository.from(context) }

    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary

    var honestyLoaded by remember { mutableStateOf<SecondClassCacheRepository.Loaded?>(null) }
    var ruleLoaded by remember { mutableStateOf<SecondClassCacheRepository.Loaded?>(null) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        val held = sessionRepo.isHeld()
        if (!held) PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
        coroutineScope {
            val h = async { cacheRepo.load(SecondClassDataType.GOOD_FAITH_VALUE, held) }
            val r = async { cacheRepo.load(SecondClassDataType.CREDIT_RULE, held) }
            honestyLoaded = h.await()
            ruleLoaded = r.await()
        }
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "诚信与规则",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SecondClassDataCard(
                title = "二课诚信值",
                loaded = honestyLoaded,
                cardBg = cardBg,
                cardBorder = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                uiScale = uiScale,
            )
            SecondClassDataCard(
                title = "学分规则说明",
                loaded = ruleLoaded,
                cardBg = cardBg,
                cardBorder = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                uiScale = uiScale,
            )
        }
    }
}

@Composable
fun SecondClassActionsScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val writeRepo = remember(context) { SecondClassWriteRepository(context) }
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand
    val blueColor = if (isNight) Color(0xFF60A5FA) else Color(0xFF2463EB)
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)

    var h5Entries by remember { mutableStateOf<List<SecondClassH5EntryDto>>(emptyList()) }
    var h5Error by remember { mutableStateOf<String?>(null) }
    var activeWebEntry by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        when (val res = writeRepo.fetchH5Entries()) {
            is SecondClassWriteRepository.H5EntriesResult.Ok -> {
                h5Entries = res.entries
                h5Error = null
            }
            is SecondClassWriteRepository.H5EntriesResult.Error -> {
                h5Error = res.message
            }
        }
    }

    val h5Ids = setOf("apply_credit", "credit_appeal")
    val specs = SecondClassActionCatalog.entries.filter {
        it.status != SecondClassFeatureStatus.READY || it.id in h5Ids
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "二课办事大厅",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "选择下方服务即可在线办理第二课堂相关业务：",
                color = subColor,
                fontSize = (12.5f * uiScale).sp,
                lineHeight = (18f * uiScale).sp,
            )

            if (h5Error != null) {
                Text(
                    text = "部分在线办理入口加载失败，请检查网络或稍后重试",
                    color = amberColor,
                    fontSize = (11.5f * uiScale).sp,
                )
            }

            specs.forEach { spec ->
                val h5Id = when (spec.id) {
                    "apply_credit" -> "applyCreditSubmit"
                    "credit_appeal" -> "creditAppealSubmit"
                    else -> null
                }
                val matchedH5 = h5Id?.let { targetId -> h5Entries.firstOrNull { it.id == targetId } }
                val tagColor = when (spec.status) {
                    SecondClassFeatureStatus.READY -> accent
                    SecondClassFeatureStatus.RECIPE_READY -> blueColor
                    SecondClassFeatureStatus.BACKEND_PENDING -> amberColor
                }
                val tagText = when {
                    h5Id != null -> "在线办理 ›"
                    spec.status == SecondClassFeatureStatus.RECIPE_READY -> "使用提示"
                    else -> "即将上线"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            if (spec.id == "scan_checkin") {
                                com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_SCAN,
                                )
                            } else if (h5Id != null) {
                                val url = matchedH5?.url?.takeIf { it.isNotBlank() }
                                if (url != null) {
                                    activeWebEntry = matchedH5.title to url
                                } else {
                                    PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
                                    showTextToast(
                                        context,
                                        "请先登录 i川农账号后再进行在线办理",
                                        uiScale = uiScale,
                                    )
                                }
                            } else {
                                showTextToast(
                                    context,
                                    spec.backendNote.ifBlank { "${spec.title}：${tagText}" },
                                    uiScale = uiScale,
                                )
                            }
                        }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = spec.title,
                            color = titleColor,
                            fontSize = (14.5f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tagText,
                            color = tagColor,
                            fontSize = (10.5f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(tagColor.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = spec.subtitle,
                        color = subColor,
                        fontSize = (12f * uiScale).sp,
                    )
                    if (spec.backendNote.isNotBlank()) {
                        Text(
                            text = spec.backendNote,
                            color = accent,
                            fontSize = (11.5f * uiScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }

    activeWebEntry?.let { (webTitle, webUrl) ->
        SecondClassH5WebViewDialog(
            title = webTitle,
            url = webUrl,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { activeWebEntry = null },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SecondClassH5WebViewDialog(
    title: String,
    url: String,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val bgColor = if (isNight) Color(0xFF0E1512) else Color.White
    val titleColor = if (isNight) Color(0xFFEEF4F0) else Color(0xFF1A221D)
    val borderColor = if (isNight) Color(0xFF2A3730) else Color(0xFFE3EAE5)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, borderColor)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    color = titleColor,
                    fontSize = (15f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "关闭",
                    color = if (isNight) Color(0xFF81C784) else Color(0xFF1E7E4C),
                    fontSize = (13.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean = false
                        }
                        loadUrl(url)
                    }
                },
            )
        }
    }
}

@Composable
private fun SecondClassDataCard(
    title: String,
    loaded: SecondClassCacheRepository.Loaded?,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            color = titleColor,
            fontSize = (14f * uiScale).sp,
            fontWeight = FontWeight.Bold,
        )
        when (loaded) {
            null -> Text("加载中…", color = subColor, fontSize = (12f * uiScale).sp)
            is SecondClassCacheRepository.Loaded.Miss -> {
                Text(loaded.reason, color = subColor, fontSize = (12f * uiScale).sp)
            }
            is SecondClassCacheRepository.Loaded.Hit -> {
                val summary = summarizeJson(loaded.payload)
                Text(
                    text = summary.ifBlank { "暂无明细数据" },
                    color = subColor,
                    fontSize = (12f * uiScale).sp,
                    lineHeight = (18f * uiScale).sp,
                )
            }
        }
    }
}

private fun extractJsonList(el: JsonElement?): List<JsonObject> = when (el) {
    is JsonArray -> el.mapNotNull { it as? JsonObject }
    is JsonObject -> {
        val list = (el["list"] ?: el["rows"] ?: el["records"] ?: el["items"]) as? JsonArray
        list?.mapNotNull { it as? JsonObject }.orEmpty()
    }
    else -> emptyList()
}

private fun JsonObject.str(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

private fun summarizeJson(el: JsonElement?): String = when (el) {
    null -> ""
    is JsonObject -> el.entries.take(8).joinToString("\n") { (k, v) ->
        val txt = when (v) {
            is JsonPrimitive -> v.contentOrNull.orEmpty()
            is JsonArray -> "共 ${v.size} 条"
            is JsonObject -> "{...}"
        }
        "$k：$txt"
    }
    is JsonArray -> "共 ${el.size} 条记录"
    else -> el.toString()
}
