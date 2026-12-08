package com.hustomorrow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hustomorrow.app.data.ApiFailure
import com.hustomorrow.app.data.AppRepository
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.data.EventFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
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
    private val detailLoader = DetailLoader(viewModelScope, repository::event)
    val detail = detailLoader.state

    private val mutableRecommendations = MutableStateFlow(ListState<Competition>())
    val recommendations = mutableRecommendations.asStateFlow()
    private var recommendationJob: Job? = null

    private val mutableFeedbackBusy = MutableStateFlow(false)
    val feedbackBusy = mutableFeedbackBusy.asStateFlow()

    fun loadHome() {
        homeLoader.reload()
        loadRecommendations()
    }

    fun moreHome() = homeLoader.more()
    fun loadDiscovery() = discoveryLoader.reload()
    fun moreDiscovery() = discoveryLoader.more()

    fun updateFilter(value: EventFilter) {
        val debounce = value.query != filter.value.query
        mutableFilter.value = value
        discoveryLoader.reload(debounce)
    }

    fun loadRecommendations() {
        recommendationJob?.cancel()
        mutableRecommendations.value = ListState(loading = true)
        recommendationJob = viewModelScope.launch {
            try {
                mutableRecommendations.value = ListState(items = repository.recommended())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) mutableRecommendations.value = ListState(error = e.userMessage())
            }
        }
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
