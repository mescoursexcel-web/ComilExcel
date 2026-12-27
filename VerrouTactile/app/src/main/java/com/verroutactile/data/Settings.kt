package com.verroutactile.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

class Settings(context: Context) {
    private val sp = context.getSharedPreferences("verrou_reglages", Context.MODE_PRIVATE)

    var delaySeconds: Int
        get() = sp.getInt("delay", 5)
        set(v) = sp.edit().putInt("delay", v).apply()

    var keepScreenOn: Boolean
        get() = sp.getBoolean("screen_on", true)
        set(v) = sp.edit().putBoolean("screen_on", v).apply()

    var theme: Int
        get() = sp.getInt("theme", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        set(v) {
            sp.edit().putInt("theme", v).apply()
            applyTheme()
        }

    fun applyTheme() = AppCompatDelegate.setDefaultNightMode(theme)
}
