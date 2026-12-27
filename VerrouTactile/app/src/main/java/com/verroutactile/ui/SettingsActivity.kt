package com.verroutactile.ui

import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import com.verroutactile.BuildConfig
import com.verroutactile.R
import com.verroutactile.data.PinStore
import com.verroutactile.data.Settings

class SettingsActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPage(R.layout.activity_settings)
        val settings = Settings(this)

        click(R.id.btnChangePin) {
            if (PinStore(this).hasPin()) verifyOldPin { askNewPin() } else askNewPin()
        }
        click(R.id.btnForgotPin) { recoverPin() }

        val theme = findViewById<RadioGroup>(R.id.groupTheme)
        theme.check(when (settings.theme) {
            AppCompatDelegate.MODE_NIGHT_NO -> R.id.themeLight
            AppCompatDelegate.MODE_NIGHT_YES -> R.id.themeDark
            else -> R.id.themeAuto
        })
        theme.setOnCheckedChangeListener { _, id ->
            settings.theme = when (id) {
                R.id.themeLight -> AppCompatDelegate.MODE_NIGHT_NO
                R.id.themeDark -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        }
        click(R.id.btnNotif) {
            startActivity(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, packageName))
        }
        click(R.id.btnBattery) {
            startActivity(Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        findViewById<TextView>(R.id.txtVersion).text = "Verrou Tactile, version ${BuildConfig.VERSION_NAME}"
        click(R.id.btnHelp) { startActivity(Intent(this, HelpActivity::class.java)) }
        click(R.id.btnPrivacy) {
            startActivity(Intent(this, HelpActivity::class.java).putExtra(HelpActivity.PRIVACY, true))
        }
    }

    private fun click(id: Int, action: () -> Unit) = findViewById<View>(id).setOnClickListener { action() }

    override fun onResume() {
        super.onResume()
        bindLockOptions()
        val on = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        findViewById<TextView>(R.id.txtNotif).text =
            if (on) "Notifications activées."
            else "Notifications désactivées : l'état du verrouillage ne sera pas affiché."
    }
}
