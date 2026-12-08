package com.hustomorrow.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

internal object ClubLogoSource {
    private val client = OkHttpClient.Builder().callTimeout(6, TimeUnit.SECONDS).build()

    suspend fun load(value: String?): Bitmap? = withContext(Dispatchers.IO) {
        val url = value?.toHttpUrlOrNull() ?: return@withContext null
        try {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val source = response.body?.source() ?: return@use null
                if (source.request(1_048_577L)) return@use null
                val bytes = source.readByteArray()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth !in 1..4096 || bounds.outHeight !in 1..4096) return@use null
                val sample = maxOf(bounds.outWidth, bounds.outHeight) / 128
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = maxOf(sample, 1) })
            }
        } catch (_: IOException) {
            null
        }
    }
}
