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

/**
 * 教务课程评价列表页（`/xuesheng/pj/pj/index.asp`，GB2312 HTML）纯函数解析器。
 */
object EvaluationHtmlParser {

    private val trRegex = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val tdRegex = Regex("<td[^>]*>(.*?)</td>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val hrefRegex = Regex("""href\s*=\s*["']?([^"'\s>]*baojia\.asp[^"'\s>]*)["']?""", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("<[^>]+>")
    private val wsRegex = Regex("\\s+")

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
