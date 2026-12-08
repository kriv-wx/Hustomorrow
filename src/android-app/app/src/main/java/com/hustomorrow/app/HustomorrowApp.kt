package com.hustomorrow.app

import android.app.Application
import com.hustomorrow.app.data.ApiClient

class HustomorrowApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ApiClient.init(this)
    }
}
