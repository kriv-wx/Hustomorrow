package com.hustomorrow.app.data

import com.hustomorrow.app.BuildConfig
import com.google.gson.GsonBuilder
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    fun create(store: SessionStore): ApiService {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(Interceptor { chain ->
                val request = chain.request()
                val token = store.tokens()?.access
                val path = request.url.encodedPath
                if (token == null || path.endsWith("/auth/guest") || path.endsWith("/auth/refresh")) {
                    chain.proceed(request)
                } else {
                    chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())
                }
            })
            .build()

        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL.trimEnd('/') + "/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(GsonBuilder().serializeNulls().create()))
            .build()
            .create(ApiService::class.java)
    }
}
