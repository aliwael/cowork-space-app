package com.gazahub.app.data

import com.gazahub.app.BuildConfig
import com.gazahub.app.push.Push
import com.gazahub.core.ApiClient
import com.gazahub.core.ApiException
import com.gazahub.core.AppNotification
import com.gazahub.core.AuthUser
import com.gazahub.core.Branding
import com.gazahub.core.Credentials
import com.gazahub.core.HubChoice
import com.gazahub.core.jsonOf
import com.gazahub.core.list
import com.gazahub.core.normalizeBaseUrl
import com.gazahub.core.obj
import com.gazahub.core.raw
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

sealed interface AuthState {
    data object Restoring : AuthState
    data class Failed(val message: String) : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val user: AuthUser) : AuthState
}

/** A short message for the snackbar, optionally with a "عرض" action. */
data class UiMessage(
    val text: String,
    val isError: Boolean = false,
    val action: (() -> Unit)? = null,
)

/** Data carried by a tapped push notification. */
data class PushTarget(val orderId: Int?, val type: String, val notificationId: String?)

/** App-wide state: the signed-in account, chosen hub, branding and notifications. */
class Session(
    private val store: SecureStore,
    private val scope: CoroutineScope,
    private val push: Push,
) : Credentials {
    @Volatile private var cachedToken: String? = store[TOKEN]
    @Volatile private var cachedUrl: String = store[URL] ?: BuildConfig.API_BASE_URL

    override fun baseUrl() = cachedUrl
    override fun token() = cachedToken

    val api = ApiClient(this)

    private var brandingJob: Job? = null

    private val _auth = MutableStateFlow<AuthState>(AuthState.Restoring)
    val auth = _auth.asStateFlow()

    private val _hub = MutableStateFlow(HubChoice.decode(store[HUB]))
    val hub = _hub.asStateFlow()

    private val _branding = MutableStateFlow(Branding.Fallback)
    val branding = _branding.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications = _notifications.asStateFlow()

    private val _tick = MutableStateFlow(0)
    /** Bumped when server data changed (a write or a push); screens reload on change. */
    val tick = _tick.asStateFlow()

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    val pendingPush = MutableStateFlow<PushTarget?>(null)

    init {
        api.onChanged = ::bump
        // Called from a background thread; state changes happen on the main thread.
        api.onUnauthorized = { rejected -> scope.launch { if (rejected == cachedToken) expire() } }
        restore()
        loadBranding()
    }

    fun bump() = _tick.update { it + 1 }

    fun message(text: String, isError: Boolean = false, action: (() -> Unit)? = null) {
        _messages.tryEmit(UiMessage(text, isError, action))
    }

    fun restore() {
        _auth.value = AuthState.Restoring
        scope.launch {
            if (cachedToken == null) {
                _auth.value = AuthState.SignedOut
                return@launch
            }
            try {
                signedIn(AuthUser.from(api.get("/auth/me").obj("user")))
            } catch (e: ApiException) {
                if (e.isUnauthorized) expire() else _auth.value = AuthState.Failed(e.message)
            }
        }
    }

    /** [code] is the authenticator code, for accounts with two-factor turned on. */
    suspend fun login(login: String, password: String, code: String = "") {
        val chosen = _hub.value
        val body = jsonOf("login" to login.trim(), "password" to password, "device_name" to "gazahub-app")
        val hubField = if (chosen != null && !chosen.isSingle) jsonOf("hub" to chosen.slug) else jsonOf()
        val codeField = if (code.isBlank()) jsonOf() else jsonOf("code" to code.trim())
        val r = api.post("/auth/login", JsonObject(body + hubField + codeField))
        val token = r.raw("token")?.takeIf { it.isNotBlank() }
            ?: throw ApiException("استجابة غير صالحة من الخادم")
        cachedToken = token
        store[TOKEN] = token
        signedIn(AuthUser.from(r.obj("user")))
    }

    private fun signedIn(user: AuthUser) {
        _auth.value = AuthState.SignedIn(user)
        push.register(api)
        refreshNotifications()
    }

    /** A password change makes the server drop every push token, this device's included. */
    fun reRegisterPush() = push.register(api)

    fun logout() {
        scope.launch {
            runCatching {
                push.unregister(api)
                api.post("/auth/logout")
            }
            expire()
        }
    }

    /** Forget everything that belongs to the account. */
    private fun expire() {
        cachedToken = null
        store[TOKEN] = null
        store[NOTIFICATIONS] = null
        push.forget()
        _notifications.value = emptyList()
        pendingPush.value = null
        _auth.value = AuthState.SignedOut
    }

    /** A token is only ever valid for the server that issued it. */
    fun setBaseUrl(url: String) {
        val normalized = normalizeBaseUrl(url, BuildConfig.API_BASE_URL)
        if (normalized != cachedUrl) {
            cachedToken = null
            store[TOKEN] = null
        }
        cachedUrl = normalized
        store[URL] = normalized
        loadBranding()
    }

    fun selectHub(hub: HubChoice?) {
        store[HUB] = hub?.encode()
        _hub.value = hub
        loadBranding()
    }

    /** Never fails: an unreachable server leaves the built-in name and icon. */
    private fun loadBranding() {
        // A late reply from the previous server or hub must not overwrite the new one.
        brandingJob?.cancel()
        brandingJob = scope.launch {
            val loaded = runCatching {
                Branding.from(api.get("/branding", mapOf("hub" to _hub.value?.slug)).obj("branding"))
            }.getOrDefault(Branding.Fallback)
            ensureActive()
            _branding.value = loaded
        }
    }

    // ---- notifications: the server keeps the history; the last copy is cached for offline use.

    fun refreshNotifications() {
        val owner = cachedToken ?: return
        scope.launch {
            val list = runCatching {
                api.get("/notifications").list("notifications").map(AppNotification::from)
            }.getOrNull()
            // The account may have changed while the request was in flight.
            if (owner != cachedToken) return@launch
            if (list != null) setNotifications(list)
            else if (_notifications.value.isEmpty()) _notifications.value = cachedNotifications()
        }
    }

    private fun cachedNotifications(): List<AppNotification> = runCatching {
        (Json.parseToJsonElement(store[NOTIFICATIONS]!!) as JsonArray)
            .filterIsInstance<JsonObject>().map(AppNotification::from)
    }.getOrDefault(emptyList())

    private fun setNotifications(list: List<AppNotification>) {
        _notifications.value = list
        store[NOTIFICATIONS] = JsonArray(list.map { it.toJsonObject() }).toString()
    }

    fun markRead(id: String) {
        // The id can arrive through an intent extra: never let it shape the request path.
        if (!SAFE_ID.matches(id)) return
        setNotifications(_notifications.value.map { if (it.id == id) it.copy(read = true) else it })
        scope.launch { runCatching { api.post("/notifications/$id/read") } }
    }

    fun markAllRead() {
        setNotifications(_notifications.value.map { it.copy(read = true) })
        scope.launch { runCatching { api.post("/notifications/read-all") } }
    }

    fun clearNotifications() {
        setNotifications(emptyList())
        scope.launch { runCatching { api.delete("/notifications") } }
    }

    // ---- push

    fun onPushReceived(title: String?, body: String?, target: PushTarget) {
        if (_auth.value !is AuthState.SignedIn) return
        bump()
        refreshNotifications()
        message(listOfNotNull(title ?: "إشعار", body).joinToString("\n")) { pendingPush.value = target }
    }

    fun onNewPushToken(token: String) {
        if (_auth.value is AuthState.SignedIn) push.upload(api, token)
    }

    private companion object {
        const val TOKEN = "api_token"
        const val URL = "base_url"
        const val HUB = "selected_hub"
        const val NOTIFICATIONS = "notification_log"
        val SAFE_ID = Regex("[A-Za-z0-9-]{1,64}")
    }
}
