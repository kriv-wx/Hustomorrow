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
import kotlinx.coroutines.launch

sealed interface BootState {
    data object Loading : BootState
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

    fun bootstrap() {
        viewModelScope.launch {
            error = null
            if (!repo.ensureSession()) {
                boot = BootState.Error
                return@launch
            }
            loadOptions()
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
                repo.updateMe(college)
                store.setCollege(college)
            }
            repo.saveSubscriptions(selectedIds.toList())
            store.setOnboarded(true)
            loading = false
            boot = BootState.Main
        }
    }

    /** 我的赛事 / 全部赛事 / 推荐 */
    fun loadSubscribed() {
        viewModelScope.launch {
            loading = true
            error = null
            subscribedCompetitions = repo.loadCompetitions(subscribed = true)
            loading = false
        }
    }

    fun loadAll(query: String? = null) {
        viewModelScope.launch {
            loading = true
            error = null
            allCompetitions = repo.loadCompetitions(query = query)
            loading = false
        }
    }

    fun loadRecommended() {
        viewModelScope.launch {
            val rec = repo.loadRecommended()
            if (rec.isNotEmpty()) allCompetitions = rec
        }
    }

    fun loadMentors(query: String? = null) {
        viewModelScope.launch {
            loading = true
            error = null
            mentors = repo.loadMentors(query = query)
            loading = false
        }
    }

    fun loadClubs() {
        viewModelScope.launch {
            clubs = repo.loadClubs()
        }
    }

    fun submitFeedback(id: Long, reason: String, detail: String?, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            error = null
            val ok = repo.submitFeedback(id, reason, detail)
            onDone(ok != null)
        }
    }

    suspend fun getCompetition(id: Long): com.hustomorrow.app.data.Competition? = repo.loadCompetition(id)

    /** 重置会话（重进 App 时自动游客登入，同一设备同一账号）。 */
    fun resetSession() {
        viewModelScope.launch {
            store.saveTokens(null, null)
            repo.ensureSession()
            boot = if (store.isOnboarded()) BootState.Main else BootState.Onboarding
        }
    }

    /** 从「我的」重新进入引导页（预填当前学院与订阅）。 */
    fun reopenOnboarding() {
        viewModelScope.launch {
            val subs = repo.loadSubscriptions()
            selectedIds = subs.toSet()
            selectedCollege = store.college()
            boot = BootState.Onboarding
        }
    }
}
