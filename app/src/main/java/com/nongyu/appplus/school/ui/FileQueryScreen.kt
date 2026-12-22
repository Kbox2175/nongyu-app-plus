package com.nongyu.appplus.school.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.FileQueryDetailRequest
import com.nongyu.appplus.net.model.FileQueryItemDto
import com.nongyu.appplus.net.model.FileQueryListRequest
import com.nongyu.appplus.net.model.FileQueryResourceDto
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.school.logic.FileQueryLogic
import com.nongyu.appplus.shell.model.AppPageId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Response

/**
 * 学工「文件查询」列表页（SSOT：`academic:file_query`）。
 *
 * 对应后端 `POST /school/xsgz/file-query/list`（只读，不缓存）。
 */
@Composable
fun FileQueryListScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onOpenPage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val bgColor = if (isNight) Color(0xFF0E1512) else Color.White
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var keyword by remember { mutableStateOf("") }
    var submittedKeyword by remember { mutableStateOf("") }
    var refreshTick by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var totalCount by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<FileQueryItemDto>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    suspend fun loadPage(page: Int, key: String, append: Boolean) {
        if (append) loadingMore = true else loading = true
        errorMsg = null
        val res = withContext(Dispatchers.IO) {
            runCatching {
                NetHolder.xsgzFileQuery(context).list(
                    FileQueryListRequest(currentPage = page, pageSize = 10, key = key.trim()),
                )
            }.getOrNull()
        }
        when {
            res == null -> {
                if (!append) items = emptyList()
                errorMsg = "请求文件列表失败（网络异常）"
            }
            res.isSuccessful -> {
                val body = res.body()
                val newData = body?.data.orEmpty()
                currentPage = body?.currentPage ?: page
                totalPages = body?.pages ?: 1
                totalCount = body?.totalCount ?: newData.size
                items = if (append) items + newData else newData
            }
            else -> {
                if (!append) items = emptyList()
                val err = NetJson.parseErrorEnvelope(res.errorBody())
                errorMsg = FileQueryLogic.formatErrorMessage(err?.code, err?.message, res.code())
            }
        }
        loading = false
        loadingMore = false
    }

    LaunchedEffect(visible, submittedKeyword, refreshTick) {
        if (!visible) return@LaunchedEffect
        loadPage(page = 1, key = submittedKeyword, append = false)
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "文件查询",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
        headerTrailing = {
            Text(
                text = if (loading) "刷新中…" else "刷新",
                color = titleColor,
                fontSize = (11.5f * uiScale).sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(cardSoftBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(999.dp))
                    .clickable(enabled = !loading) { refreshTick++ }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 搜索框
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    if (keyword.isEmpty()) {
                        Text("搜索文件名关键词", color = subColor, fontSize = (12.5f * uiScale).sp)
                    }
                    BasicTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        singleLine = true,
                        textStyle = TextStyle(color = titleColor, fontSize = (13f * uiScale).sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent)
                        .clickable {
                            submittedKeyword = keyword.trim()
                            refreshTick++
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text("搜索", color = Color.White, fontSize = (13f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (totalCount > 0 && !loading) {
                Text("共 $totalCount 份文件", color = subColor, fontSize = (11.5f * uiScale).sp)
            }

            if (loading && items.isEmpty()) {
                Text("正在获取文件列表…", color = subColor, fontSize = (12.5f * uiScale).sp)
            }

            errorMsg?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x22DC2626))
                        .border(1.dp, Color(0x55DC2626), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text(msg, color = Color(0xFFDC2626), fontSize = (12.5f * uiScale).sp)
                }
            }

            if (!loading && errorMsg == null && items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("暂无符合条件的文件", color = subColor, fontSize = (13f * uiScale).sp)
                }
            }

            items.forEach { item ->
                val isPdf = item.fileType.equals("FILE_TYPE_PDF", ignoreCase = true)
                val badgeColor = if (isPdf) Color(0xFF6366F1) else accent
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = item.uuid.isNotBlank()) {
                            onOpenPage(AppPageId.academicFileQueryDetail(item.uuid))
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
                            text = item.fileName.ifBlank { "未命名文件" },
                            color = titleColor,
                            fontSize = (14f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Text(
                            text = item.fileTypeName?.takeIf { it.isNotBlank() } ?: if (isPdf) "PDF" else "文件",
                            color = badgeColor,
                            fontSize = (11f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    val meta = buildList {
                        item.releaseTime?.takeIf { it.isNotBlank() }?.let { add(it) }
                        item.unitName?.takeIf { it.isNotBlank() }?.let { add(it) }
                        if (item.readCount > 0) add("阅读 ${item.readCount}")
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, color = subColor, fontSize = (11.5f * uiScale).sp)
                    }
                }
            }

            if (currentPage < totalPages) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .clickable(enabled = !loadingMore) {
                            scope.launch {
                                loadPage(page = currentPage + 1, key = submittedKeyword, append = true)
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (loadingMore) "加载中…" else "加载更多（$currentPage/$totalPages）",
                        color = titleColor,
                        fontSize = (12.5f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * 学工「文件查询」详情与 PDF 逐页图片预览页（SSOT：`academic:file_query:detail:<uuid>`）。
 *
 * 预览图按需拉取并在当前页面生命周期内做内存缓存。
 */
@Composable
fun FileQueryDetailScreen(
    uuid: String?,
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onOpenPage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var loading by remember { mutableStateOf(false) }
    var item by remember { mutableStateOf<FileQueryItemDto?>(null) }
    var resources by remember { mutableStateOf<List<FileQueryResourceDto>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val imageCache = remember(uuid) { mutableStateMapOf<String, ImageBitmap>() }
    val loadingResources = remember(uuid) { mutableStateMapOf<String, Boolean>() }
    val resourceErrors = remember(uuid) { mutableStateMapOf<String, String>() }

    fun loadPreview(resourceUuid: String) {
        if (resourceUuid.isBlank()) return
        if (imageCache.containsKey(resourceUuid) || loadingResources[resourceUuid] == true) return
        loadingResources[resourceUuid] = true
        resourceErrors.remove(resourceUuid)
        scope.launch {
            val res: Response<com.nongyu.appplus.net.model.FileQueryPreviewResponse>? =
                withContext(Dispatchers.IO) {
                    runCatching { NetHolder.xsgzFileQuery(context).preview(resourceUuid) }.getOrNull()
                }
            if (res == null) {
                resourceErrors[resourceUuid] = "预览加载失败（网络异常）"
            } else if (!res.isSuccessful) {
                val err = NetJson.parseErrorEnvelope(res.errorBody())
                resourceErrors[resourceUuid] = FileQueryLogic.formatErrorMessage(err?.code, err?.message, res.code())
            } else {
                val bmp = withContext(Dispatchers.Default) {
                    val bytes = FileQueryLogic.decodeDataUrl(res.body()?.dataUrl) ?: return@withContext null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
                if (bmp != null) {
                    imageCache[resourceUuid] = bmp
                } else {
                    resourceErrors[resourceUuid] = "图片解码失败"
                }
            }
            loadingResources[resourceUuid] = false
        }
    }

    LaunchedEffect(visible, uuid) {
        if (!visible) return@LaunchedEffect
        val fileUuid = uuid?.takeIf { it.isNotBlank() }
        if (fileUuid == null) {
            errorMsg = "缺少文件标识"
            return@LaunchedEffect
        }
        loading = true
        errorMsg = null
        item = null
        resources = emptyList()

        val res = withContext(Dispatchers.IO) {
            runCatching {
                NetHolder.xsgzFileQuery(context).detail(FileQueryDetailRequest(uuid = fileUuid))
            }.getOrNull()
        }
        when {
            res == null -> errorMsg = "获取文件详情失败（网络异常）"
            !res.isSuccessful -> {
                val err = NetJson.parseErrorEnvelope(res.errorBody())
                errorMsg = FileQueryLogic.formatErrorMessage(err?.code, err?.message, res.code())
            }
            else -> {
                val detail = res.body()
                item = detail
                val pdfGroup = detail?.pdfImageFileUuid?.takeIf { it.isNotBlank() }
                val singleFile = detail?.fileUuid?.takeIf { it.isNotBlank() }
                if (detail?.fileType.equals("FILE_TYPE_PDF", ignoreCase = true) && pdfGroup != null) {
                    val rRes = withContext(Dispatchers.IO) {
                        runCatching { NetHolder.xsgzFileQuery(context).resources(pdfGroup) }.getOrNull()
                    }
                    if (rRes?.isSuccessful == true) {
                        val sorted = FileQueryLogic.sortResources(rRes.body().orEmpty())
                        resources = sorted
                        sorted.firstOrNull()?.uuid?.let { loadPreview(it) }
                    } else if (rRes != null) {
                        val err = NetJson.parseErrorEnvelope(rRes.errorBody())
                        errorMsg = FileQueryLogic.formatErrorMessage(err?.code, err?.message, rRes.code())
                    }
                } else if (singleFile != null) {
                    loadPreview(singleFile)
                }
            }
        }
        loading = false
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = item?.fileName?.ifBlank { "文件详情" } ?: "文件详情",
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
            if (loading) {
                Text("正在加载文件详情…", color = subColor, fontSize = (13f * uiScale).sp)
            }

            errorMsg?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x22DC2626))
                        .border(1.dp, Color(0x55DC2626), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text(msg, color = Color(0xFFDC2626), fontSize = (12.5f * uiScale).sp)
                }
            }

            val current = item
            if (current != null) {
                // 元信息卡
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(current.fileName, color = titleColor, fontSize = (15f * uiScale).sp, fontWeight = FontWeight.Bold)
                    val meta = buildList {
                        current.fileTypeName?.takeIf { it.isNotBlank() }?.let { add(it) }
                        current.releaseTime?.takeIf { it.isNotBlank() }?.let { add(it) }
                        current.unitName?.takeIf { it.isNotBlank() }?.let { add(it) }
                        if (current.readCount > 0) add("阅读 ${current.readCount}")
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, color = subColor, fontSize = (12f * uiScale).sp)
                    }
                }

                // PDF 逐页图片
                if (resources.isNotEmpty()) {
                    resources.forEachIndexed { idx, resItem ->
                        val bmp = imageCache[resItem.uuid]
                        val isResLoading = loadingResources[resItem.uuid] == true
                        val resErr = resourceErrors[resItem.uuid]
                        val sizeText = FileQueryLogic.formatFileSize(resItem.size)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "第 ${idx + 1} 页${if (sizeText.isNotBlank()) " · $sizeText" else ""}",
                                    color = titleColor,
                                    fontSize = (12.5f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (bmp == null && !isResLoading) {
                                    Text(
                                        text = if (resErr != null) "重试" else "加载预览",
                                        color = accent,
                                        fontSize = (12f * uiScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { loadPreview(resItem.uuid) }
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            when {
                                bmp != null -> Image(
                                    bitmap = bmp,
                                    contentDescription = "第 ${idx + 1} 页",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                                )
                                isResLoading -> Text("正在加载图片…", color = subColor, fontSize = (12f * uiScale).sp)
                                resErr != null -> Text(resErr, color = Color(0xFFDC2626), fontSize = (12f * uiScale).sp)
                            }
                        }
                    }
                } else {
                    // 非 PDF 单文件预览或正文文本
                    val singleFile = current.fileUuid?.takeIf { it.isNotBlank() }
                    if (singleFile != null) {
                        val bmp = imageCache[singleFile]
                        val isResLoading = loadingResources[singleFile] == true
                        val resErr = resourceErrors[singleFile]
                        when {
                            bmp != null -> Image(
                                bitmap = bmp,
                                contentDescription = current.fileName,
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)),
                            )
                            isResLoading -> Text("正在加载预览…", color = subColor, fontSize = (12.5f * uiScale).sp)
                            resErr != null -> Text(resErr, color = subColor, fontSize = (12f * uiScale).sp)
                        }
                    }
                    val textBody = FileQueryLogic.stripSimpleHtml(current.content)
                    if (textBody.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                        ) {
                            Text(textBody, color = titleColor, fontSize = (13.5f * uiScale).sp)
                        }
                    }
                }

                // 上一篇 / 下一篇
                if (!current.prevFileUuid.isNullOrBlank() || !current.nextFileUuid.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        current.prevFileUuid?.takeIf { it.isNotBlank() }?.let { prevId ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardSoftBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                    .clickable { onOpenPage(AppPageId.academicFileQueryDetail(prevId)) }
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = "← ${current.prevFileName?.ifBlank { "上一篇" } ?: "上一篇"}",
                                    color = titleColor,
                                    fontSize = (12f * uiScale).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        current.nextFileUuid?.takeIf { it.isNotBlank() }?.let { nextId ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardSoftBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                    .clickable { onOpenPage(AppPageId.academicFileQueryDetail(nextId)) }
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = "${current.nextFileName?.ifBlank { "下一篇" } ?: "下一篇"} →",
                                    color = titleColor,
                                    fontSize = (12f * uiScale).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
