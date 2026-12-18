package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 所有非 2xx 的错误信封（全网络层唯一错误 DTO）。
 *
 * 两种形状并存（`#46`）：
 * - `{"code":"...","message":"..."}`（school 域、部分 handler）
 * - `{"code":"..."}`（identity 域、中间件，**连 message 都没有**）
 *
 * 所以两个字段都必须可空。`NetJson.parseErrorEnvelope` / `backendErrorMessage`
 * 与 `BackendResponseInterceptor` 的 429 code 判定都依赖这个形状。
 */
@Serializable
data class ApiErrorDto(
    val code: String? = null,
    val message: String? = null,
)
