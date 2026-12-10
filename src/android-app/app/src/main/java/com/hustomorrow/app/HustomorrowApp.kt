package com.hustomorrow.app

import android.app.Application
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hustomorrow.app.data.ApiClient
import com.hustomorrow.app.data.AppRepository
import com.hustomorrow.app.data.SessionStore
import com.hustomorrow.app.reminder.SignupReminders
import com.hustomorrow.app.ui.viewmodel.AccountViewModel
import com.hustomorrow.app.ui.viewmodel.ClubViewModel
import com.hustomorrow.app.ui.viewmodel.CompetitionViewModel
import com.hustomorrow.app.ui.viewmodel.MentorViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class HustomorrowApp : Application() {
    internal val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        SignupReminders.ensureChannel(this)
    }
}

internal class AppContainer(application: Application) {
    private val session = SessionStore(application)
    private val repository = AppRepository(session, ApiClient.create(session))
    private val mutableMessage = MutableStateFlow<String?>(null)
    val message = mutableMessage.asStateFlow()

    fun notify(message: String) { mutableMessage.value = message }
    fun dismissMessage(message: String) { mutableMessage.compareAndSet(message, null) }

    val viewModelFactory = viewModelFactory {
        initializer { AccountViewModel(repository, ::notify) }
        initializer { CompetitionViewModel(repository, ::notify) }
        initializer { MentorViewModel(repository) }
        initializer { ClubViewModel(repository) }
    }
}
