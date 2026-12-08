package com.hustomorrow.app.ui.viewmodel

import com.hustomorrow.app.data.ApiFailure
import com.hustomorrow.app.data.Page
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException

data class ListState<T>(
    val items: List<T> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = false,
)

internal class PageLoader<T>(
    private val scope: CoroutineScope,
    private val load: suspend (Int) -> Page<T>,
) {
    private val mutableState = MutableStateFlow(ListState<T>())
    val state = mutableState.asStateFlow()
    private var page = 0
    private var job: Job? = null

    fun reload(debounce: Boolean = false) {
        job?.cancel()
        page = 0
        mutableState.value = ListState(loading = true)
        request(debounce)
    }

    fun more() {
        val current = state.value
        if (!current.loading && (current.hasMore || current.error != null)) request(false)
    }

    private fun request(debounce: Boolean) {
        mutableState.value = state.value.copy(loading = true, error = null)
        job = scope.launch {
            try {
                if (debounce) delay(300)
                val result = load(page + 1)
                if (!isActive) return@launch
                page = result.page
                mutableState.value = ListState(items = state.value.items + result.items, hasMore = result.has_next)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) mutableState.value = state.value.copy(loading = false, error = e.userMessage())
            }
        }
    }
}

data class DetailState<T>(val id: Long? = null, val value: T? = null, val error: String? = null)

internal class DetailLoader<T>(
    private val scope: CoroutineScope,
    private val load: suspend (Long) -> T,
) {
    private val mutableState = MutableStateFlow(DetailState<T>())
    val state = mutableState.asStateFlow()
    private var job: Job? = null

    fun load(id: Long, force: Boolean, onMissing: () -> Unit) {
        if (!force && state.value.id == id && state.value.value != null) return
        job?.cancel()
        mutableState.value = DetailState(id)
        job = scope.launch {
            try {
                val value = load(id)
                if (isActive) mutableState.value = DetailState(id, value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isActive) return@launch
                mutableState.value = DetailState(id, error = e.userMessage())
                if (e is ApiFailure && e.status == 404) onMissing()
            }
        }
    }
}

internal fun Exception.userMessage() = when (this) {
    is ApiFailure -> message ?: "请求失败"
    is IOException -> "暂时无法连接服务，请检查网络后重试"
    else -> "暂时无法加载，请重试"
}
