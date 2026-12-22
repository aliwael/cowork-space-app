package com.gazahub.app.push

import android.os.Handler
import android.os.Looper
import com.gazahub.app.GazaHubApp
import com.gazahub.app.data.PushTarget
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** Background messages are shown by the system from the FCM `notification` payload. */
class MessagingService : FirebaseMessagingService() {
    private val session get() = (application as GazaHubApp).session

    override fun onNewToken(token: String) {
        Handler(Looper.getMainLooper()).post { session.onNewPushToken(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val target = PushTarget(data["order_id"]?.toIntOrNull(), data["type"].orEmpty(), data["notification_id"])
        Handler(Looper.getMainLooper()).post {
            session.onPushReceived(message.notification?.title, message.notification?.body, target)
        }
    }
}
