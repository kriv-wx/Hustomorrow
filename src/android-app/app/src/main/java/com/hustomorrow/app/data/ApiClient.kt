package com.hustomorrow.app.data

import android.content.Context
import com.hustomorrow.app.BuildConfig
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/** 进程内共享的会话令牌（由 SessionStore/Authenticator 维护）。 */
object AuthHolder {
    @Volatile
    var accessToken: String? = null

    @Volatile
    var refreshToken: String? = null

    @Volatile
    var deviceId: String? = null
}

object ApiClient {
    lateinit var api: ApiService
        private set

    fun init(context: Context) {
        val baseUrl = BuildConfig.API_BASE_URL

        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }

        val authInterceptor = Interceptor { chain ->
            val token = AuthHolder.accessToken
            val request = if (token.isNullOrBlank()) {
                chain.request()
            } else {
                chain.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            }
            chain.proceed(request)
        }

        // 独立的无鉴权 client 专用于 refresh，避免 Authenticator 递归
        val refreshOkHttp = OkHttpClient.Builder().build()
        val refreshRetrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(refreshOkHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        val refreshApi = refreshRetrofit.create(ApiService::class.java)

        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .authenticator(object : Authenticator {
                override fun authenticate(route: Route?, response: okhttp3.Response): okhttp3.Request? {
                    val rt = AuthHolder.refreshToken ?: return null
                    synchronized(this) {
                        val resp = try {
                            refreshApi.refreshSync(RefreshRequest(rt)).execute()
                        } catch (e: Exception) {
                            return null
                        }
                        val body = resp.body()
                        if (!resp.isSuccessful || body == null || body.access_token.isBlank()) {
                            AuthHolder.accessToken = null
                            AuthHolder.refreshToken = null
                            return null
                        }
                        AuthHolder.accessToken = body.access_token
                        AuthHolder.refreshToken = body.refresh_token
                        return response.request.newBuilder()
                            .header("Authorization", "Bearer ${body.access_token}")
                            .build()
                    }
                }
            })
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        api = retrofit.create(ApiService::class.java)
    }
}
