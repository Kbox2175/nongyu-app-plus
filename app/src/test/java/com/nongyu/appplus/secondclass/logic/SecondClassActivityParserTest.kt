package com.nongyu.appplus.secondclass.logic

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SecondClassActivityParserTest {

    @Test
    fun `parseMyActList parses activity cards and skips invalid items`() {
        val json = Json.parseToJsonElement(
            """
            [
              {
                "id": "1001",
                "title": "校运会志愿服务",
                "addr": "雅安体育场",
                "startTime": "2026-10-12 08:00",
                "endTime": "2026-10-12 18:00",
                "statusName": "已结束",
                "typeName": "德育",
                "period": "4.0"
              },
              {
                "id": "",
                "title": "无效记录"
              }
            ]
            """.trimIndent(),
        )
        val items = SecondClassActivityParser.parseMyActList(json)
        assertEquals(1, items.size)
        assertEquals("1001", items[0].id)
        assertEquals("校运会志愿服务", items[0].title)
        assertEquals("雅安体育场", items[0].addr)
        assertEquals("德育", items[0].typeName)
        assertEquals("4.0", items[0].period)
    }

    @Test
    fun `parseActDetail parses full object and rejects non-object`() {
        val json = Json.parseToJsonElement(
            """
            {
              "id": 1001,
              "title": "校运会志愿服务",
              "groupName": "校团委",
              "typeName": "德育",
              "levelName": "校级",
              "activityMemberCounts": 120,
              "allowUserCount": 150,
              "evaluationScore": 4.9,
              "tagNames": ["志愿", "体育"]
            }
            """.trimIndent(),
        )
        val detail = SecondClassActivityParser.parseActDetail(json)
        assertNotNull(detail)
        assertEquals("校运会志愿服务", detail!!.title)
        assertEquals("校团委", detail.groupName)
        assertEquals(120, detail.activityMemberCounts)
        assertEquals(listOf("志愿", "体育"), detail.tagNames)
        assertNull(SecondClassActivityParser.parseActDetail(Json.parseToJsonElement("[]")))
    }

    @Test
    fun `parseActDetail parses all 37 fields incl user-state`() {
        // 夹具按 actDetail.json 全字段：基础字段 + 用户态字段 + 数组字段
        val json = Json.parseToJsonElement(
            """
            {
              "id": "88231",
              "gid": "90001",
              "title": "春耕计划",
              "groupName": "校团委社会实践部",
              "schoolName": "四川农业大学",
              "type": "1",
              "typeName": "志愿服务",
              "level": "2",
              "levelName": "校级",
              "status": "1204",
              "statusName": "已结束",
              "addr": "雅安校区",
              "logo": "https://file/logo.png",
              "description": "活动简介正文",
              "startTime": "2026-12-10 09:00",
              "endTime": "2026-12-10 12:00",
              "signupStartTime": "2026-12-05 08:00",
              "signupEndTime": "2026-12-08 23:59",
              "realPeriod": "2.0",
              "activityMemberCounts": 46,
              "allowUserCount": 60,
              "allowCollegeNames": ["信息工程学院", "农学院"],
              "allowClassNames": ["2025"],
              "allowCollegeIds": "c1,c2",
              "allowClassIds": "k1",
              "tagNames": ["劳动教育"],
              "signUpType": "线上报名",
              "signWay": "扫码签到",
              "collectFlag": "0",
              "signInTime": "2026-12-10 08:52",
              "signBackTime": "2026-12-10 12:05",
              "currentUserButton": "signUp",
              "currentUserIdentity": "已报名",
              "evaluationScore": 4.8,
              "triviaStatus": "0",
              "bulletinReadFlag": "0",
              "canJoin": "0"
            }
            """.trimIndent(),
        )
        val detail = SecondClassActivityParser.parseActDetail(json)!!
        // 基础字段
        assertEquals("88231", detail.id)
        assertEquals("90001", detail.gid)
        assertEquals("1", detail.type)
        assertEquals("2", detail.level)
        assertEquals("1204", detail.status)
        assertEquals("2.0", detail.realPeriod)
        assertEquals("线上报名", detail.signUpType)
        assertEquals("扫码签到", detail.signWay)
        assertEquals("https://file/logo.png", detail.logo)
        assertEquals(listOf("信息工程学院", "农学院"), detail.allowCollegeNames)
        assertEquals(listOf("2025"), detail.allowClassNames)
        assertEquals("k1", detail.allowClassIds)
        assertEquals("c1,c2", detail.allowCollegeIds)
        // 用户态字段
        assertEquals("0", detail.collectFlag)
        assertEquals("signUp", detail.currentUserButton)
        assertEquals("已报名", detail.currentUserIdentity)
        assertEquals("0", detail.triviaStatus)
        assertEquals("0", detail.bulletinReadFlag)
        assertEquals("0", detail.canJoin)
        assertEquals("2026-12-10 08:52", detail.signInTime)
        assertEquals("2026-12-10 12:05", detail.signBackTime)
        assertEquals(4.8, detail.evaluationScore!!, 0.001)
    }

    @Test
    fun `parseActDetail tolerates absent optional fields`() {
        // 只有 title 的最小对象：其余字段应落到默认值而不是抛异常
        val detail = SecondClassActivityParser.parseActDetail(
            Json.parseToJsonElement("""{"title":"仅标题"}"""),
        )!!
        assertEquals("仅标题", detail.title)
        assertNull(detail.canJoin)
        assertNull(detail.realPeriod)
        assertEquals(emptyList<String>(), detail.allowCollegeNames)
    }

    @Test
    fun `parseContact 解析 feed payload 的联系方式`() {
        val payload = Json.parseToJsonElement(
            """
            {
              "groupNos": ["1011429430"],
              "qqs": ["2233445566"],
              "phones": ["13800138000"],
              "contactNames": ["张老师"],
              "scoreText": "基础分0.5分；一等奖1.5分"
            }
            """.trimIndent(),
        )
        val c = SecondClassActivityParser.parseContact(payload)
        assertEquals(listOf("1011429430"), c.groupNos)
        assertEquals(listOf("2233445566"), c.qqs)
        assertEquals(listOf("13800138000"), c.phones)
        assertEquals(listOf("张老师"), c.contactNames)
        assertEquals("基础分0.5分；一等奖1.5分", c.scoreText)
        assertEquals("1011429430", c.primaryGroupNo)
    }

    @Test
    fun `parseContact 无群号时 primaryGroupNo 为 null 且全空为空对象`() {
        // 13.6% 的活动没有群号，这是正常态
        val noGroup = SecondClassActivityParser.parseContact(
            Json.parseToJsonElement("""{"phones":["13800138000"]}"""),
        )
        assertEquals(emptyList<String>(), noGroup.groupNos)
        assertNull(noGroup.primaryGroupNo)
        // 只有手机号不算全空
        assertEquals(false, noGroup.isEmpty)

        val empty = SecondClassActivityParser.parseContact(Json.parseToJsonElement("""{}"""))
        assertEquals(true, empty.isEmpty)
        assertNull(empty.primaryGroupNo)

        assertNull(SecondClassActivityParser.parseContact(null).primaryGroupNo)
        assertNull(SecondClassActivityParser.parseContact(Json.parseToJsonElement("[]")).primaryGroupNo)
    }

    @Test
    fun `parseContact 多群号时 primaryGroupNo 取第一个`() {
        val c = SecondClassActivityParser.parseContact(
            Json.parseToJsonElement("""{"groupNos":["111","222"]}"""),
        )
        assertEquals(listOf("111", "222"), c.groupNos)
        assertEquals("111", c.primaryGroupNo)
    }

    @Test
    fun `filterActivities filters by query and typeName`() {
        val list = SecondClassActivityParser.parseMyActList(
            Json.parseToJsonElement(
                """
                [
                  {"id":"1","title":"Python编程竞赛","addr":"十教","typeName":"智育"},
                  {"id":"2","title":"校园歌手大赛","addr":"大礼堂","typeName":"美育"}
                ]
                """.trimIndent(),
            ),
        )
        assertEquals(1, SecondClassActivityParser.filterActivities(list, "python", null).size)
        assertEquals(1, SecondClassActivityParser.filterActivities(list, "", "美育").size)
        assertEquals(0, SecondClassActivityParser.filterActivities(list, "十教", "美育").size)
    }

    @Test
    fun `sortActivities 按报名开始或活动开始升序且未知时间排最后`() {
        val list = SecondClassActivityParser.parseMyActList(
            Json.parseToJsonElement(
                """
                [
                  {"id":"1","title":"B","signUpTime":"2026-12-03 08:00","startTime":"2026-12-10 09:00"},
                  {"id":"2","title":"A","signUpTime":"2026-12-01 08:00","startTime":"2026-12-20 09:00"},
                  {"id":"3","title":"C","startTime":"2026-12-05 09:00"}
                ]
                """.trimIndent(),
            ),
        )
        assertEquals(
            listOf("2", "1", "3"),
            SecondClassActivityParser.sortActivities(list, 0).map { it.id },
        )
        assertEquals(
            listOf("3", "1", "2"),
            SecondClassActivityParser.sortActivities(list, 1).map { it.id },
        )
        // 最近发布需要发布时间字段，当前没有时保持后端原顺序
        assertEquals(listOf("1", "2", "3"), SecondClassActivityParser.sortActivities(list, 2).map { it.id })
    }

    @Test
    fun `signUpTypeLabel 码值映射报名方式`() {
        // 码值来自 APK activity_launchedcampaign_three 布局 + LaunchedCampaignThreeActivity 字节码
        assertEquals("报名制", SecondClassActivityParser.signUpTypeLabel("1"))
        assertEquals("审核制", SecondClassActivityParser.signUpTypeLabel("2"))
        assertEquals("无需报名", SecondClassActivityParser.signUpTypeLabel("3"))
        // 未知码值原样返回，不猜
        assertEquals("9", SecondClassActivityParser.signUpTypeLabel("9"))
        assertNull(SecondClassActivityParser.signUpTypeLabel(null))
        assertNull(SecondClassActivityParser.signUpTypeLabel(""))
    }

    @Test
    fun `signWayLabel 码值映射签到方式`() {
        // 码值来自 APK ActDetailVo.getSignWayText() 字节码
        assertEquals("扫码签到", SecondClassActivityParser.signWayLabel("1"))
        assertEquals("定位签到", SecondClassActivityParser.signWayLabel("2"))
        assertEquals("活动码签到", SecondClassActivityParser.signWayLabel("3"))
        assertEquals("7", SecondClassActivityParser.signWayLabel("7"))
        assertNull(SecondClassActivityParser.signWayLabel(null))
    }

    @Test
    fun `userIdentityLabel 已知语义映射未知码值原样返回`() {
        // APK 里没有完整身份码表，只确认了 1(活动负责人) / 4(未参加) 两处语义判断
        assertEquals("活动负责人", SecondClassActivityParser.userIdentityLabel("1"))
        assertEquals("未参加", SecondClassActivityParser.userIdentityLabel("4"))
        // 3 等未知码值保持原样
        assertEquals("3", SecondClassActivityParser.userIdentityLabel("3"))
        assertNull(SecondClassActivityParser.userIdentityLabel(null))
    }
}
