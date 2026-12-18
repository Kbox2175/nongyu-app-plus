package com.nongyu.appplus.net.core

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException

/**
 * 统一结果分类：把一次 Retrofit「单次尝试」的结果拆成 [Outcome]，并做**catch 顺序**分类。
 *
 * ## 职责（2026-12-18 收口后）
 * - **执行层**（429 退避/遮板、普通重试）已搬到 `BackendResponseInterceptor`，挂在共享
 *   OkHttpClient 上，所有后端 Retrofit / OkHttp 请求都会经过——**不要再在这里做重试**。
 * - **结果模型**（[Outcome]、[ApiFailure]）仍由登录域等调用方消费（错误文案决策依赖
 *   `ApiFailure` 的六类区分），因此保留本类，但只做单次 attempt 的分类。
 *
 * ## 为什么分类落在这里，而不是 `Converter.Factory`
 * `kotlinx.serialization` 抛的 `SerializationException` **继承 `IllegalArgumentException`、
 * 不继承 `IOException`**。Retrofit 的 `Converter.Factory` 不会把反序列化失败变成
 * `isSuccessful = false`；解析发生在拿到 2xx 之后，异常**从 `suspend` 调用点抛出**。
 * 工厂只负责「用我们定好的 `Json` 建出来」，**不要再在工厂里 catch**。
 */
object ApiCall {

    /** 成功与失败的统一表示。 */
    sealed class Outcome<out T> {
        data class Success<T>(val value: T) : Outcome<T>()
        data class Failure(val failure: ApiFailure) : Outcome<Nothing>()
    }

    /**
     * 把非 2xx 的响应体解析成业务码与信息。
     *
     * 由 `net/model` 层提供实现（需要读取原始 body 文本再交给 `Json`），
     * 本接口存在的意义是让 `ApiCall` 保持零 serialization 依赖、纯逻辑可测。
     *
     * **实现方必须容错**：body 不是 JSON（例如 404 返回 `text/plain`）时返回 `null`，
     * 不得抛异常 —— 那会让一个本该是 `Http` 的失败被误判成 `Parse`。
     */
    fun interface ErrorEnvelopeParser {
        fun parse(errorBody: ResponseBody?): ParsedEnvelope?
    }

    /** 错误信封解出的内容。两者都可空（identity/中间件部分错误只有 code）。 */
    data class ParsedEnvelope(val code: String?, val message: String?)

    /**
     * 执行一次请求并做结果分类（**单次尝试**，不重试；重试在 OkHttp 拦截器层完成）。
     *
     * @param method HTTP 方法（仅用于分类上下文；重试判定见 `RetryPolicy` 与拦截器）
     * @param url 仅用于日志与错误信息（内部会剥掉 query）
     * @param errorEnvelopeParser 把 errorBody 解成 `(code, message)`；不传则两者恒为 `null`
     * @param block 真正的网络调用
     */
    suspend fun <T> execute(
        method: String,
        url: String,
        errorEnvelopeParser: ErrorEnvelopeParser = ErrorEnvelopeParser { null },
        block: suspend () -> Response<T>,
    ): Outcome<T> {
        val safeUrl = UrlBuilder.stripQuery(url)
        return attemptOnce(method, safeUrl, errorEnvelopeParser, block)
    }

    /**
     * 单次尝试。**catch 顺序不许调换。**
     */
    private suspend fun <T> attemptOnce(
        method: String,
        safeUrl: String,
        errorEnvelopeParser: ErrorEnvelopeParser,
        block: suspend () -> Response<T>,
    ): Outcome<T> = try {
        val response = block()
        if (response.isSuccessful) {
            val body = response.body()
            if (body == null) {
                // 2xx 但没有 body：这不是「成功」，也不是解析失败 —— 归 Parse，
                // 语义是「拿到了响应但没法变成模型」。不静默返回 null 给上层。
                Outcome.Failure(
                    ApiFailure.Parse(
                        IllegalStateException("2xx 响应缺少 body：$safeUrl"),
                        bodyPreview = null,
                    ),
                )
            } else {
                Outcome.Success(body)
            }
        } else {
            val envelope = errorEnvelopeParser.parse(response.errorBody())
            Outcome.Failure(
                ApiFailure.Http(
                    status = response.code(),
                    code = envelope?.code,
                    message = envelope?.message,
                    url = safeUrl,
                ),
            )
        }
    } catch (e: CancellationException) {
        // ① 绝不吞。吞了会破坏 withContext / ensureActive 语义。
        throw e
    } catch (e: SerializationException) {
        // ② 必须在 IOException 之前显式列出（它不继承 IOException，顺序反了也不会误捕，
        //    但置于此处能让「Parse 为什么独立」在代码里可读）。
        Outcome.Failure(ApiFailure.Parse(e, bodyPreview = null))
    } catch (e: SocketTimeoutException) {
        // ③ 读超时。注意它是 InterruptedIOException 的子类，所以必须写在 ④ 之前。
        Outcome.Failure(ApiFailure.Timeout(e))
    } catch (e: InterruptedIOException) {
        // ④ callTimeout 到期抛的就是 InterruptedIOException("timeout")
        Outcome.Failure(ApiFailure.Timeout(e))
    } catch (e: IOException) {
        // ⑤ 其余 IO。OkHttp 取消时抛 IOException("Canceled")，要单独认出来，
        //    否则会被当成 Network 并触发重试（见 RetryPolicy / §5.4）。
        if (e.message == "Canceled") {
            Outcome.Failure(ApiFailure.Cancelled)
        } else {
            Outcome.Failure(ApiFailure.Network(e))
        }
    } catch (e: Throwable) {
        // ⑥ 兜底，不崩。
        Outcome.Failure(ApiFailure.Parse(e, bodyPreview = null))
    }
}
