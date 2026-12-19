package com.nongyu.appplus.secondclass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.net.model.SecondClassDataType
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.secondclass.data.PuLoginDialogScheduler
import com.nongyu.appplus.secondclass.data.PuLoginTrigger
import com.nongyu.appplus.secondclass.data.SecondClassActivityRepository
import com.nongyu.appplus.secondclass.data.SecondClassCacheRepository
import com.nongyu.appplus.secondclass.data.SecondClassSessionRepository
import com.nongyu.appplus.secondclass.logic.SecondClassActionCatalog
import com.nongyu.appplus.secondclass.logic.SecondClassFeatureStatus
import com.nongyu.appplus.secondclass.model.SecondClassActivityItem
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 第二课堂独立主页（SSOT：`second_class`）。
 *
 * 顶部陈列二课核心指标（学时 / 诚信值 / 排名），中部提供功能入口网格，
 * 下方陈列近期二课活动；未登录 i川农时引导登录，绝不伪造 mock 数据。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecondClassHomeScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val context = LocalContext.current
    val sessionRepo = remember(context) { SecondClassSessionRepository(context) }
    val cacheRepo = remember(context) { SecondClassCacheRepository.from(context) }
    val actRepo = remember(context) { SecondClassActivityRepository.from(context) }

    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)
    val blueColor = if (isNight) Color(0xFF60A5FA) else Color(0xFF2463EB)

    var loading by remember { mutableStateOf(false) }
    var tokenHeld by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var creditLoaded by remember { mutableStateOf<SecondClassCacheRepository.Loaded?>(null) }
    var honestyLoaded by remember { mutableStateOf<SecondClassCacheRepository.Loaded?>(null) }
    var rankingLoaded by remember { mutableStateOf<SecondClassCacheRepository.Loaded?>(null) }
    var recentActivities by remember { mutableStateOf<List<SecondClassActivityItem>>(emptyList()) }
    var recentError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        loading = true
        val held = sessionRepo.isHeld()
        tokenHeld = held
        coroutineScope {
            val cJob = async { cacheRepo.load(SecondClassDataType.SECOND_CLASS_CREDIT, held) }
            val hJob = async { cacheRepo.load(SecondClassDataType.GOOD_FAITH_VALUE, held) }
            val rJob = async { cacheRepo.load(SecondClassDataType.RANKING, held) }
            val aJob = async { actRepo.myActivities(page = 1) }

            creditLoaded = cJob.await()
            honestyLoaded = hJob.await()
            rankingLoaded = rJob.await()
            when (val aRes = aJob.await()) {
                is SecondClassActivityRepository.ListResult.Ok -> {
                    recentActivities = aRes.items.take(4)
                    recentError = null
                }
                is SecondClassActivityRepository.ListResult.EmptyOrError -> {
                    recentActivities = emptyList()
                    recentError = aRes.message
                }
            }
        }
        loading = false
    }

    val creditObj = (creditLoaded as? SecondClassCacheRepository.Loaded.Hit)?.payload as? JsonObject
    val honestyObj = (honestyLoaded as? SecondClassCacheRepository.Loaded.Hit)?.payload as? JsonObject
    val rankingObj = (rankingLoaded as? SecondClassCacheRepository.Loaded.Hit)?.payload as? JsonObject

    val totalHourText = firstStringField(creditObj, "totalHours", "totalHour", "credit", "allHours") ?: "--"
    val honestyText = firstStringField(honestyObj, "goodFaithValue", "value", "score", "honestyValue") ?: "--"
    val rankText = firstStringField(rankingObj, "schoolRank", "gradeRank", "majorRank", "classRank", "rank") ?: "--"

    ProfileSubpageScaffold(
        visible = visible,
        title = "第二课堂",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy((12f * uiScale).dp),
        ) {
            // 状态栏：i川农会话 + 刷新
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (tokenHeld) accent.copy(alpha = 0.12f) else amberColor.copy(alpha = 0.14f))
                        .clickable { PuLoginDialogScheduler.request(PuLoginTrigger.MANUAL) }
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (tokenHeld) "i川农已连接 · 点击切换" else "未登录 i川农 · 点击登录",
                        color = if (tokenHeld) accent else amberColor,
                        fontSize = (11.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(enabled = !loading) { refreshTick++ }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (loading) "同步中..." else "刷新",
                        color = accent,
                        fontSize = (11.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // 1. 顶部二课核心指标陈列卡
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accent.copy(alpha = if (isNight) 0.34f else 0.16f),
                                cardBg,
                            ),
                        ),
                    )
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding((16f * uiScale).dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "我的二课档案",
                        color = titleColor,
                        fontSize = (15f * uiScale).sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "查看详情 ›",
                        color = accent,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onOpenPage("second_class:credits") },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricTile(
                        label = "累计学时",
                        value = totalHourText,
                        titleColor = titleColor,
                        subColor = subColor,
                        cardBg = cardBg.copy(alpha = 0.85f),
                        cardBorder = cardBorder,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f).clickable { onOpenPage("second_class:credits") },
                    )
                    MetricTile(
                        label = "诚信值",
                        value = honestyText,
                        titleColor = titleColor,
                        subColor = subColor,
                        cardBg = cardBg.copy(alpha = 0.85f),
                        cardBorder = cardBorder,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f).clickable { onOpenPage("second_class:honesty") },
                    )
                    MetricTile(
                        label = "校内排名",
                        value = rankText,
                        titleColor = titleColor,
                        subColor = subColor,
                        cardBg = cardBg.copy(alpha = 0.85f),
                        cardBorder = cardBorder,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f).clickable { onOpenPage("second_class:credits") },
                    )
                }
            }

            // 2. 二课功能选项网格（2 列宽卡片，面向学生的简洁图标+说明，不展示开发术语）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "常用服务",
                    color = titleColor,
                    fontSize = (14.5f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "办事大厅 ›",
                    color = accent,
                    fontSize = (12f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onOpenPage("second_class:actions") },
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2,
            ) {
                SecondClassActionCatalog.entries.forEach { spec ->
                    val (glyph, tintColor) = when (spec.id) {
                        "my_activities" -> "活" to accent
                        "credits" -> "分" to Color(0xFF0EA5E9)
                        "collect" -> "藏" to Color(0xFFF59E0B)
                        "honesty" -> "信" to Color(0xFF10B981)
                        "overview" -> "档" to Color(0xFF6366F1)
                        "apply_credit" -> "申" to Color(0xFF14B8A6)
                        "credit_appeal" -> "诉" to Color(0xFFF97316)
                        "scan_checkin" -> "扫" to blueColor
                        "signup" -> "报" to Color(0xFF8B5CF6)
                        else -> "单" to Color(0xFF64748B)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(0.483f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                val target = spec.targetPage ?: return@clickable
                                onOpenPage(target)
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tintColor.copy(alpha = if (isNight) 0.22f else 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = glyph,
                                color = tintColor,
                                fontSize = (14f * uiScale).sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = spec.title,
                                color = titleColor,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = spec.subtitle,
                                color = subColor,
                                fontSize = (10.5f * uiScale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 3. 近期二课活动陈列
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "近期二课活动",
                    color = titleColor,
                    fontSize = (14.5f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "全部活动 ›",
                    color = accent,
                    fontSize = (12f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onOpenPage("second_class:my_activities") },
                )
            }

            if (recentActivities.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = recentError ?: "暂无二课活动记录",
                        color = subColor,
                        fontSize = (12.5f * uiScale).sp,
                    )
                }
            } else {
                recentActivities.forEach { act ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                            .clickable { onOpenDetail(act.id) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = act.title,
                                color = titleColor,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            val periodText = act.period?.takeIf { it.isNotBlank() }
                            if (periodText != null) {
                                Text(
                                    text = periodText,
                                    color = accent,
                                    fontSize = (10.5f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(accent.copy(alpha = 0.12f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        val meta = listOfNotNull(
                            act.typeName?.takeIf { it.isNotBlank() },
                            (act.statusName ?: act.status)?.takeIf { it.isNotBlank() },
                            act.addr?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                color = subColor,
                                fontSize = (11.5f * uiScale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    titleColor: Color,
    subColor: Color,
    cardBg: Color,
    cardBorder: Color,
    uiScale: Float,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = value,
            color = titleColor,
            fontSize = (16f * uiScale).sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            color = subColor,
            fontSize = (11f * uiScale).sp,
            maxLines = 1,
        )
    }
}

private fun firstStringField(obj: JsonObject?, vararg keys: String): String? {
    if (obj == null) return null
    for (k in keys) {
        val prim = obj[k] as? JsonPrimitive ?: continue
        val v = prim.contentOrNull?.trim().orEmpty()
        if (v.isNotEmpty() && v != "null") return v
    }
    return null
}
