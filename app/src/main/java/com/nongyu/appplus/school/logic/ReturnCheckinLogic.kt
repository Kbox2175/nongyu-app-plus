package com.nongyu.appplus.school.logic

import com.nongyu.appplus.net.model.SignInRequest
import com.nongyu.appplus.net.model.SignTaskDto
import com.nongyu.appplus.net.model.SignTaskLocationDto
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 回校签到任务操作与定位范围判定逻辑（纯 Kotlin，无 Android / Compose 依赖）。
 */
enum class ReturnCheckinAction(val label: String) {
    CHECK_IN("去签到"),
    CHECK_OUT("去签退"),
    DETAIL("详情"),
}

data class MatchedCheckinLocation(
    val location: SignTaskLocationDto?,
    val distanceMeters: Double,
    /** 0 = 范围内，1 = 范围外 */
    val signInOutRange: Int,
)

object ReturnCheckinLogic {

    /**
     * 对齐学工移动端与 `docs/后端已就绪-学工周点名对接.md` §2：
     * - `isBackSign && state=="YES" && backState=="NO"` → 去签退
     * - 否则 `state=="NO"` → 去签到
     * - 其余 → 详情
     */
    fun actionOf(task: SignTaskDto): ReturnCheckinAction = when {
        task.isBackSign && task.state.equals("YES", ignoreCase = true) &&
            task.backState.equals("NO", ignoreCase = true) -> ReturnCheckinAction.CHECK_OUT
        task.state.equals("NO", ignoreCase = true) -> ReturnCheckinAction.CHECK_IN
        else -> ReturnCheckinAction.DETAIL
    }

    /** 签到方式中文展示。 */
    fun typeLabel(type: String): String = when (type.uppercase()) {
        "LOCATION" -> "定位签到"
        "PHOTO" -> "拍照签到"
        "PHOTO_LOCATION" -> "拍照+定位"
        "SCAN" -> "扫码签到"
        else -> type
    }

    /** 计算两点球面距离（米，Haversine 公式）。 */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return r * c
    }

    /** 在任务地点列表中寻找最近且（优先）落在 `rangeDistance` 范围内的地点。 */
    fun matchLocation(
        latitude: Double,
        longitude: Double,
        locations: List<SignTaskLocationDto>,
    ): MatchedCheckinLocation {
        if (locations.isEmpty()) {
            return MatchedCheckinLocation(location = null, distanceMeters = Double.MAX_VALUE, signInOutRange = 1)
        }
        var nearestLoc: SignTaskLocationDto? = null
        var nearestDist = Double.MAX_VALUE
        for (loc in locations) {
            val lat = loc.latitude?.toDoubleOrNull() ?: continue
            val lon = loc.longitude?.toDoubleOrNull() ?: continue
            val dist = distanceMeters(latitude, longitude, lat, lon)
            if (dist <= loc.rangeDistance) {
                return MatchedCheckinLocation(location = loc, distanceMeters = dist, signInOutRange = 0)
            }
            if (dist < nearestDist) {
                nearestDist = dist
                nearestLoc = loc
            }
        }
        return MatchedCheckinLocation(location = nearestLoc, distanceMeters = nearestDist, signInOutRange = 1)
    }

    /**
     * 按签到 / 签退类型构造提交体（签退地点字段名固定 `taskLocationBackUuidBack`）。
     */
    fun buildSignInRequest(
        task: SignTaskDto,
        action: ReturnCheckinAction,
        method: String,
        latitude: Double? = null,
        longitude: Double? = null,
        matched: MatchedCheckinLocation? = null,
        address: String? = null,
        attachmentGroupId: String? = null,
    ): SignInRequest {
        val m = method.uppercase()
        val needsLocation = m == "LOCATION" || m == "PHOTO_LOCATION"
        val needsPhoto = m == "PHOTO" || m == "PHOTO_LOCATION"
        val latStr = if (needsLocation) latitude?.toString() else null
        val lonStr = if (needsLocation) longitude?.toString() else null
        val outRange = if (needsLocation) matched?.signInOutRange else null
        val locUuid = if (needsLocation && matched?.signInOutRange == 0) {
            matched.location?.taskLocationUuid.orEmpty()
        } else if (needsLocation) {
            ""
        } else {
            null
        }
        val addr = if (needsLocation) address?.trim()?.takeIf { it.isNotEmpty() } else null
        val att = if (needsPhoto) attachmentGroupId?.trim()?.takeIf { it.isNotEmpty() } else null

        return if (action == ReturnCheckinAction.CHECK_OUT) {
            SignInRequest(
                taskUuid = task.uuid,
                taskBatchUuid = task.taskBatchUuid,
                signInBackType = m,
                latitudeBack = latStr,
                longitudeBack = lonStr,
                taskLocationBackUuidBack = locUuid,
                attachmentBackUuid = att,
                signInOutRange = outRange,
                signInAddress = addr,
            )
        } else {
            SignInRequest(
                taskUuid = task.uuid,
                taskBatchUuid = task.taskBatchUuid,
                signInType = m,
                latitude = latStr,
                longitude = lonStr,
                taskLocationUuid = locUuid,
                attachmentUuid = att,
                signInOutRange = outRange,
                signInAddress = addr,
            )
        }
    }

    /** 把后端错误码映射为可读提示文案。 */
    fun formatErrorMessage(code: String?, serverMessage: String?, httpCode: Int? = null): String =
        when (code) {
            "school_auth_required" -> "学校登录态已失效，请重新完成学校统一身份认证登录"
            "sign_rejected" -> serverMessage?.takeIf { it.isNotBlank() } ?: "学工系统拒绝了本次回校签到"
            "invalid_params" -> serverMessage?.takeIf { it.isNotBlank() } ?: "签到参数不完整或格式有误"
            "task_not_found" -> "未找到对应的回校签到任务"
            "payload_too_large" -> "照片文件过大（上限 10 MiB）"
            "upstream_error" -> "学工系统暂时不可达，请稍后重试"
            "unauthorized" -> "登录状态已失效，请重新登录"
            else -> serverMessage?.takeIf { it.isNotBlank() }
                ?: httpCode?.let { "请求失败（HTTP $it）" }
                ?: "网络异常，请稍后重试"
        }
}
