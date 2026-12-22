package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.LeaveActionResponse
import com.nongyu.appplus.net.model.LeaveAttachmentResponse
import com.nongyu.appplus.net.model.LeaveConfigDto
import com.nongyu.appplus.net.model.LeaveDetailPayload
import com.nongyu.appplus.net.model.LeaveDetailRequest
import com.nongyu.appplus.net.model.LeaveListRequest
import com.nongyu.appplus.net.model.LeavePageResponse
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
 * 学工「请假申请」接口（后端 `school/xsgz/leave/`）。
 *
 * 全部需 Bearer + NY1 签名；后端不缓存在线数据。
 */
interface XsgzLeaveApi {

    @GET("school/xsgz/leave/config")
    suspend fun config(): Response<LeaveConfigDto>

    @POST("school/xsgz/leave/list")
    suspend fun list(@Body body: LeaveListRequest): Response<LeavePageResponse>

    @POST("school/xsgz/leave/detail")
    suspend fun detail(@Body body: LeaveDetailRequest): Response<LeaveDetailPayload>

    @PUT("school/xsgz/leave/apply")
    suspend fun apply(
        @Query("handleType") handleType: String = "XS01",
        @Body body: JsonObject,
    ): Response<LeaveActionResponse>

    @PUT("school/xsgz/leave/modify")
    suspend fun modify(@Body body: JsonObject): Response<LeaveActionResponse>

    @PUT("school/xsgz/leave/cancel")
    suspend fun cancel(@Body body: JsonObject): Response<LeaveActionResponse>

    @PUT("school/xsgz/leave/report-back")
    suspend fun reportBack(@Body body: JsonObject): Response<LeaveActionResponse>

    @Multipart
    @POST("school/xsgz/leave/attachment")
    suspend fun uploadAttachment(
        @Part file: MultipartBody.Part,
        @Part("groupId") groupId: RequestBody? = null,
    ): Response<LeaveAttachmentResponse>
}
