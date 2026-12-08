package com.hustomorrow.app.data

import android.content.Context
import androidx.core.content.edit
import java.util.UUID

data class SessionTokens(val access: String, val refresh: String)

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("hustomorrow_session", Context.MODE_PRIVATE)

    fun deviceId(): String = prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also {
        prefs.edit { putString("device_id", it) }
    }

    fun tokens(): SessionTokens? {
        val values = prefs.all
        val access = values["access_token"] as? String ?: return null
        val refresh = values["refresh_token"] as? String ?: return null
        return SessionTokens(access, refresh)
    }

    fun saveSession(response: TokenResponse) {
        prefs.edit {
            putString("access_token", response.access_token)
            putString("refresh_token", response.refresh_token)
            response.device_id?.let { putString("device_id", it) }
            if (response.is_new_user) putBoolean("onboarded", false)
        }
    }

    fun clearSession() {
        prefs.edit {
            remove("access_token")
            remove("refresh_token")
        }
    }

    fun isOnboarded() = prefs.getBoolean("onboarded", false)

    fun finishOnboarding() {
        prefs.edit { putBoolean("onboarded", true) }
    }
}
