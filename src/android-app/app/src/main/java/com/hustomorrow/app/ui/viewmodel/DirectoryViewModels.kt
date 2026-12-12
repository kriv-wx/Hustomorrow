package com.hustomorrow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hustomorrow.app.data.AppRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MentorFilter(val query: String = "", val college: String? = null)

class MentorViewModel(private val repository: AppRepository) : ViewModel() {
    private val mutableFilter = MutableStateFlow(MentorFilter())
    val filter = mutableFilter.asStateFlow()
    private val listLoader = PageLoader(viewModelScope) { page ->
        val current = filter.value
        repository.mentors(page, current.query, current.college)
    }
    val mentors = listLoader.state
    private val detailLoader = DetailLoader(viewModelScope, repository::mentor)
    val detail = detailLoader.state
    private val mutableScroll = MutableStateFlow(0 to 0)
    val scroll = mutableScroll.asStateFlow()

    fun ensureList() = listLoader.ensure()
    fun refreshList() = listLoader.refresh()
    fun more() = listLoader.more()
    fun saveScroll(index: Int, offset: Int) { mutableScroll.value = index to offset }

    fun search(query: String = filter.value.query, college: String? = filter.value.college) {
        val queryOnly = query != filter.value.query && college == filter.value.college
        mutableFilter.value = MentorFilter(query, college)
        listLoader.reload(debounce = queryOnly, keep = queryOnly)
    }

    fun loadDetail(id: Long, force: Boolean = false, onMissing: () -> Unit) =
        detailLoader.load(id, force, onMissing)
}

class ClubViewModel(private val repository: AppRepository) : ViewModel() {
    private val mutableFilter = MutableStateFlow(ClubFilter())
    val filter = mutableFilter.asStateFlow()
    private val listLoader = PageLoader(viewModelScope) {
        val current = filter.value
        repository.clubs(it, current.query, current.category, current.college)
    }
    val clubs = listLoader.state
    private val mutableScroll = MutableStateFlow(0 to 0)
    val scroll = mutableScroll.asStateFlow()

    fun ensureList() = listLoader.ensure()
    fun refreshList() = listLoader.refresh()
    fun more() = listLoader.more()
    fun saveScroll(index: Int, offset: Int) { mutableScroll.value = index to offset }

    fun updateFilter(value: ClubFilter) {
        val queryOnly = value.query != filter.value.query && value.copy(query = filter.value.query) == filter.value
        mutableFilter.value = value
        listLoader.reload(debounce = queryOnly, keep = queryOnly)
    }

    fun filterCategory(category: String?) {
        updateFilter(filter.value.copy(category = category))
    }

    fun search(query: String) {
        updateFilter(filter.value.copy(query = query))
    }

    fun filter(category: String?) {
        filterCategory(category)
    }

    suspend fun loadLogo(url: String?) = repository.clubLogo(url)
}

data class ClubFilter(
    val query: String = "",
    val category: String? = null,
    val college: String? = null,
)
