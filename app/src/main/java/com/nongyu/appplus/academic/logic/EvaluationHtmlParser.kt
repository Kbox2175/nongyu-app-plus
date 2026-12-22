package com.nongyu.appplus.academic.logic

import java.net.URLEncoder

/**
 * 教务课程评价列表条目（纯 Kotlin，无 Android / Compose 依赖）。
 *
 * 对应 `docs/tech/实测-教务评教接口契约.md` §3。
 */
data class EvaluationItem(
    val term: String,
    val courseName: String,
    val teacher: String,
    val courseNature: String,
    val openedText: String,
    val evaluated: Boolean,
    val conclusion: String,
    val suggestion: String,
    val bh: String?,
    val rawHref: String?,
)

data class EvaluationDimension(
    val fieldName: String,
    val suggestionField: String,
    val title: String,
    val description: String,
)

data class EvaluationFormSpec(
    val actionUrl: String,
    val hiddenFields: Map<String, String>,
    val submitName: String,
    val submitValue: String,
    val dimensions: List<EvaluationDimension>,
)

sealed interface EvaluationSubmitOutcome {
    data class Success(val message: String) : EvaluationSubmitOutcome
    data class Error(val message: String) : EvaluationSubmitOutcome
}

data class CourseReviewSyncPayload(
    val courseName: String,
    val teacherName: String,
    val rating: Int,
    val body: String,
)

/**
 * 教务课程评价列表页（`/xuesheng/pj/pj/index.asp`，GB2312 HTML）与表单页（`baojia.asp`）纯函数解析器。
 */
object EvaluationHtmlParser {

