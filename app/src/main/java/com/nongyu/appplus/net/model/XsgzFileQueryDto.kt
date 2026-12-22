package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 学工「文件查询」（只读，后端 `/school/xsgz/file-query/`）契约 DTO。
 *
 * 严格对齐 `docs/后端已就绪-学工请假走读文件查询对接.md` §一。
 */
@Serializable
data class FileQueryListRequest(
    val currentPage: Int = 1,
    val pageSize: Int = 10,
    val key: String = "",
)

@Serializable
data class FileQueryDetailRequest(
    val uuid: String,
    val key: String = "",
)

@Serializable
data class FileQueryPageResponse(
    val currentPage: Int = 1,
    val pageSize: Int = 10,
    val totalCount: Int = 0,
    val pages: Int = 1,
    val data: List<FileQueryItemDto> = emptyList(),
)

@Serializable
data class FileQueryItemDto(
    val uuid: String = "",
    val fileName: String = "",
    val fileType: String? = null,
    val fileTypeName: String? = null,
    val releaseTime: String? = null,
    val unitName: String? = null,
    val readCount: Int = 0,
    val state: String? = null,
    val stateName: String? = null,
    val pdfFileUuid: String? = null,
    val pdfImageFileUuid: String? = null,
    val fileUuid: String? = null,
    val content: String? = null,
    val prevFileUuid: String? = null,
    val prevFileName: String? = null,
    val nextFileUuid: String? = null,
    val nextFileName: String? = null,
)

@Serializable
data class FileQueryResourceDto(
    val uuid: String = "",
    val title: String? = null,
    val sort: Int = 0,
    val size: Long = 0L,
    val fileExtension: String? = null,
    val isSupportPreview: Boolean = true,
    val resourceAddress: String? = null,
)

@Serializable
data class FileQueryPreviewResponse(
    val dataUrl: String = "",
)
