package com.hustomorrow.app.data

import android.content.Context
import java.util.UUID

/** 设备级会话存储：设备 UUID + access/refresh 令牌 + 引导完成标记。 */
class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("hustomorrow_session", Context.MODE_PRIVATE)

    fun deviceId(): String {
        prefs.getString("device_id", null)?.let { return it }
        val id = UUID.randomUUID().toString()
        setDeviceId(id)
        return id
    }

    fun setDeviceId(id: String) {
        prefs.edit().putString("device_id", id).apply()
        AuthHolder.deviceId = id
    }

    fun accessToken(): String? = prefs.getString("access_token", null)

    fun refreshToken(): String? = prefs.getString("refresh_token", null)

    fun saveTokens(access: String?, refresh: String?) {
        prefs.edit().putString("access_token", access).putString("refresh_token", refresh).apply()
        AuthHolder.accessToken = access
        AuthHolder.refreshToken = refresh
    }

    fun isOnboarded(): Boolean = prefs.getBoolean("onboarded", false)

    fun setOnboarded(value: Boolean) {
        prefs.edit().putBoolean("onboarded", value).apply()
    }

    fun college(): String? = prefs.getString("college", null)

    fun setCollege(value: String?) {
        prefs.edit().putString("college", value).apply()
    }
}
