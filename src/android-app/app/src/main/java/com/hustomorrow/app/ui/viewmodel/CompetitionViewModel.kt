package com.hustomorrow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hustomorrow.app.data.ApiFailure
import com.hustomorrow.app.data.AppRepository
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.data.EventFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CompetitionViewModel(
    private val repository: AppRepository,
    private val notify: (String) -> Unit,
) : ViewModel() {
    private val mutableFilter = MutableStateFlow(EventFilter())
    val filter = mutableFilter.asStateFlow()
    private val homeLoader = PageLoader(viewModelScope, repository::subscribedEvents)
    val homeEvents = homeLoader.state
    private val discoveryLoader = PageLoader(viewModelScope) { repository.events(it, filter.value) }
    val discovery = discoveryLoader.state
    private val competitionLibraryLoader = PageLoader(viewModelScope) {
        repository.events(it, EventFilter())
    }
    val competitionLibrary = competitionLibraryLoader.state
    private val detailLoader = DetailLoader(viewModelScope, repository::event)
    val detail = detailLoader.state
    private val mutableHomeScroll = MutableStateFlow(0 to 0)
    val homeScroll = mutableHomeScroll.asStateFlow()
    private val mutableDiscoveryScroll = MutableStateFlow(0 to 0)
    val discoveryScroll = mutableDiscoveryScroll.asStateFlow()

    private val mutableFeedbackBusy = MutableStateFlow(false)
    val feedbackBusy = mutableFeedbackBusy.asStateFlow()

    fun ensureHome() = homeLoader.ensure()
    fun refreshHome() = homeLoader.refresh()
    fun dropHome(id: Long) = homeLoader.drop { it.id == id }
    fun moreHome() = homeLoader.more()
    fun saveHomeScroll(index: Int, offset: Int) { mutableHomeScroll.value = index to offset }

    suspend fun upcomingSubscribed(): List<Competition> {
        val all = mutableListOf<Competition>()
        var page = 1
        while (page <= 8) {
            val result = repository.subscribedEvents(page)
            all += result.items
            if (!result.has_next) break
            page++
        }
        return all
    }

    fun ensureDiscovery() = discoveryLoader.ensure()
    fun refreshDiscovery() = discoveryLoader.refresh()
    fun moreDiscovery() = discoveryLoader.more()
    fun saveDiscoveryScroll(index: Int, offset: Int) { mutableDiscoveryScroll.value = index to offset }
    fun ensureCompetitionLibrary() = competitionLibraryLoader.ensure()
    fun refreshCompetitionLibrary() = competitionLibraryLoader.refresh()
    fun moreCompetitionLibrary() = competitionLibraryLoader.more()

    fun updateFilter(value: EventFilter) {
        val queryOnly = value.query != filter.value.query &&
            value.copy(query = "") == filter.value.copy(query = "")
        mutableFilter.value = value
        discoveryLoader.reload(debounce = queryOnly, keep = queryOnly)
    }

    fun loadDetail(id: Long, force: Boolean = false, onMissing: () -> Unit) =
        detailLoader.load(id, force, onMissing)

    fun submitFeedback(id: Long, reason: String, detail: String, onDone: () -> Unit, onMissing: () -> Unit) {
        if (feedbackBusy.value) return
        mutableFeedbackBusy.value = true
        viewModelScope.launch {
            try {
                repository.feedback(id, reason, detail)
                notify("反馈已提交")
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notify(e.userMessage())
                if (e is ApiFailure && e.status == 404) onMissing()
            } finally {
                mutableFeedbackBusy.value = false
            }
        }
    }
}
