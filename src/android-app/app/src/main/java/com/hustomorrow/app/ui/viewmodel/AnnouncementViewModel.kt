package com.hustomorrow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hustomorrow.app.data.Announcement
import com.hustomorrow.app.data.AppRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnnouncementState(
    val items: List<Announcement> = emptyList(),
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null,
)

class AnnouncementViewModel(
    private val repository: AppRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(AnnouncementState())
    val state = mutableState.asStateFlow()

    fun ensureLoaded() {
        val current = mutableState.value
        if (current.loading || current.loaded) return
        load()
    }

    fun refresh() = load()

    private fun load() {
        if (mutableState.value.loading) return
        mutableState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val items = repository.announcements()
                mutableState.value = AnnouncementState(
                    items = items,
                    loading = false,
                    loaded = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(
                        loading = false,
                        loaded = true,
                        error = e.userMessage(),
                    )
                }
            }
        }
    }
}
