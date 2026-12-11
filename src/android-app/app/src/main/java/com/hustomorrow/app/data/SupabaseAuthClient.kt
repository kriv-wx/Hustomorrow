package com.hustomorrow.app.data

import com.google.gson.Gson
import com.hustomorrow.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

object SupabaseAuthClient {
    private val json = "application/json".toMediaType()
    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trimEnd('/')

    val configured: Boolean
        get() = baseUrl.isNotBlank() && BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    suspend fun sendCode(email: String) = withContext(Dispatchers.IO) {
        requireConfigured()
        val body = gson.toJson(
            mapOf(
                "email" to email.trim().lowercase(),
                "create_user" to true,
            )
        )
        execute(
            Request.Builder()
                .url("$baseUrl/auth/v1/otp")
                .header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
                .post(body.toRequestBody(json))
                .build(),
        )
    }

    suspend fun verifyCode(email: String, code: String): SupabaseSession =
        withContext(Dispatchers.IO) {
            requireConfigured()
            val body = gson.toJson(
                mapOf(
                    "email" to email.trim().lowercase(),
                    "token" to code.trim(),
                    "type" to "email",
                )
            )
            val payload = execute(
                Request.Builder()
                    .url("$baseUrl/auth/v1/verify")
                    .header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                    .header("Content-Type", "application/json")
                    .post(body.toRequestBody(json))
                    .build(),
            )
            val session = runCatching {
                gson.fromJson(payload, SupabaseSession::class.java)
            }.getOrNull()
            if (session == null || session.access_token.isBlank() || session.user.id.isBlank()) {
                throw ApiFailure(502, "邮箱服务返回了无效的登录结果")
            }
            session
        }

    private fun execute(request: Request): String {
        client.newCall(request).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            if (response.isSuccessful) return payload
            val message = runCatching {
                val element = gson.fromJson(payload, Map::class.java)
                listOf("msg", "message", "error_description")
                    .firstNotNullOfOrNull { key -> element[key]?.toString()?.takeIf { it.isNotBlank() } }
            }.getOrNull()
            throw ApiFailure(
                response.code,
                message ?: "邮箱验证码请求失败（${response.code}）",
            )
        }
    }

    private fun requireConfigured() {
        if (!configured) {
            throw ApiFailure(503, "App 尚未配置 Supabase 邮箱登录")
        }
    }
}
