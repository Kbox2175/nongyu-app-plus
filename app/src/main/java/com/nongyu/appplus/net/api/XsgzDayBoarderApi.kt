package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.DayBoarderActionResponse
import com.nongyu.appplus.net.model.DayBoarderAttachmentResponse
import com.nongyu.appplus.net.model.DayBoarderBatchDto
import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Query

/**
 * 学工「校外住宿（走读）」接口（后端 `school/xsgz/day-boarder/`）。
 *
 * 全部需 Bearer + NY1 签名；后端不缓存在线数据。
 */
interface XsgzDayBoarderApi {

    @GET("school/xsgz/day-boarder/batch")
    suspend fun batch(): Response<DayBoarderBatchDto>

    @GET("school/xsgz/day-boarder/my-applications")
    suspend fun myApplications(): Response<List<JsonObject>>

    @GET("school/xsgz/day-boarder/application")
    suspend fun application(@Query("uuid") uuid: String): Response<JsonObject>

    @POST("school/xsgz/day-boarder/apply")
    suspend fun apply(@Body body: JsonObject): Response<DayBoarderActionResponse>

    @PUT("school/xsgz/day-boarder/apply")
    suspend fun modifyApply(@Body body: JsonObject): Response<DayBoarderActionResponse>

    @POST("school/xsgz/day-boarder/next")
    suspend fun next(@Body body: JsonObject): Response<DayBoarderActionResponse>

    @GET("school/xsgz/day-boarder/safety-letter")
    suspend fun safetyLetter(): Response<JsonObject>

    @POST("school/xsgz/day-boarder/safety-letter")
    suspend fun createSafetyLetter(@Body body: JsonObject): Response<DayBoarderActionResponse>

    @PUT("school/xsgz/day-boarder/safety-letter")
    suspend fun updateSafetyLetter(@Body body: JsonObject): Response<DayBoarderActionResponse>

    @Multipart
    @POST("school/xsgz/day-boarder/attachment")
    suspend fun uploadAttachment(
        @Part file: MultipartBody.Part,
        @Part("groupId") groupId: RequestBody? = null,
    ): Response<DayBoarderAttachmentResponse>
}
