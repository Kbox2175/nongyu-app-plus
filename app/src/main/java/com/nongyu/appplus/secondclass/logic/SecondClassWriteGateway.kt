package com.nongyu.appplus.secondclass.logic

/**
 * 第二课堂写操作统一预留接口（纯 Kotlin，无 Android / Compose 依赖）。
 *
 * ## 后端现状对照（`nongyu-backend-plus/internal/school/secondclass` + `work/iciannong-apk`）
 *
 * ### 1. 后端已下发写配方（共 16 条，通过 `GET /school/secondclass/recipe/:id` 获取）：
 * - `secondclass.activity.signInOrOutByQrCode`：扫码签到/签退（`/act/activity/v2.0.0/signInOrOut`）
 * - `secondclass.activity.signInOrOut`：活动签到/签退（`/act/actInfo/v1.0.0/signInOrOut`）
 * - `secondclass.member.updateStatus`：成员审核（`/act/actInfo/v1.0.0/updateActMemberStatus`）
 * - `secondclass.activity.signUp`：活动报名（`/act/actInfo/v1.0.0/updateActMemberStatus`）
 * - `secondclass.activity.cancelSignUp`：取消报名（`/act/actInfo/v1.0.0/updateActMemberStatus`）
 * - `secondclass.eval.add`：活动评价（`/act/eval/v1.0.0/addActEval`）
 * - `secondclass.activity.edit` / `updateNoFile` / `updateWithFile` / `save`：发起/编辑活动
 * - `secondclass.collect.update` / `removeAll`：收藏/取消收藏/清空收藏
 * - `secondclass.file.saveInfo`：活动附件登记
 * - `secondclass.trivia.add` / `delete`：活动花絮增删
 * - `secondclass.reportCard.saveSetting`：成绩单设置保存
 *
 * ### 2. 后端已下发 H5 入口清单（`GET /school/secondclass/h5-entries`）：
 * - `applyCreditSubmit`：自建学分申请（带 token 模板，已托管 PU token 时后端直接下发完整 url）
 * - `creditAppealSubmit`：学时/积分申诉（带 token 模板，已托管 PU token 时后端直接下发完整 url）
 *
 * ### 3. 后端仍待补齐：
 * - **成绩单 PDF 导出/下载**（`reportCardExport`）：目前仅有 `reportCard` / `reportCardPreview` 读接口与 `saveReportCardSetting` 写配方
 */
interface SecondClassWriteGateway {

    sealed interface WriteOutcome {
        data class Success(val message: String) : WriteOutcome
        data class BackendPending(val featureName: String, val missingDetail: String) : WriteOutcome
        data class Failure(val reason: String) : WriteOutcome
    }

    /** 扫码或定位签到/签退（配方 `secondclass.activity.signInOrOutByQrCode` / `signInOrOut`）。 */
    suspend fun signInOrOut(actId: String, qrCodeTimestamp: String? = null): WriteOutcome

    /** 收藏或取消收藏活动（配方 `secondclass.collect.update`）。 */
    suspend fun toggleCollect(actId: String, collect: Boolean): WriteOutcome

    /** 清空我的收藏（配方 `secondclass.collect.removeAll`）。 */
    suspend fun removeAllCollects(): WriteOutcome

    /** 提交活动评价（配方 `secondclass.eval.add`）。 */
    suspend fun submitEval(actId: String, score: Int, content: String): WriteOutcome

    /** 活动报名 / 取消报名（配方 `secondclass.activity.signUp` / `cancelSignUp`）。 */
    suspend fun toggleSignUp(actId: String, signUp: Boolean, memberId: String): WriteOutcome

    /** 提交学分申请（待后端补齐 `applyCreditSubmit` 写配方）。 */
    suspend fun submitApplyCredit(title: String, categoryId: String, description: String): WriteOutcome

    /** 导出成绩单（待后端补齐 `reportCardExport` 接口）。 */
    suspend fun exportReportCard(): WriteOutcome

    /** 提交学时申诉（待后端补齐 `creditAppealSubmit` 接口）。 */
    suspend fun submitCreditAppeal(recordId: String, reason: String): WriteOutcome
}

/** 预备写功能清单描述（供二课主页与功能子页展示状态，零 mock）。 */
enum class SecondClassFeatureStatus {
    /** 后端读/缓存接口已就绪，可直接进入子页面使用。 */
    READY,
    /** 后端写配方已定义（14 条 writeRecipes 之一），客户端写执行器待对接。 */
    RECIPE_READY,
    /** 后端尚未实现对应配方或端点，保留 UI 入口与接口契约。 */
    BACKEND_PENDING,
}

data class SecondClassActionSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val status: SecondClassFeatureStatus,
    val targetPage: String? = null,
    val backendNote: String = "",
)

object SecondClassActionCatalog {
    val entries: List<SecondClassActionSpec> = listOf(
        SecondClassActionSpec(
            id = "my_activities",
            title = "我的活动",
            subtitle = "报名记录与签到状态",
            status = SecondClassFeatureStatus.READY,
            targetPage = "second_class:my_activities",
        ),
        SecondClassActionSpec(
            id = "credits",
            title = "学分与综测",
            subtitle = "学时明细与校内排名",
            status = SecondClassFeatureStatus.READY,
            targetPage = "second_class:credits",
        ),
        SecondClassActionSpec(
            id = "collect",
            title = "我的收藏",
            subtitle = "收藏的活动与管理",
            status = SecondClassFeatureStatus.READY,
            targetPage = "second_class:collect",
        ),
        SecondClassActionSpec(
            id = "honesty",
            title = "诚信与规则",
            subtitle = "诚信分与学分认定规则",
            status = SecondClassFeatureStatus.READY,
            targetPage = "second_class:honesty",
        ),
        SecondClassActionSpec(
            id = "overview",
            title = "二课档案",
            subtitle = "完整数据与个人档案",
            status = SecondClassFeatureStatus.READY,
            targetPage = "second_class:overview",
        ),
        SecondClassActionSpec(
            id = "apply_credit",
            title = "学分申请",
            subtitle = "在线提交自建学分",
            status = SecondClassFeatureStatus.READY,
            targetPage = "second_class:actions",
            backendNote = "在线填写并提交自建学分材料",
        ),
        SecondClassActionSpec(
            id = "credit_appeal",
            title = "学时申诉",
            subtitle = "学时积分异议申诉",
            status = SecondClassFeatureStatus.READY,
            targetPage = "second_class:actions",
            backendNote = "对已发学时或积分有疑问时可在线提交申诉",
        ),
        SecondClassActionSpec(
            id = "scan_checkin",
            title = "扫码签到",
            subtitle = "活动现场扫码签到",
            status = SecondClassFeatureStatus.RECIPE_READY,
            targetPage = "explore:me:scan",
            backendNote = "支持智能识别二课签到码、签退码、好友码等",
        ),
        SecondClassActionSpec(
            id = "signup",
            title = "活动报名",
            subtitle = "浏览活动一键报名",
            status = SecondClassFeatureStatus.RECIPE_READY,
            targetPage = "second_class:actions",
            backendNote = "可在探索页或活动详情页直接报名与取消报名",
        ),
        SecondClassActionSpec(
            id = "report_export",
            title = "二课成绩单",
            subtitle = "查看成绩单与学分构成",
            status = SecondClassFeatureStatus.BACKEND_PENDING,
            targetPage = "second_class:credits",
            backendNote = "暂可在「学分与综测」查看成绩单明细，PDF 导出即将支持",
        ),
    )
}