    private val trRegex = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val tdRegex = Regex("<td[^>]*>(.*?)</td>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val hrefRegex = Regex("""href\s*=\s*["']?([^"'\s>]*baojia\.asp[^"'\s>]*)["']?""", RegexOption.IGNORE_CASE)
    private val formActionRegex = Regex("""<form[^>]*\baction\s*=\s*["']?([^"'\s>]+)["']?""", RegexOption.IGNORE_CASE)
    private val inputTagRegex = Regex("""<input\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val alertRegex = Regex("""alert\s*\(\s*['"]([^'"]+)['"]\s*\)""", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("<[^>]+>")
    private val wsRegex = Regex("\\s+")

    private val defaultDimensions = listOf(
        EvaluationDimension("pj1", "jy1", "授课内容", "教学内容深浅难易适度，符合学生发展需要；内容充实，理论联系实践，重点难点突出"),
        EvaluationDimension("pj2", "jy2", "授课方法", "教学组织严谨，普通话授课，用语精炼；课件设计合理或配有适当板书"),
        EvaluationDimension("pj3", "jy3", "授课态度", "遵守教学纪律，按时上下课；衣着得体，精神饱满；辅导答疑耐心细致"),
        EvaluationDimension("pj4", "jy4", "课堂管理", "爱护学生，师生关系良好；对课堂秩序进行有效管理"),
        EvaluationDimension("pj5", "jy5", "授课效果", "基本理论和基础知识清楚，有助于提高学生分析问题和解决问题的能力"),
    )

    fun parse(html: String): List<EvaluationItem> {
        if (html.isBlank()) return emptyList()
        val results = mutableListOf<EvaluationItem>()
        for (trMatch in trRegex.findAll(html)) {
            val rowHtml = trMatch.groupValues[1]
            val cells = tdRegex.findAll(rowHtml).map { it.groupValues[1] }.toList()
            if (cells.size < 7) continue

            val texts = cells.map { cleanText(it) }
            // 过滤表头行
            if (texts[0] == "序号" || texts[1] == "学期" || texts[2] == "课程") continue
            // 仅保留合法学期/课程行（学期形如 2026-2027-1 或非空课程名）
            val term = texts.getOrNull(1).orEmpty()
            val courseName = texts.getOrNull(2).orEmpty()
            val teacher = texts.getOrNull(3).orEmpty()
            if (courseName.isBlank() || teacher.isBlank()) continue

            val courseNature = texts.getOrNull(4).orEmpty()
            val openedText = texts.getOrNull(5).orEmpty()
            val evalStateText = texts.getOrNull(6).orEmpty()
            val conclusion = texts.getOrNull(7).orEmpty()
            val suggestion = texts.getOrNull(8).orEmpty()

            val href = hrefRegex.find(rowHtml)?.groupValues?.get(1)?.let { decodeEntities(it) }
            val evaluated = evalStateText.contains("已评价") || (href == null && texts.lastOrNull()?.contains("已评价") == true)
            val bh = href?.let { extractQueryParam(it, "bh") }

            results.add(
                EvaluationItem(
                    term = term,
                    courseName = courseName,
                    teacher = teacher,
                    courseNature = courseNature,
                    openedText = openedText,
                    evaluated = evaluated,
                    conclusion = conclusion,
                    suggestion = suggestion,
                    bh = bh,
                    rawHref = href,
                ),
            )
        }
        return results
    }

    /**
     * 把 `baojia.asp?bh=...&jshi=...&kc=...` 相对链接解析为完整的评教表单 URL，
     * 并对 `jshi` / `kc` 按 GBK 编码（对齐实测契约 §3）。
     */
    fun resolveFormUrl(listUrl: String, item: EvaluationItem): String? {
        if (listUrl.isBlank()) return null
        val baseDir = listUrl.substringBefore('?').substringBeforeLast('/') + "/"
        val bh = item.bh?.takeIf { it.isNotBlank() }
            ?: item.rawHref?.let { extractQueryParam(it, "bh") }
            ?: return null
        val encodedTeacher = encodeGbk(item.teacher)
        val encodedCourse = encodeGbk(item.courseName)
        return "${baseDir}baojia.asp?bh=$bh&jshi=$encodedTeacher&kc=$encodedCourse"
    }

    private fun extractQueryParam(url: String, key: String): String? {
        val query = url.substringAfter('?', "")
        if (query.isBlank()) return null
        return query.split('&')
            .firstOrNull { it.startsWith("$key=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    /**
     * 解析 `baojia.asp` HTML，提取提交目标（默认同目录下 `pjsave.asp`）、全部 hidden 字段与提交按钮。
     */
    fun parseForm(html: String, formUrl: String, fallbackItem: EvaluationItem): EvaluationFormSpec {
        val baseDir = formUrl.substringBefore('?').substringBeforeLast('/') + "/"
        val rawAction = formActionRegex.find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val actionUrl = when {
            rawAction.startsWith("http://", ignoreCase = true) ||
                rawAction.startsWith("https://", ignoreCase = true) -> rawAction
            rawAction.startsWith("/") -> {
                val schemeEnd = formUrl.indexOf("://")
                val hostEnd = if (schemeEnd >= 0) formUrl.indexOf('/', schemeEnd + 3) else -1
                if (hostEnd > 0) formUrl.substring(0, hostEnd) + rawAction else "${baseDir}pjsave.asp"
            }
            rawAction.isNotBlank() -> "$baseDir$rawAction"
            else -> "${baseDir}pjsave.asp"
        }

        val hidden = linkedMapOf<String, String>()
        var submitName = "cmdok"
        var submitValue = "确 定"

        for (match in inputTagRegex.findAll(html)) {
            val tag = match.value
            val type = attrOf(tag, "type")?.lowercase().orEmpty()
            val name = attrOf(tag, "name")?.takeIf { it.isNotBlank() } ?: continue
            val value = attrOf(tag, "value").orEmpty()
            when (type) {
                "hidden" -> hidden[name] = value
                "submit" -> if (name.equals("cmdok", ignoreCase = true)) {
                    submitName = name
                    if (value.isNotBlank()) submitValue = value
                }
            }
        }

        // 确保契约必需的 jshi / kc / bh 存在
        if (!hidden.containsKey("jshi") && fallbackItem.teacher.isNotBlank()) {
            hidden["jshi"] = fallbackItem.teacher
        }
        if (!hidden.containsKey("kc") && fallbackItem.courseName.isNotBlank()) {
            hidden["kc"] = fallbackItem.courseName
        }
        val fallbackBh = fallbackItem.bh ?: fallbackItem.rawHref?.let { extractQueryParam(it, "bh") }
        if (!hidden.containsKey("bh") && !fallbackBh.isNullOrBlank()) {
            hidden["bh"] = fallbackBh
        }

        return EvaluationFormSpec(
            actionUrl = actionUrl,
            hiddenFields = hidden,
            submitName = submitName,
            submitValue = submitValue,
            dimensions = defaultDimensions,
        )
    }

    /**
     * 按实测契约 §5 构造 `application/x-www-form-urlencoded`（GBK 编码）提交体：
     * `pj1..pj5`（1=满意 / 2=基本满意 / 3=不满意）、`jy1..jy5`、`jshi`、`kc`、`bh`、`cmdok`。
     */
    fun buildSubmitBody(
        form: EvaluationFormSpec,
        ratings: Map<String, Int>,
        suggestions: Map<String, String>,
    ): String {
        val pairs = mutableListOf<String>()
        for (dim in form.dimensions) {
            val rating = (ratings[dim.fieldName] ?: 1).coerceIn(1, 3)
            pairs.add("${encodeGbk(dim.fieldName)}=$rating")
        }
        for (dim in form.dimensions) {
            val text = suggestions[dim.suggestionField].orEmpty().trim()
            pairs.add("${encodeGbk(dim.suggestionField)}=${encodeGbk(text)}")
        }
        for ((k, v) in form.hiddenFields) {
            pairs.add("${encodeGbk(k)}=${encodeGbk(v)}")
        }
        pairs.add("${encodeGbk(form.submitName)}=${encodeGbk(form.submitValue)}")
        return pairs.joinToString("&")
    }

    /** 判别 `POST pjsave.asp` 返回结果（含 302 跳转、JS `alert(...)` 与页面文本）。 */
    fun interpretSubmitResponse(
        statusCode: Int,
        location: String?,
        html: String,
    ): EvaluationSubmitOutcome {
        if (statusCode in 300..399) {
            val loc = location.orEmpty()
            return if (loc.contains("/wui/", ignoreCase = true) || loc.contains("login", ignoreCase = true)) {
                EvaluationSubmitOutcome.Error("WebVPN 会话已失效，请重新登录后再提交")
            } else {
                EvaluationSubmitOutcome.Success("评教提交成功")
            }
        }
        if (statusCode !in 200..299) {
            return EvaluationSubmitOutcome.Error("评教提交失败：HTTP $statusCode")
        }
        val alertMsg = alertRegex.find(html)?.groupValues?.getOrNull(1)?.trim()
        val plain = cleanText(html)
        val combined = listOfNotNull(alertMsg, plain.takeIf { it.isNotBlank() }).joinToString(" ")

        if (combined.contains("登录") || combined.contains("川农e认证") || combined.contains("超时")) {
            return EvaluationSubmitOutcome.Error("WebVPN 会话已失效，请重新登录后再提交")
        }
        if (combined.contains("失败") || combined.contains("错误") || combined.contains("请填写") || combined.contains("未选择")) {
            return EvaluationSubmitOutcome.Error(alertMsg ?: "提交未通过校验，请检查评教内容")
        }
        if (combined.contains("成功") || combined.contains("感谢") || combined.contains("已评价") || combined.contains("完成")) {
            return EvaluationSubmitOutcome.Success(alertMsg ?: "评教提交成功")
        }
        return if (!alertMsg.isNullOrBlank()) {
            EvaluationSubmitOutcome.Success(alertMsg)
        } else {
            EvaluationSubmitOutcome.Success("评教已提交")
        }
    }

    /**
     * 把教务 5 维评教（1=满意 / 2=基本满意 / 3=不满意）与建议文本，
     * 汇总成 `POST /posts`（`board="course_review"`）所需的星级（1..5）与正文。
     */
    fun toCourseReviewPayload(
        item: EvaluationItem,
        dimensions: List<EvaluationDimension>,
        ratings: Map<String, Int>,
        suggestions: Map<String, String>,
    ): CourseReviewSyncPayload {
        val scores = dimensions.map { dim ->
            when ((ratings[dim.fieldName] ?: 1).coerceIn(1, 3)) {
                1 -> 5
                2 -> 3
                else -> 1
            }
        }
        val avgRating = if (scores.isEmpty()) 5 else kotlin.math.round(scores.average()).toInt().coerceIn(1, 5)
        val dimSummary = dimensions.joinToString(" · ") { dim ->
            val label = when ((ratings[dim.fieldName] ?: 1).coerceIn(1, 3)) {
                1 -> "满意"
                2 -> "基本满意"
                else -> "不满意"
            }
            "${dim.title}：$label"
        }
        val adviceLines = dimensions.mapNotNull { dim ->
            val text = suggestions[dim.suggestionField].orEmpty().trim()
            if (text.isNotBlank()) "${dim.title}建议：$text" else null
        }
        val body = buildString {
            append(dimSummary)
            if (adviceLines.isNotEmpty()) {
                append("\n")
                append(adviceLines.joinToString("\n"))
            }
        }
        return CourseReviewSyncPayload(
            courseName = item.courseName.trim(),
            teacherName = item.teacher.trim(),
            rating = avgRating,
            body = body,
        )
    }

    private fun attrOf(tag: String, attrName: String): String? {
        val regex = Regex("""\b$attrName\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE)
        val m = regex.find(tag) ?: return null
        return m.groupValues.drop(1).firstOrNull { it.isNotEmpty() }?.let { decodeEntities(it) }
    }

    private fun encodeGbk(raw: String): String =
        runCatching { URLEncoder.encode(raw, "GBK") }.getOrDefault(raw)

    private fun cleanText(rawHtml: String): String =
        decodeEntities(tagRegex.replace(rawHtml, " "))
            .replace(wsRegex, " ")
            .trim()

    private fun decodeEntities(s: String): String = s
        .replace("&nbsp;", " ", ignoreCase = true)
        .replace("&nbsp", " ", ignoreCase = true)
        .replace("&amp;", "&", ignoreCase = true)
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
        .replace("&#39;", "'")
}
