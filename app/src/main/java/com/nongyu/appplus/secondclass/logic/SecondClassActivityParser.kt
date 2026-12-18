package com.nongyu.appplus.secondclass.logic

import com.nongyu.appplus.secondclass.model.SecondClassActivityContact
import com.nongyu.appplus.secondclass.model.SecondClassActivityDetail
import com.nongyu.appplus.secondclass.model.SecondClassActivityEval
import com.nongyu.appplus.secondclass.model.SecondClassActivityItem
import com.nongyu.appplus.secondclass.model.SecondClassActivityMember
import com.nongyu.appplus.secondclass.model.SecondClassActivityTrivia
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * 二课活动列表与详情的纯函数解析器与搜索过滤逻辑（纯 JVM 可测）。
 */
object SecondClassActivityParser {

    fun parseMyActList(payload: JsonElement?): List<SecondClassActivityItem> {
        val arr = payload as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id") ?: return@mapNotNull null
            val title = obj.str("title") ?: return@mapNotNull null
            SecondClassActivityItem(
                id = id,
                title = title,
                addr = obj.str("addr"),
                logo = obj.str("logo"),
                startTime = obj.str("startTime"),
                endTime = obj.str("endTime"),
                status = obj.str("status"),
                statusName = obj.str("statusName"),
                type = obj.str("type"),
                typeName = obj.str("typeName"),
                period = obj.str("period"),
                signFlag = obj.str("signFlag"),
                signUpTime = obj.str("signUpTime"),
                signOutTime = obj.str("signOutTime"),
            )
        }
    }

    fun parseActDetail(payload: JsonElement?): SecondClassActivityDetail? {
        val obj = payload as? JsonObject ?: return null
        val title = obj.str("title") ?: return null
        val tags = (obj["tagNames"] as? JsonArray)?.mapNotNull { el ->
            when (el) {
                is JsonPrimitive -> el.content.takeIf { it.isNotBlank() }
                is JsonObject -> el.str("name") ?: el.str("tagName")
                else -> null
            }
        }.orEmpty()
        return SecondClassActivityDetail(
            id = obj.str("id"),
            title = title,
            gid = obj.str("gid"),
            groupName = obj.str("groupName"),
            schoolName = obj.str("schoolName"),
            type = obj.str("type"),
            typeName = obj.str("typeName"),
            level = obj.str("level"),
            levelName = obj.str("levelName"),
            status = obj.str("status"),
            statusName = obj.str("statusName"),
            addr = obj.str("addr"),
            logo = obj.str("logo"),
            description = obj.str("description"),
            startTime = obj.str("startTime"),
            endTime = obj.str("endTime"),
            signupStartTime = obj.str("signupStartTime"),
            signupEndTime = obj.str("signupEndTime"),
            realPeriod = obj.str("realPeriod"),
            activityMemberCounts = obj["activityMemberCounts"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull,
            allowUserCount = obj["allowUserCount"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull,
            allowCollegeNames = obj.strList("allowCollegeNames"),
            allowClassNames = obj.strList("allowClassNames"),
            allowCollegeIds = obj.str("allowCollegeIds"),
            allowClassIds = obj.str("allowClassIds"),
            tagNames = tags,
            signUpType = obj.str("signUpType"),
            signWay = obj.str("signWay"),
            collectFlag = obj.str("collectFlag"),
            signInTime = obj.str("signInTime"),
            signBackTime = obj.str("signBackTime"),
            currentUserButton = obj.str("currentUserButton"),
            currentUserIdentity = obj.str("currentUserIdentity"),
            evaluationScore = obj["evaluationScore"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.doubleOrNull,
            triviaStatus = obj.str("triviaStatus"),
            bulletinReadFlag = obj.str("bulletinReadFlag"),
            canJoin = obj.str("canJoin"),
        )
    }

    /** 读字符串数组字段（空值/形状不符返回空列表）。 */
    private fun JsonObject.strList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { el ->
            when (el) {
                is JsonPrimitive -> el.content.takeIf { it.isNotBlank() }
                is JsonObject -> el.str("name")
                else -> null
            }
        }.orEmpty()

    /**
     * 解析 feed 条目 `payload` 里的参与方式/联系方式。
     *
     * 数据源是 `GET /feed/secondclass/activities/:sourceId` 返回的
     * `payload`（后端 `content/feed/contact.go` 从 description 提取）。
     *
     * 字段全空是正常态（86.4% 有群号，意味着 13.6% 没有）。
     * payload 为 null 或形状不符返回空对象，不抛异常、不造假数据。
     */
    fun parseContact(payload: JsonElement?): SecondClassActivityContact {
        val obj = payload as? JsonObject ?: return SecondClassActivityContact()
        return SecondClassActivityContact(
            groupNos = obj.strList("groupNos"),
            qqs = obj.strList("qqs"),
            phones = obj.strList("phones"),
            contactNames = obj.strList("contactNames"),
            scoreText = obj.str("scoreText"),
        )
    }

    /** 解析活动成员列表（`actMemberList.json`）。 */
    fun parseMemberList(payload: JsonElement?): List<SecondClassActivityMember> {
        val arr = payload as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            SecondClassActivityMember(
                uid = obj.str("uid"),
                realName = obj.str("realName"),
                face = obj.str("face"),
                schoolName = obj.str("schoolName"),
                userStatus = obj.str("userStatus"),
                userType = obj.str("userType"),
            )
        }
    }

    /** 解析活动评价列表（`actEvalList.json`）。 */
    fun parseEvalList(payload: JsonElement?): List<SecondClassActivityEval> {
        val arr = payload as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            // evaluateTag 的 schema 未定形（"items": {}），字符串/数组都可能
            val tag = when (val t = obj["evaluateTag"]) {
                is JsonPrimitive -> t.content.takeIf { it.isNotBlank() }
                is JsonArray -> t.mapNotNull { e ->
                    (e as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                }.joinToString("、").takeIf { it.isNotBlank() }
                else -> null
            }
            SecondClassActivityEval(
                id = obj.str("id"),
                activityId = obj.str("activityId"),
                content = obj.str("content"),
                createDate = obj.str("createDate"),
                score = obj["score"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.doubleOrNull,
                uid = obj.str("uid"),
                realName = obj.str("realName"),
                face = obj.str("face"),
                schoolName = obj.str("schoolName"),
                evaluateTag = tag,
            )
        }
    }

    /** 解析活动花絮列表（`actTriviaList.json`）。 */
    fun parseTriviaList(payload: JsonElement?): List<SecondClassActivityTrivia> {
        val arr = payload as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            SecondClassActivityTrivia(
                id = obj.str("id"),
                activityId = obj.str("activityId"),
                content = obj.str("content"),
                createDate = obj.str("createDate"),
                uid = obj.str("uid"),
                realName = obj.str("realName"),
                face = obj.str("face"),
            )
        }
    }

    /** 按关键字（名称 / 地点 / 类别）与类别筛选过滤已参与活动。 */
    fun filterActivities(
        items: List<SecondClassActivityItem>,
        query: String,
        selectedType: String?,
    ): List<SecondClassActivityItem> {
        val q = query.trim()
        return items.filter { item ->
            val typeOk = selectedType.isNullOrBlank() || item.typeName == selectedType
            val queryOk = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.addr.orEmpty().contains(q, ignoreCase = true) ||
                item.typeName.orEmpty().contains(q, ignoreCase = true)
            typeOk && queryOk
        }
    }

    /**
     * 活动列表默认排序（对应设置 `activityDefaultSort`）：
     * - 0 = 报名开始时间升序（读 `signUpTime`）
     * - 1 = 活动开始时间升序（读 `startTime`）
     * - 2 = 最近发布：当前列表数据只有报名/活动时间，**没有发布时间字段**，
     *   无法在客户端正确计算，保持后端返回顺序；需后端补发布时间后再接入。
     *
     * 时间缺失或解析失败的条目排在最后，避免把未知时间当成最早。
     */
    fun sortActivities(
        items: List<SecondClassActivityItem>,
        mode: Int,
    ): List<SecondClassActivityItem> {
        if (mode !in 0..1) return items
        val pickTime: (SecondClassActivityItem) -> String? =
            if (mode == 1) { item -> item.startTime } else { item -> item.signUpTime }
        return items.sortedWith(
            compareBy<SecondClassActivityItem> { parseTime(pickTime(it)) == null }
                .thenBy { parseTime(pickTime(it)) ?: java.time.LocalDateTime.MAX }
                .thenBy { it.id },
        )
    }

    private fun parseTime(raw: String?): java.time.LocalDateTime? =
        SecondClassScheduleLogic.parseDateTime(raw)

    /**
     * 报名方式码值 → 文案。
     *
     * 来源：APK 布局 `activity_launchedcampaign_three.xml` 选项顺序 + 字节码
     * `LaunchedCampaignThreeActivity.lambda$initActivity$2` 的 packed-switch 映射
     * （RadioButton id 2131297169/170/171 → 1/2/3）：
     * - `1` 报名制（报名不需要审核，人满截止）
     * - `2` 审核制（先报名后审核，可导入报名）
     * - `3` 无需报名
     * 未知码值原样返回，不猜。
     */
    fun signUpTypeLabel(code: String?): String? {
        val c = code?.trim().orEmpty()
        return when (c) {
            "" -> null
            "1" -> "报名制"
            "2" -> "审核制"
            "3" -> "无需报名"
            else -> c
        }
    }

    /**
     * 签到方式码值 → 文案。
     *
     * 来源：APK `ActDetailVo.getSignWayText()` 字节码（`"1"→扫码签到`、
     * `"2"→定位签到`、`"3"→活动码签到`）。未知码值原样返回。
     */
    fun signWayLabel(code: String?): String? {
        val c = code?.trim().orEmpty()
        return when (c) {
            "" -> null
            "1" -> "扫码签到"
            "2" -> "定位签到"
            "3" -> "活动码签到"
            else -> c
        }
    }

    /**
     * 我的身份码值 → 文案。
     *
     * APK 里**没有**身份码的中文码表（只有语义判断：`4` 用于「您还未参加该活动，
     * 没有权限」，`1` 显示活动管理入口）。已知语义：
     * - `4` 未参加（不可评价/发花絮）
     * - `1` 活动负责人（可管理活动）
     * 其余码值原样返回，不猜。
     */
    fun userIdentityLabel(code: String?): String? {
        val c = code?.trim().orEmpty()
        return when (c) {
            "" -> null
            "1" -> "活动负责人"
            "4" -> "未参加"
            else -> c
        }
    }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return (el as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
    }
}
