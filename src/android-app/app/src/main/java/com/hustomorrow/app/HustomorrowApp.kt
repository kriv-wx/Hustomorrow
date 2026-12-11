package com.hustomorrow.app

import android.app.Application
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hustomorrow.app.data.ApiClient
import com.hustomorrow.app.data.AppRepository
import com.hustomorrow.app.data.SessionStore
import com.hustomorrow.app.reminder.SignupReminders
import com.hustomorrow.app.ui.viewmodel.AccountViewModel
import com.hustomorrow.app.ui.viewmodel.AnnouncementViewModel
import com.hustomorrow.app.ui.viewmodel.ClubViewModel
import com.hustomorrow.app.ui.viewmodel.CompetitionViewModel
import com.hustomorrow.app.ui.viewmodel.EmailAuthViewModel
import com.hustomorrow.app.ui.viewmodel.MentorViewModel
import com.hustomorrow.app.ui.viewmodel.TeamBoardViewModel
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
    private val mutableDarkMode = MutableStateFlow(session.isDarkMode())
    private val mutableNameCardStyle = MutableStateFlow(session.nameCardStyle())
    private val mutableReadNotificationKeys = MutableStateFlow(session.readNotificationKeys())
    private val mutableDeliveredNotificationKeys =
        MutableStateFlow(session.deliveredNotificationKeys())
    private val mutableReadAnnouncementIds = MutableStateFlow(session.readAnnouncementIds())
    val message = mutableMessage.asStateFlow()
    val darkMode = mutableDarkMode.asStateFlow()
    val nameCardStyle = mutableNameCardStyle.asStateFlow()
    val readNotificationKeys = mutableReadNotificationKeys.asStateFlow()
    val deliveredNotificationKeys = mutableDeliveredNotificationKeys.asStateFlow()
    val readAnnouncementIds = mutableReadAnnouncementIds.asStateFlow()

    fun notify(message: String) { mutableMessage.value = message }
    fun dismissMessage(message: String) { mutableMessage.compareAndSet(message, null) }
    fun setDarkMode(enabled: Boolean) {
        session.setDarkMode(enabled)
        mutableDarkMode.value = enabled
    }
    fun setNameCardStyle(value: String) {
        session.setNameCardStyle(value)
        mutableNameCardStyle.value = value
    }
    fun hasSeenTutorial() = session.hasSeenTutorial()
    fun finishTutorial() = session.finishTutorial()
    fun markNotificationsRead(keys: Set<String>) {
        if (keys.isEmpty()) return
        session.markNotificationsRead(keys)
        mutableReadNotificationKeys.value = session.readNotificationKeys()
    }
    fun markNotificationDelivered(key: String) {
        session.markNotificationDelivered(key)
        mutableDeliveredNotificationKeys.value = session.deliveredNotificationKeys()
    }
    fun markAnnouncementsRead(ids: Set<String>) {
        session.markAnnouncementsRead(ids)
        mutableReadAnnouncementIds.value = session.readAnnouncementIds()
    }

    val viewModelFactory = viewModelFactory {
        initializer { AccountViewModel(repository, ::notify) }
        initializer { EmailAuthViewModel(repository) }
        initializer { CompetitionViewModel(repository, ::notify) }
        initializer { MentorViewModel(repository) }
        initializer { ClubViewModel(repository) }
        initializer { TeamBoardViewModel(repository, ::notify) }
        initializer { AnnouncementViewModel(repository) }
    }
}
