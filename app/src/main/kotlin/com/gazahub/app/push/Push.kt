package com.gazahub.app.push

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.gazahub.app.R
import com.gazahub.core.ApiClient
import com.gazahub.core.jsonOf
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Must match `channel_id` sent by the server and the manifest meta-data. */
const val HIGH_CHANNEL_ID = "gazahub_high"

/**
 * Firebase Cloud Messaging wrapper. Every call is a safe no-op when Firebase isn't
 * configured (no google-services.json), so the rest of the app works without push.
 */
class Push(private val context: Context, private val scope: CoroutineScope) {
    private val available get() = FirebaseApp.getApps(context).isNotEmpty()

    @Volatile private var token: String? = null

    /** A high-importance channel so background pushes pop up as heads-up notifications. */
    fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            HIGH_CHANNEL_ID,
            context.getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_description)
            // Names and order details are not for the lock screen.
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun register(api: ApiClient) {
        if (!available) return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { upload(api, it) }
    }

    fun upload(api: ApiClient, value: String) {
        token = value
        scope.launch {
            runCatching {
                api.post("/auth/device-token", jsonOf("token" to value, "platform" to "android"))
            }.onFailure { Log.w(TAG, "Device token upload failed") }
        }
    }

    /** Stop receiving this user's pushes on this device (call before logout). */
    suspend fun unregister(api: ApiClient) {
        if (!available) return
        token?.let { runCatching { api.delete("/auth/device-token", jsonOf("token" to it)) } }
        runCatching { FirebaseMessaging.getInstance().deleteToken() }
        token = null
    }

    /**
     * The account is gone from this device (logout, expired session, other server): drop
     * the FCM token so the server can't reach it, and clear what is already in the tray.
     */
    fun forget() {
        token = null
        context.getSystemService(NotificationManager::class.java).cancelAll()
        if (available) FirebaseMessaging.getInstance().deleteToken()
    }

    private companion object {
        const val TAG = "Push"
    }
}
