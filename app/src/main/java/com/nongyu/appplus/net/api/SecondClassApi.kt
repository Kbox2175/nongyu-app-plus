package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.SecondClassCacheResponse
import com.nongyu.appplus.net.model.SecondClassDataType
import com.nongyu.appplus.net.model.SecondClassH5EntriesResponse
import com.nongyu.appplus.net.model.SecondClassRecipeDto
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap

/**
 * 二课（第二课堂）缓存与配方（后端 `internal/school/secondclass/`，2026-11-23 接入）。
 *
 * ## 「读三 + 写一」四条路由
 * | 路由 | 用途 |
 * | --- | --- |
 * | `GET /school/secondclass/cache/:dataType` | 读副本；命中直返，未命中回 [SecondClassCacheResponse] 带 `recipe` |
 * | `POST /school/secondclass/cache/:dataType` | 客户端**自愿**回传（尽力而为，不经 schema 强校验） |
 * | `DELETE /school/secondclass/cache/:dataType` | 副本失效（60 秒节流） |
 * | `GET /school/secondclass/recipe/:recipeId` | **仅写类用** —— 写不经 GET，没有 miss 时机 |
 *
 * ## ⚠️ 与 [CacheApi]（jiaowu）的形状差异
 * jiaowu 的 `cache_miss` 把地址/方法/Cookie 平铺在顶层；二课把它们收进 `recipe` 对象。
 * 所以**不能复用** `CacheGetResponse`，见 [SecondClassCacheResponse]。
 *
 * ## 鉴权
 * 四条都需 Bearer（身份来自中间件），故**没有** `@PublicEndpoint`。
 */
interface SecondClassApi {

    /**
     * `GET /school/secondclass/cache/:dataType` —— 读副本。
     *
     * 成功响应是**并集容器**（[SecondClassCacheResponse]）：有 `code` 表示未命中/错误，
     * 无 `code` 表示命中。判别用 [SecondClassCacheResponse.isMiss]。
     *
     * ## 参数必须带上（后端 2026-12-16 `fa2f4bc` 起）
     * 缓存键按「dataType + recipe 声明的参数」分键，参数从 **query** 取：
     * - 只认 recipe 的 `Params` 白名单，**未知参数 400 `invalid_params`**；
     * - `required` 的参数缺省同样 400（如 `actDetail` 的 `actId`）；
     * - 参数值空串视同缺省。
     *
     * @param params 该 dataType 的参数槽位取值（与配方 `Params` 同名）
     * @param fallback 传 `1` 表示「客户端刚直连失败，请给旧数据」，可能返回 `stale=true`
     */
    @GET("school/secondclass/cache/{dataType}")
    suspend fun get(
        @Path("dataType") dataType: String,
        @QueryMap params: Map<String, String> = emptyMap(),
        @Query("fallback") fallback: String? = null,
    ): Response<SecondClassCacheResponse>

    /**
     * `POST /school/secondclass/cache/:dataType` —— 客户端自愿回传数据副本。
     *
     * 与 jiaowu 的「必须回传」不同：二课是**尽力而为**，失败不影响主流程。
     *
     * 参数同样从 query 取并参与缓存键（见 [get] 的说明）。
     *
     * @param body 已序列化好的 JSON 文本
     */
    @POST("school/secondclass/cache/{dataType}")
    suspend fun submit(
        @Path("dataType") dataType: String,
        @QueryMap params: Map<String, String> = emptyMap(),
        @Body body: RequestBody,
    ): Response<SecondClassCacheResponse>

    /**
     * `DELETE /school/secondclass/cache/:dataType` —— 副本失效（过频回 429）。
     *
     * 参数从 query 取：不同参数（不同 actId / page）的失效互不干扰。
     */
    @DELETE("school/secondclass/cache/{dataType}")
    suspend fun invalidate(
        @Path("dataType") dataType: String,
        @QueryMap params: Map<String, String> = emptyMap(),
    ): Response<SecondClassCacheResponse>

    /**
     * `GET /school/secondclass/recipe/:recipeId` —— 取写类配方。
     *
     * 写操作不经 GET 取数，所以没有 `cache_miss` 时机，需要单独取配方。
     */
    @GET("school/secondclass/recipe/{recipeId}")
    suspend fun recipe(@Path("recipeId") recipeId: String): Response<SecondClassRecipeDto>

    /**
     * `GET /school/secondclass/h5-entries` —— 取 i川农 H5 业务入口（自建学分申请 / 学时申诉）。
     */
    @GET("school/secondclass/h5-entries")
    suspend fun h5Entries(): Response<SecondClassH5EntriesResponse>
}

// ---------- 受控枚举重载（让调用方拿不到裸 String 入口） ----------

/**
 * [SecondClassApi.get] 的受控枚举重载。
 *
 * [params] 必填：后端按参数分键，不传会命中错误的键或被 400 拒绝。
 */
suspend fun SecondClassApi.get(
    type: SecondClassDataType,
    params: Map<String, String> = emptyMap(),
    fallback: Boolean = false,
): Response<SecondClassCacheResponse> =
    get(type.wireValue, params, if (fallback) "1" else null)

/** [SecondClassApi.submit] 的受控枚举重载。 */
suspend fun SecondClassApi.submit(
    type: SecondClassDataType,
    params: Map<String, String> = emptyMap(),
    body: RequestBody,
): Response<SecondClassCacheResponse> = submit(type.wireValue, params, body)

/** [SecondClassApi.invalidate] 的受控枚举重载。 */
suspend fun SecondClassApi.invalidate(
    type: SecondClassDataType,
    params: Map<String, String> = emptyMap(),
): Response<SecondClassCacheResponse> = invalidate(type.wireValue, params)
