package com.nongyu.appplus.guide.data

import com.nongyu.appplus.guide.model.GuideConfigDto
import com.nongyu.appplus.net.model.StatusOkDto
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

@Serializable
data class MarkGuideSeenBody(
    val version: Int,
    val skipped: Boolean = false,
)

/**
 * 指导覆盖层接口（后端可按 `guideKey` 下发完全解耦的多步指导配置）。
 */
interface GuideApi {

    @GET("guides/{key}")
    suspend fun getGuide(@Path("key") key: String): Response<GuideConfigDto>

    @POST("guides/{key}/seen")
    suspend fun markSeen(
        @Path("key") key: String,
        @Body body: MarkGuideSeenBody,
    ): Response<StatusOkDto>
}
