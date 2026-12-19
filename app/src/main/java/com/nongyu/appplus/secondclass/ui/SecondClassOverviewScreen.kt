package com.nongyu.appplus.secondclass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import com.nongyu.appplus.secondclass.data.SecondClassCacheRepository
import com.nongyu.appplus.secondclass.data.SecondClassSessionRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * 第二课堂只读总览页（深链 `nongyu://page/second_class:overview`，不接入可见 UI 入口）。
 *
 * 复现并只读展示此前 UI 未调用的 7 个二课读接口（均复用 [SecondClassCacheRepository]）：
 * - [SecondClassDataType.GOOD_FAITH_VALUE] 诚信值
 * - [SecondClassDataType.RANKING] 班级/专业/年级/全校排名
 * - [SecondClassDataType.CREDIT_RECORD_DETAIL] 学分获得明细
 * - [SecondClassDataType.PER_INTEGRATE_DETAIL] 个人积分明细
 * - [SecondClassDataType.APPLY_CREDIT] 学分申请记录
 * - [SecondClassDataType.MY_COLLECT_LIST] 我的收藏活动
 * - [SecondClassDataType.CREDIT_RULE] 学分规则说明
 */
@Composable
fun SecondClassOverviewScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onOpenDetail: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val sessionRepo = remember(context) { SecondClassSessionRepository(context) }
    val cacheRepo = remember(context) { SecondClassCacheRepository.from(context) }
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF232A25) else Color(0xFFF4F8F6)
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var loading by remember { mutableStateOf(false) }
    var tokenHeld by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<Map<SecondClassDataType, SecondClassCacheRepository.Loaded>>(emptyMap()) }

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        loading = true
        val held = sessionRepo.isHeld()
        tokenHeld = held
        if (!held) {
            PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
        }
        val targets = listOf(
            SecondClassDataType.GOOD_FAITH_VALUE to emptyMap(),
            SecondClassDataType.RANKING to emptyMap(),
            SecondClassDataType.CREDIT_RECORD_DETAIL to emptyMap(),
            SecondClassDataType.PER_INTEGRATE_DETAIL to emptyMap(),
            SecondClassDataType.APPLY_CREDIT to mapOf("page" to "1"),
            SecondClassDataType.MY_COLLECT_LIST to mapOf("page" to "1"),
            SecondClassDataType.CREDIT_RULE to emptyMap(),
        )
        results = coroutineScope {
            targets.map { (type, params) ->
                async {
                    type to cacheRepo.load(
                        dataType = type,
                        tokenHeld = held,
                        formFields = params,
                    )
                }
            }.associate { it.await() }
        }
        loading = false
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "第二课堂总览",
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (tokenHeld) "已托管 i川农会话 · 只读展示未接入接口" else "未登录 i川农（将显示缓存或提示）",
                    fontSize = 12.sp,
                    color = subColor,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (loading) "刷新中..." else "刷新",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !loading) { refreshTick++ }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            // 1. 诚信值
            OverviewSectionCard(
                title = "诚信值（goodFaithValue）",
                loaded = results[SecondClassDataType.GOOD_FAITH_VALUE],
                cardBg = cardBg, cardBorder = cardBorder, titleColor = titleColor, subColor = subColor,
            ) { payload ->
                val obj = payload as? JsonObject
                val score = obj?.get("value")?.asDoubleString()
                val items = obj?.get("list") as? JsonArray
                Text(
                    text = "当前诚信值：${score ?: "—"}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Text("记录条数：${items?.size ?: 0}", fontSize = 12.sp, color = subColor)
            }

            // 2. 排名
            OverviewSectionCard(
                title = "二课排名（ranking）",
                loaded = results[SecondClassDataType.RANKING],
                cardBg = cardBg, cardBorder = cardBorder, titleColor = titleColor, subColor = subColor,
            ) { payload ->
                val obj = payload as? JsonObject
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    RankStat("班级", obj?.get("classTop")?.asIntString() ?: "—", titleColor, subColor)
                    RankStat("专业", obj?.get("majorTop")?.asIntString() ?: "—", titleColor, subColor)
                    RankStat("年级", obj?.get("gradeTop")?.asIntString() ?: "—", titleColor, subColor)
                    RankStat("全校", obj?.get("schoolTop")?.asIntString() ?: "—", titleColor, subColor)
                }
            }

            // 3. 学分获得明细
            OverviewSectionCard(
                title = "学分获得明细（creditRecordDetail）",
                loaded = results[SecondClassDataType.CREDIT_RECORD_DETAIL],
                cardBg = cardBg, cardBorder = cardBorder, titleColor = titleColor, subColor = subColor,
            ) { payload ->
                val groups = payload as? JsonArray
                if (groups.isNullOrEmpty()) {
                    Text("暂无学分明细", fontSize = 12.sp, color = subColor)
                } else {
                    groups.forEach { elem ->
                        val g = elem as? JsonObject ?: return@forEach
                        val name = g["firstTypeName"]?.asString().orEmpty().ifBlank { "未分类" }
                        val total = g["totalScore"]?.asDoubleString() ?: "0"
                        val content = g["content"] as? JsonArray
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = titleColor)
                                Text("$total 分（${content?.size ?: 0} 条）", fontSize = 12.sp, color = accent)
                            }
                            content?.take(3)?.forEach { row ->
                                val r = row as? JsonObject ?: return@forEach
                                val ev = r["eventName"]?.asString().orEmpty()
                                val vc = r["validCredit"]?.asDoubleString() ?: "0"
                                if (ev.isNotBlank()) {
                                    Text(
                                        text = "· $ev (+$vc)",
                                        fontSize = 11.sp,
                                        color = subColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. 个人积分明细
            OverviewSectionCard(
                title = "个人积分明细（perIntegrateDetail）",
                loaded = results[SecondClassDataType.PER_INTEGRATE_DETAIL],
                cardBg = cardBg, cardBorder = cardBorder, titleColor = titleColor, subColor = subColor,
            ) { payload ->
                val obj = payload as? JsonObject
                val total = obj?.get("totalScore")?.asDoubleString() ?: "—"
                val items = obj?.get("items") as? JsonArray
                Text("累计积分：$total · 明细 ${items?.size ?: 0} 条", fontSize = 13.sp, color = titleColor)
            }

            // 5. 学分申请记录
            OverviewSectionCard(
                title = "学分申请记录（applyCredit）",
                loaded = results[SecondClassDataType.APPLY_CREDIT],
                cardBg = cardBg, cardBorder = cardBorder, titleColor = titleColor, subColor = subColor,
            ) { payload ->
                val list = payload as? JsonArray
                if (list.isNullOrEmpty()) {
                    Text("暂无学分申请记录", fontSize = 12.sp, color = subColor)
                } else {
                    Text("共 ${list.size} 条申请记录", fontSize = 12.sp, color = titleColor)
                }
            }

            // 6. 我的收藏活动
            OverviewSectionCard(
                title = "我的收藏活动（myCollectList）",
                loaded = results[SecondClassDataType.MY_COLLECT_LIST],
                cardBg = cardBg, cardBorder = cardBorder, titleColor = titleColor, subColor = subColor,
            ) { payload ->
                val list = payload as? JsonArray
                if (list.isNullOrEmpty()) {
                    Text("暂无收藏活动", fontSize = 12.sp, color = subColor)
                } else {
                    list.take(10).forEach { elem ->
                        val item = elem as? JsonObject ?: return@forEach
                        val id = item["id"]?.asString().orEmpty()
                        val title = item["title"]?.asString().orEmpty().ifBlank { "未命名活动" }
                        val typeName = item["typeName"]?.asString().orEmpty()
                        val startTime = item["startTime"]?.asString().orEmpty()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = id.isNotBlank()) { onOpenDetail(id) }
                                .padding(vertical = 4.dp),
                        ) {
                            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = listOf(typeName, startTime).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "点击查看详情" },
                                fontSize = 11.sp,
                                color = subColor,
                            )
                        }
                    }
                }
            }

            // 7. 学分规则说明
            OverviewSectionCard(
                title = "学分规则说明（creditRule）",
                loaded = results[SecondClassDataType.CREDIT_RULE],
                cardBg = cardBg, cardBorder = cardBorder, titleColor = titleColor, subColor = subColor,
            ) { payload ->
                val obj = payload as? JsonObject
                val ruleTitle = obj?.get("title")?.asString().orEmpty()
                val content = obj?.get("content")?.asString().orEmpty()
                if (ruleTitle.isNotBlank()) {
                    Text(ruleTitle, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = titleColor)
                }
                Text(
                    text = content.ifBlank { "暂无规则正文" },
                    fontSize = 12.sp,
                    color = subColor,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun OverviewSectionCard(
    title: String,
    loaded: SecondClassCacheRepository.Loaded?,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    onHit: @Composable (JsonElement?) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = titleColor)
        when (loaded) {
            null -> Text("加载中...", fontSize = 12.sp, color = subColor)
            is SecondClassCacheRepository.Loaded.Miss -> {
                Box {
                    Text("未获取：${loaded.reason}", fontSize = 12.sp, color = subColor)
                }
            }
            is SecondClassCacheRepository.Loaded.Hit -> onHit(loaded.payload)
        }
    }
}

@Composable
private fun RankStat(label: String, value: String, titleColor: Color, subColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = titleColor)
        Text(label, fontSize = 11.sp, color = subColor)
    }
}

private fun JsonElement.asString(): String? = (this as? JsonPrimitive)?.contentOrNull

private fun JsonElement.asDoubleString(): String? =
    (this as? JsonPrimitive)?.doubleOrNull?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }
        ?: asString()

private fun JsonElement.asIntString(): String? =
    (this as? JsonPrimitive)?.intOrNull?.toString() ?: asString()
