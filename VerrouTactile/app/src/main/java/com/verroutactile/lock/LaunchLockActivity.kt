package com.verroutactile.lock

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.verroutactile.data.PinStore
import com.verroutactile.data.Settings
import com.verroutactile.permission.Permissions
import com.verroutactile.ui.MainActivity

/** Activité invisible ouverte par la tuile : démarre le verrouillage puis se ferme. */
class LaunchLockActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Permissions.canOverlay(this) || !PinStore(this).hasPin()) {
            Toast.makeText(this, "Configurez d'abord Verrou Tactile.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            LockService.lock(this)
            Toast.makeText(this, "Verrouillage dans ${Settings(this).delaySeconds} s", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
