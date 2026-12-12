package com.verroutactile

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/**
 * Activité invisible, ouverte par la tuile ou la notification.
 * Elle démarre le verrouillage puis se ferme aussitôt.
 */
class LaunchLockActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when {
            !Settings.canDrawOverlays(this) || !Prefs.hasPin(this) -> {
                Toast.makeText(this, "Configurez d'abord Verrou Tactile.", Toast.LENGTH_LONG).show()
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            else -> {
                LockService.lock(this)
                Toast.makeText(this, "Verrouillage dans ${Prefs.delay(this)} s", Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }
}
