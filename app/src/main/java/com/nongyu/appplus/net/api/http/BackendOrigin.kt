package com.nongyu.appplus.net.api.http

import okhttp3.HttpUrl

/**
 * 后端同源判定（2026-12-21）。
 *
 * ## 为什么需要
 * 共享 OkHttp 客户端会给业务请求挂 `Authorization: Bearer` 与 NY1 签名头。
 * 一旦某个请求的目标变成**外部地址**（外部图片、CDN 头像、第三方链接……），
 * 这些拦截器会照旧把用户令牌与签名发出去 —— 等于把凭据泄露给第三方。
 *
 * 约定：**只有发往后端同源（scheme + host + port 一致）的请求**才允许挂鉴权与签名；
 * 其余一律原样透传（不挂头、不短路、不抛缺票异常）。外部图片照常按 URL 直连。
 *
 * `backendOrigin == null` 表示调用方没有提供后端源（单测/MockWebServer、未配置场景）——
 * 此时保持旧行为（不做同源限制），避免把随机端口的测例全部打掉。
 */
internal object BackendOrigin {
    fun isSameOrigin(url: HttpUrl, backendOrigin: HttpUrl?): Boolean {
        if (backendOrigin == null) return true
        return url.scheme == backendOrigin.scheme &&
            url.host == backendOrigin.host &&
            url.port == backendOrigin.port
    }
}
