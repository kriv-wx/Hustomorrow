package com.hustomorrow.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hustomorrow.app.data.AppRepository
import com.hustomorrow.app.data.Club
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.data.Mentor
import com.hustomorrow.app.data.Options
import com.hustomorrow.app.data.SessionStore
import com.hustomorrow.app.data.User
import kotlinx.coroutines.launch

sealed interface BootState {
    data object Loading : BootState
    data object Welcome : BootState
    data object Onboarding : BootState
    data object Main : BootState
    data object Error : BootState
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SessionStore(application)
    private val repo = AppRepository(store)

    var boot by mutableStateOf<BootState>(BootState.Loading)
        private set
    var options by mutableStateOf<Options?>(null)
        private set
    var currentUser by mutableStateOf<User?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set

    var subscribedCompetitions by mutableStateOf<List<Competition>>(emptyList())
        private set
    var allCompetitions by mutableStateOf<List<Competition>>(emptyList())
        private set
    var mentors by mutableStateOf<List<Mentor>>(emptyList())
        private set
    var clubs by mutableStateOf<List<Club>>(emptyList())
        private set

    var selectedCollege by mutableStateOf<String?>(null)
        private set
    var selectedIds by mutableStateOf<Set<Long>>(emptySet())
        private set

    /** 有本地会话则恢复；首次使用停留在欢迎页，不自动创建账号。 */
    fun bootstrap() {
        viewModelScope.launch {
            error = null
            if (store.accessToken().isNullOrBlank()) {
                boot = BootState.Welcome
                return@launch
            }
            loading = true
            if (!repo.ensureSession()) {
                loading = false
                boot = BootState.Error
                return@launch
            }
            options = repo.loadOptions()
            currentUser = repo.loadMe()
            selectedCollege = currentUser?.college ?: store.college()
            loading = false
            boot = if (store.isOnboarded()) BootState.Main else BootState.Onboarding
        }
    }

    /** 欢迎页按钮：设备 UUID 游客登入，然后进入首次设置。 */
    fun startGuest() {
        viewModelScope.launch {
            loading = true
            error = null
            if (!repo.ensureSession()) {
                loading = false
                boot = BootState.Error
                return@launch
            }
            options = repo.loadOptions()
            currentUser = repo.loadMe()
            selectedCollege = currentUser?.college ?: store.college()
            loading = false
            boot = if (store.isOnboarded()) BootState.Main else BootState.Onboarding
        }
    }

    fun loadOptions() {
        viewModelScope.launch {
            options = repo.loadOptions()
        }
    }

    fun selectCollege(college: String) {
        selectedCollege = college
    }

    fun toggleCompetition(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    /** 引导页提交：设学院 + 保存订阅 → 进入主界面。 */
    fun submitOnboarding() {
        viewModelScope.launch {
            loading = true
            error = null
            val college = selectedCollege ?: store.college()
            if (college != null) {
                val updated = repo.updateMe(college)
                if (updated != null) {
                    currentUser = updated
                    store.setCollege(college)
                }
            }
            repo.saveSubscriptions(selectedIds.toList())
            store.setOnboarded(true)
            loading = false
            boot = BootState.Main
        }
    }

    fun loadSubscribed() {
        viewModelScope.launch {
            loading = true
            error = null
            subscribedCompetitions = repo.loadCompetitions(subscribed = true)
            loading = false
        }
    }

    fun loadAll(
        query: String? = null,
        eventType: String? = null,
    ) {
        viewModelScope.launch {
            loading = true
            error = null
            allCompetitions = repo.loadCompetitions(query = query, eventType = eventType)
            loading = false
        }
    }

    fun loadRecommended() {
        viewModelScope.launch {
            val rec = repo.loadRecommended()
            if (rec.isNotEmpty()) allCompetitions = rec
        }
    }

    fun loadMentors(
        query: String? = null,
        college: String? = null,
    ) {
        viewModelScope.launch {
            loading = true
            error = null
            mentors = repo.loadMentors(query = query, college = college)
            loading = false
        }
    }

    fun loadClubs() {
        viewModelScope.launch {
            loading = true
            clubs = repo.loadClubs()
            loading = false
        }
    }

    fun submitFeedback(id: Long, reason: String, detail: String?, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            error = null
            val ok = repo.submitFeedback(id, reason, detail)
            onDone(ok != null)
        }
    }

    suspend fun getCompetition(id: Long): Competition? = repo.loadCompetition(id)

    /** 回到欢迎页；设备 UUID 仍保留，所以再次进入还是同一个游客账号。 */
    fun resetSession() {
        store.saveTokens(null, null)
        store.setOnboarded(false)
        boot = BootState.Welcome
    }

    /** 从「我的」重新进入引导页（预填当前学院与订阅）。 */
    fun reopenOnboarding() {
        viewModelScope.launch {
            loading = true
            val subs = repo.loadSubscriptions()
            selectedIds = subs.toSet()
            selectedCollege = currentUser?.college ?: store.college()
            if (options == null) options = repo.loadOptions()
            if (allCompetitions.isEmpty()) {
                allCompetitions = repo.loadCompetitions()
            }
            loading = false
            boot = BootState.Onboarding
        }
    }
}
