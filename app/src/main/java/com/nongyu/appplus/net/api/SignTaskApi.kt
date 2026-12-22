package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.SignAttachmentResponse
import com.nongyu.appplus.net.model.SignInRequest
import com.nongyu.appplus.net.model.SignInResponse
import com.nongyu.appplus.net.model.SignTaskDetailResponse
import com.nongyu.appplus.net.model.SignTaskListResponse
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

/**
 * 学工「回校签到」接口（后端 `internal/school/xsgz/signin_handler.go`）。
 *
 * 全部需 Bearer + NY1 签名；后端不缓存在线数据，每次直查学工。
 */
interface SignTaskApi {

    @GET("school/xsgz/sign-task/my-tasks")
    suspend fun myTasks(): Response<SignTaskListResponse>

    @GET("school/xsgz/sign-task/detail")
    suspend fun detail(@Query("uuid") uuid: String): Response<SignTaskDetailResponse>

    @Multipart
    @POST("school/xsgz/sign-task/attachment")
    suspend fun uploadAttachment(
        @Part file: MultipartBody.Part,
        @Part("groupId") groupId: RequestBody? = null,
    ): Response<SignAttachmentResponse>

    @POST("school/xsgz/sign-task/sign-in")
    suspend fun signIn(@Body body: SignInRequest): Response<SignInResponse>
}
