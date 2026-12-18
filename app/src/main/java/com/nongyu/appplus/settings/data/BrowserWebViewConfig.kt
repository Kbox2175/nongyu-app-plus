package com.nongyu.appplus.settings.data

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.nongyu.appplus.settings.model.BrowserUaMode
import com.nongyu.appplus.settings.model.SettingsSnapshot

/**
 * 内置 WebView 统一应用浏览器设置：UA 标识与退出清理。
 *
 * 目前接入：原版课表 WebView、校内网站 WebView、WebVPN 登录 WebView（仅 UA）。
 * 「始终使用 WebVPN」仍只作用于原版课表入口，未改写校内网站 URL。
 */
object BrowserWebViewConfig {

    const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    fun applyUserAgent(webView: WebView, snapshot: SettingsSnapshot) {
        if (snapshot.browserUaMode == BrowserUaMode.DESKTOP) {
            webView.settings.userAgentString = DESKTOP_UA
        }
    }

    /** 清理内置浏览器缓存与全部 Cookie（对应设置「关闭浏览器时清理所有缓存和 Cookie」）。 */
    fun clearWebData() {
        runCatching {
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }
}
