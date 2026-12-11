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
    val refreshing: Boolean = false,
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
    private var generation = 0
    private var job: Job? = null

    /** 已经有内容时不重复请求。切页和从详情返回走这里。 */
    fun ensure() {
        val current = state.value
        if (current.loading) return
        if (current.items.isNotEmpty() && current.error == null) return
        reload(keep = false)
    }

    fun refresh() {
        if (state.value.loading) return
        reload(keep = state.value.items.isNotEmpty(), refreshing = true)
    }

    /**
     * @param keep 为 true 时保留当前列表，等新的第一页到达再替换。搜索防抖用这个，避免每打一个字就闪空。
     */
    fun reload(debounce: Boolean = false, keep: Boolean = false, refreshing: Boolean = false) {
        job?.cancel()
        val ticket = ++generation
        page = 0
        mutableState.value = if (keep && state.value.items.isNotEmpty()) {
            state.value.copy(loading = true, refreshing = refreshing, error = null)
        } else {
            ListState(loading = true, refreshing = refreshing)
        }
        request(ticket, debounce, replace = true)
    }

    fun more() {
        val current = state.value
        if (current.loading || (!current.hasMore && current.error == null)) return
        mutableState.value = current.copy(loading = true, error = null)
        request(generation, debounce = false, replace = false)
    }

    fun drop(predicate: (T) -> Boolean) {
        mutableState.value = state.value.copy(items = state.value.items.filterNot(predicate))
    }

    private fun request(ticket: Int, debounce: Boolean, replace: Boolean) {
        job = scope.launch {
            try {
                if (debounce) delay(300)
                if (replace && ticket != generation) return@launch
                val result = load(if (replace) 1 else page + 1)
                if (!isActive || (replace && ticket != generation)) return@launch
                page = result.page
                val items = if (replace) result.items else state.value.items + result.items
                mutableState.value = ListState(items = items, hasMore = result.has_next)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive && (!replace || ticket == generation)) {
                    mutableState.value = state.value.copy(
                        loading = false,
                        refreshing = false,
                        error = e.userMessage(),
                    )
                }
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
