package com.gazahub.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.gazahub.app.data.Session
import com.gazahub.core.ApiException
import com.gazahub.core.int
import com.gazahub.core.list
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

val LocalSession = staticCompositionLocalOf<Session> { error("No session") }
val LocalNav = staticCompositionLocalOf<NavController> { error("No navigation") }

// ---- one-shot data ----------------------------------------------------------

class LoadViewModel<T> : ViewModel() {
    var data by mutableStateOf<T?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private var job: Job? = null
    private var seenTick: Int? = null
    private lateinit var fetch: suspend () -> T

    fun sync(tick: Int, fetcher: suspend () -> T) {
        fetch = fetcher
        if (tick != seenTick) {
            seenTick = tick
            reload()
        }
    }

    fun reload() {
        job?.cancel()
        job = viewModelScope.launch {
            refreshing = true
            error = null
            try {
                data = fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = ApiException.from(e).message
            }
            refreshing = false
        }
    }
}

/** Loads once per screen, and again whenever server data changed elsewhere. */
@Composable
fun <T> rememberLoad(key: String, fetch: suspend () -> T): LoadViewModel<T> {
    val vm = viewModel<LoadViewModel<T>>(key = "load:$key")
    val tick by LocalSession.current.tick.collectAsStateWithLifecycle()
    LaunchedEffect(vm, tick) { vm.sync(tick, fetch) }
    return vm
}

// ---- paginated lists ---------------------------------------------------------

data class Page(val items: List<JsonObject>, val current: Int, val last: Int)

/** Laravel paginator: `{data: [...], current_page, last_page}`. */
fun JsonObject.toPage(itemsKey: String = "data", meta: JsonObject = this) = Page(
    list(itemsKey),
    meta.int("current_page").coerceAtLeast(1),
    meta.int("last_page").coerceAtLeast(1),
)

class PagedViewModel : ViewModel() {
    val items = mutableStateListOf<JsonObject>()
    var search by mutableStateOf("")
    var loading by mutableStateOf(true)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var page = 1
    private var last = 1
    private var job: Job? = null
    private var seenTick: Int? = null
    private lateinit var fetch: suspend (Int, String) -> Page

    fun sync(tick: Int, fetcher: suspend (Int, String) -> Page) {
        fetch = fetcher
        if (tick != seenTick) {
            seenTick = tick
            reload()
        }
    }

    fun reload() {
        job?.cancel()
        loadingMore = false
        job = viewModelScope.launch {
            loading = true
            error = null
            try {
                val r = fetch(1, search.trim())
                items.clear()
                items.addAll(r.items)
                page = r.current
                last = r.last
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = ApiException.from(e).message
            }
            loading = false
        }
    }

    fun loadMore() {
        if (loading || loadingMore || page >= last) return
        loadingMore = true
        job = viewModelScope.launch {
            try {
                val r = fetch(page + 1, search.trim())
                items.addAll(r.items)
                page = r.current
                last = r.last
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Scrolling again retries.
            }
            loadingMore = false
        }
    }
}

// ---- writes ------------------------------------------------------------------

/**
 * Runs one write at a time and keeps running across rotation, so a double tap or a
 * re-created screen cannot send a sale or payment twice.
 */
class ActionViewModel : ViewModel() {
    var busy by mutableStateOf(false)
        private set

    fun run(session: Session, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                session.message(ApiException.from(e).message, isError = true)
            } finally {
                busy = false
            }
        }
    }
}

class Action(private val vm: ActionViewModel, private val session: Session) {
    val busy get() = vm.busy
    operator fun invoke(block: suspend () -> Unit) = vm.run(session, block)
}

@Composable
fun rememberAction(key: String = "action"): Action =
    Action(viewModel<ActionViewModel>(key = "action:$key"), LocalSession.current)
