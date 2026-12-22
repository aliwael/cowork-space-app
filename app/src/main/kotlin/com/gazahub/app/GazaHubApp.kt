package com.gazahub.app

import android.app.Application
import com.gazahub.app.data.SecureStore
import com.gazahub.app.data.Session
import com.gazahub.app.push.Push
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class GazaHubApp : Application() {
    lateinit var session: Session
        private set

    override fun onCreate() {
        super.onCreate()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val push = Push(this, scope)
        push.createChannel()
        session = Session(SecureStore(this), scope, push)
    }
}
