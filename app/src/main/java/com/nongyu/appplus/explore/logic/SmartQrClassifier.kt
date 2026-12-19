package com.nongyu.appplus.explore.logic

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 智能扫码分类器（纯 Kotlin，无 Android 依赖）。
 *
 * 统一识别：
 * 1. 第二课堂签到码 / 签退码（JSON、URL Query、`signIn:`/`signOut:`/`actId:` 等格式）
 * 2. 农屿深链（`nongyu://...`）
 * 3. 普通网页链接（`http://` / `https://`）
 * 4. 好友码 / 群聊码 / 其它二维码（交由后端 `/social/qr/resolve` 解析）
 */
object SmartQrClassifier {

    sealed interface Intent {
        data class SecondClassCheckIn(
            val actId: String,
            val timestamp: String?,
            val isSignOutHint: Boolean,
        ) : Intent

        data class DeepLink(val uri: String) : Intent
        data class WebUrl(val url: String) : Intent
        data class SocialOrUnknown(val rawCode: String) : Intent
    }

    fun classify(rawCode: String): Intent {
        val code = rawCode.trim()
        if (code.isEmpty()) return Intent.SocialOrUnknown(code)

        // 1. 农屿深链
        if (code.startsWith("nongyu://", ignoreCase = true)) {
            return Intent.DeepLink(code)
        }

        // 2. JSON 形态的二课签到/签退码
        if (code.startsWith("{") && code.endsWith("}")) {
            parseJsonSecondClass(code)?.let { return it }
        }

        // 3. URL / Query 形态的二课签到/签退码
        parseQuerySecondClass(code)?.let { return it }

        // 4. 前缀键值形态：signIn:123 / signOut:123 / actId:123 / activityId=123
        parsePrefixSecondClass(code)?.let { return it }

        // 5. 普通 HTTP(S) 链接（先让后端 social/qr/resolve 尝试识别，失败则提供网页打开）
        if (code.startsWith("http://", ignoreCase = true) ||
            code.startsWith("https://", ignoreCase = true)
        ) {
            return Intent.WebUrl(code)
        }

        return Intent.SocialOrUnknown(code)
    }

    private fun parseJsonSecondClass(code: String): Intent.SecondClassCheckIn? {
        val obj = runCatching { Json.parseToJsonElement(code) as? JsonObject }.getOrNull()
            ?: return null
        val actId = obj.str("activityId") ?: obj.str("actId") ?: obj.str("id")
        if (actId.isNullOrBlank()) return null

        val ts = obj.str("qrCodeTimestamp") ?: obj.str("timestamp") ?: obj.str("codeTime")
        val typeHint = listOfNotNull(obj.str("type"), obj.str("action"), obj.str("mode"))
            .joinToString(" ")
            .lowercase()
        val isSignOut = typeHint.contains("out") || typeHint.contains("签退") || typeHint.contains("back")
        return Intent.SecondClassCheckIn(
            actId = actId,
            timestamp = ts,
            isSignOutHint = isSignOut,
        )
    }

    private fun parseQuerySecondClass(code: String): Intent.SecondClassCheckIn? {
        val queryStart = code.indexOf('?')
        val query = when {
            queryStart >= 0 -> code.substring(queryStart + 1)
            code.contains("activityId=", ignoreCase = true) ||
                code.contains("actId=", ignoreCase = true) -> code
            else -> return null
        }
        val params = query.split('&').mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) return@mapNotNull null
            part.substring(0, eq).trim() to part.substring(eq + 1).trim()
        }.toMap()

        val actId = params["activityId"] ?: params["actId"] ?: return null
        if (actId.isBlank()) return null
        val ts = params["qrCodeTimestamp"] ?: params["timestamp"] ?: params["codeTime"]
        val lower = code.lowercase()
        val isSignOut = lower.contains("signout") ||
            lower.contains("checkout") ||
            lower.contains("签退") ||
            params["type"]?.lowercase() == "out"
        return Intent.SecondClassCheckIn(
            actId = actId,
            timestamp = ts,
            isSignOutHint = isSignOut,
        )
    }

    private fun parsePrefixSecondClass(code: String): Intent.SecondClassCheckIn? {
        val match = Regex(
            pattern = "^(signIn|signOut|checkin|checkout|actId|activityId)[:=](.+)$",
            option = RegexOption.IGNORE_CASE,
        ).matchEntire(code) ?: return null
        val prefix = match.groupValues[1].lowercase()
        val value = match.groupValues[2].trim()
        if (value.isBlank()) return null
        return Intent.SecondClassCheckIn(
            actId = value,
            timestamp = null,
            isSignOutHint = prefix == "signout" || prefix == "checkout",
        )
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
}
