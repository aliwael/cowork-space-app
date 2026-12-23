package com.gazahub.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

const val DEFAULT_BASE_URL = "https://amrohub.space"
const val API_PREFIX = "/api/v1"

/** Trims, adds `https://` when no scheme is given and strips a trailing `/api/v1`. */
fun normalizeBaseUrl(url: String, default: String = DEFAULT_BASE_URL): String {
    var v = url.trim()
    if (v.isEmpty()) return default
    if (!v.startsWith("http://") && !v.startsWith("https://")) v = "https://$v"
    return v.trimEnd('/').removeSuffix(API_PREFIX)
}

class ApiException(
    message: String,
    val statusCode: Int? = null,
    val fieldErrors: Map<String, List<String>> = emptyMap(),
) : Exception(message) {
    val isUnauthorized get() = statusCode == 401
    override val message: String get() = super.message!!

    companion object {
        /** Reads a Laravel error payload; the first field error wins over `message`. */
        fun fromResponse(code: Int, body: JsonObject?): ApiException {
            if (body == null) return ApiException("خطأ في الخادم ($code)", code)
            val errors = body.obj("errors").mapValues { (_, v) ->
                if (v is JsonArray) v.map { it.text().orEmpty() } else listOf(v.text().orEmpty())
            }
            val message = errors.values.firstOrNull()?.firstOrNull()
                ?: body.raw("message")
                ?: "حدث خطأ غير متوقع"
            return ApiException(message, code, errors)
        }

        fun from(e: Throwable): ApiException = when (e) {
            is ApiException -> e
            is InterruptedIOException ->
                ApiException("انتهت مهلة الاتصال بالخادم، تأكد من عنوان الهب ومن اتصال الإنترنت")
            is ConnectException, is UnknownHostException ->
                ApiException("تعذّر الاتصال بالخادم، تحقق من الإنترنت أو عنوان الخادم")
            is IOException -> ApiException("خطأ في الخادم")
            else -> ApiException("حدث خطأ غير متوقع")
        }
    }
}

/** Where the client reads the server address and bearer token from. */
interface Credentials {
    fun baseUrl(): String
    fun token(): String?
}

open class ApiClient(
    private val credentials: Credentials,
    private val http: OkHttpClient = defaultHttp(),
) {
    /** A request other than login was rejected with 401; receives the token it carried. */
    var onUnauthorized: (rejected: String?) -> Unit = {}

    /** A write succeeded: screens showing server data are now stale. */
    var onChanged: () -> Unit = {}

    open suspend fun get(path: String, query: Map<String, Any?> = emptyMap()): JsonObject =
        call("GET", path, query, null)

    open suspend fun post(path: String, body: JsonObject? = null): JsonObject =
        call("POST", path, emptyMap(), body)

    open suspend fun put(path: String, body: JsonObject? = null): JsonObject =
        call("PUT", path, emptyMap(), body)

    open suspend fun delete(path: String, body: JsonObject? = null): JsonObject =
        call("DELETE", path, emptyMap(), body)

    private suspend fun call(
        method: String,
        path: String,
        query: Map<String, Any?>,
        body: JsonObject?,
    ): JsonObject = withContext(Dispatchers.IO) {
        val base = "${credentials.baseUrl()}$API_PREFIX$path".toHttpUrlOrNull()
            ?: throw ApiException("عنوان الخادم غير صحيح")
        // "https://trusted.example@evil.example" really goes to evil.example.
        if (base.username.isNotEmpty() || base.password.isNotEmpty()) {
            throw ApiException("عنوان الخادم غير صحيح")
        }
        val url = base.newBuilder().apply {
            query.forEach { (k, v) ->
                if (v != null && "$v".isNotEmpty()) addQueryParameter(k, "$v")
            }
        }.build()
        val payload: RequestBody? = when {
            body != null -> body.toString().toRequestBody(JSON_TYPE)
            method == "POST" || method == "PUT" -> ByteArray(0).toRequestBody(null)
            else -> null
        }
        val token = credentials.token()
        val request = Request.Builder().url(url).method(method, payload)
            .header("Accept", "application/json")
            .apply { token?.let { header("Authorization", "Bearer $it") } }
            .build()

        val (code, data) = try {
            http.newCall(request).execute().use { r -> r.code to parse(r.body?.string()) }
        } catch (e: IOException) {
            throw ApiException.from(e)
        }

        if (code !in 200..299) {
            if (code == 401 && path != "/auth/login") onUnauthorized(token)
            throw ApiException.fromResponse(code, data)
        }
        if (method != "GET" && !path.startsWith("/auth/") && !path.startsWith("/notifications")) {
            onChanged()
        }
        data ?: EmptyJson
    }

    private fun parse(text: String?): JsonObject? =
        if (text.isNullOrBlank()) null
        else runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()

    companion object {
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultHttp(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            // Never carry a request from https down to http, and never replay a write.
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            // A redirect to another host would resend request bodies (the password) there.
            .addNetworkInterceptor { chain ->
                if (chain.request().url.host != chain.call().request().url.host) {
                    throw IOException("Redirect to another host refused")
                }
                chain.proceed(chain.request())
            }
            .build()
    }
}
