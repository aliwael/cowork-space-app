package com.gazahub.app

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.gazahub.app.data.PushTarget
import com.gazahub.app.ui.Root
import java.util.Locale

class MainActivity : ComponentActivity() {
    /** The app is Arabic only, whatever the phone's language is. */
    override fun attachBaseContext(newBase: Context) {
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(Locale("ar"))
        config.setLayoutDirection(Locale("ar"))
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        val session = (application as GazaHubApp).session
        if (savedInstanceState == null) readPush(intent)
        // The navigation library acts on deep-link extras found in the activity's intent,
        // which any app could send to this exported activity. Hand it a clean one.
        // Data and extras are what it reads; action and categories stay as launched.
        intent = Intent(intent.action).setComponent(componentName).also { clean ->
            intent.categories?.forEach { clean.addCategory(it) }
        }
        setContent { Root(session) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readPush(intent)
    }

    /**
     * Extras of a tapped system notification. This activity is exported, so they are
     * untrusted: they only select a screen, and the server authorises what it shows.
     */
    private fun readPush(intent: Intent) {
        val type = intent.getStringExtra("type")
        val orderId = intent.getStringExtra("order_id")?.toIntOrNull()
        if (type == null && orderId == null) return
        (application as GazaHubApp).session.pendingPush.value =
            PushTarget(orderId, type.orEmpty(), intent.getStringExtra("notification_id"))
    }
}
