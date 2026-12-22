package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.FileQueryDetailRequest
import com.nongyu.appplus.net.model.FileQueryItemDto
import com.nongyu.appplus.net.model.FileQueryListRequest
import com.nongyu.appplus.net.model.FileQueryPageResponse
import com.nongyu.appplus.net.model.FileQueryPreviewResponse
import com.nongyu.appplus.net.model.FileQueryResourceDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * 学工「文件查询」（只读）接口（后端 `school/xsgz/file-query/`）。
 *
 * 全部需 Bearer + NY1 签名；后端不缓存在线数据。
 */
interface XsgzFileQueryApi {

    @POST("school/xsgz/file-query/list")
    suspend fun list(@Body body: FileQueryListRequest): Response<FileQueryPageResponse>

    @POST("school/xsgz/file-query/detail")
    suspend fun detail(@Body body: FileQueryDetailRequest): Response<FileQueryItemDto>

    @GET("school/xsgz/file-query/resources")
    suspend fun resources(@Query("groupUuid") groupUuid: String): Response<List<FileQueryResourceDto>>

    @GET("school/xsgz/file-query/preview")
    suspend fun preview(@Query("resourceUuid") resourceUuid: String): Response<FileQueryPreviewResponse>
}
