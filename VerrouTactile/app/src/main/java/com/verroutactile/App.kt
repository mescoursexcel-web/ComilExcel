package com.verroutactile

import android.app.Application
import com.verroutactile.data.Settings
import com.verroutactile.notification.Notifications

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Settings(this).applyTheme()
        Notifications.createChannel(this)
    }
}
