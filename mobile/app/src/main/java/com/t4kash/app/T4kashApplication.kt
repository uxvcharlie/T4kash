package com.t4kash.app

import android.app.Application
import com.t4kash.app.ui.push.PushNotifications
import com.t4kash.app.ui.push.PushRegistration
import com.t4kash.app.ui.session.UserSession

class T4kashApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // El servicio de push puede arrancar la app sin abrir ninguna pantalla.
        UserSession.initialize(this)
        PushNotifications.createChannel(this)
        PushRegistration.start(this)
    }
}
